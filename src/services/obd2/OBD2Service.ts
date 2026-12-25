import { usb, usbDevices } from './usb'
import { PermissionsAndroid as P, Platform } from 'react-native'
import { classic, paired } from './classic'
import { ble, scan } from './ble'
import { simulate } from './simulator'
import { decode, dtcs } from './parser'
import { Command, Data, pids } from '../../utils/pids'
import { Mode, useLive, useSettings, publish, initial, save } from '../../store'
const low: Command[] = ['0105', '0104', '010F', 'ATRV', '0106', '0107']
const init = ['ATZ', 'ATE0', 'ATL0', 'ATS0', 'ATH0', 'ATSP0']
async function permissions() {
  const keys =
    Number(Platform.Version) >= 31
      ? [P.PERMISSIONS.BLUETOOTH_SCAN, P.PERMISSIONS.BLUETOOTH_CONNECT]
      : [P.PERMISSIONS.ACCESS_FINE_LOCATION]
  const result = await P.requestMultiple(keys)
  if (keys.some((k) => result[k] !== 'granted'))
    throw Error('Bluetooth permission denied')
}
class Session {
  port?: Awaited<ReturnType<typeof classic>>
  pending?: (chunk: string) => void
  cancelOpen?: () => void
  stopped = false
  private queue = Promise.resolve()
  request(command: string) {
    const job = this.queue.then(
      () =>
        new Promise<string>((resolve, reject) => {
          if (!this.port || this.stopped) return reject(Error('Disconnected'))
          let response = ''
          const timer = setTimeout(
            () => {
              this.close()
              reject(Error('ELM timeout'))
            },
            command === '010C' || command === '03' ? 12000 : 5000,
          )
          this.pending = (chunk) => {
            response += chunk
            if (!response.includes('>')) return
            clearTimeout(timer)
            this.pending = undefined
            resolve(response.split('>')[0])
          }
          this.port.write(command + '\r').catch((e) => {
            clearTimeout(timer)
            this.close()
            reject(e)
          })
        }),
    )
    this.queue = job.then(
      () => {},
      () => {},
    )
    return job
  }
  close() {
    if (!this.stopped) {
      this.cancelOpen?.()
      this.port?.close()
    }
    this.stopped = true
  }
}
class OBD2Service {
  private simEpoch = 0
  private lastSpeed = 0
  floatingData(): Data | undefined {
    const live = useLive.getState()
    if (!live.online) return
    if (useSettings.getState().mode === 'Simulator')
      return simulate((Date.now() - this.simEpoch) / 1000, live.hot)
    return Date.now() - this.lastSpeed < 3000 ? live.data : undefined
  }
  reconnect = true
  private waitForUnplug = false
  session?: Session
  timer?: ReturnType<typeof setTimeout>
  stop() {
    this.lastSpeed = 0
    this.reconnect = false
    this.session?.close()
    this.session = undefined
    clearTimeout(this.timer)
    useLive.setState(initial)
  }
  async devices(mode: Mode) {
    if (mode === 'USB') return usbDevices()
    await permissions()
    return mode === 'BLE' ? scan() : paired()
  }
  async start(mode: Mode, id = '') {
    this.stop()
    if (mode === 'Offline') return
    this.reconnect = mode === 'USB'
    this.waitForUnplug = false
    if (mode === 'Simulator') {
      save({ mode })
      const start = Date.now()
      this.simEpoch = start
      useLive.setState({ online: true, status: mode, codes: [] })
      const tick = () => {
        publish(simulate((Date.now() - start) / 1000, useLive.getState().hot))
        this.timer = setTimeout(tick, 120)
      }
      tick()
      return
    }
    const session = (this.session = new Session())
    useLive.setState({ status: 'Connecting…' })
    try {
      if (mode !== 'USB') await permissions()
      if (session.stopped) return
      session.port =
        mode === 'USB'
          ? await usb(
              id,
              (chunk) => session.pending?.(chunk),
              () => {
                if (this.session === session) {
                  this.stop()
                  this.reconnect = true
                  useLive.setState({ status: 'USB disconnected' })
                }
              },
              (cancel) => (session.cancelOpen = cancel),
            )
          : await (mode === 'BLE' ? ble : classic)(id, (chunk) =>
              session.pending?.(chunk),
            )
      if (session.stopped) {
        session.port.close()
        return
      }
      for (const cmd of init) {
        const reply = await session.request(cmd)
        if (cmd !== 'ATZ' && !/OK/i.test(reply))
          throw Error('ELM rejected ' + cmd)
      }
      let data: Data = {},
        round = 0,
        misses = 0
      while (!session.stopped) {
        for (const cmd of [
          '010C',
          '010D',
          '0111',
          low[round % low.length],
        ] as Command[]) {
          const value = decode(cmd, await session.request(cmd))
          if (session.stopped) return
          if (value) {
            if (
              !useLive.getState().online &&
              (cmd === '010C' || cmd === '010D')
            ) {
              save({ mode, address: id })
              useLive.setState({ online: true, status: mode })
            }
            data = { ...data, ...value }
          } else {
            const key = cmd === 'ATRV' ? 'volts' : pids[cmd][0]
            data = { ...data, [key]: undefined }
          }
          if (cmd === '010D') {
            this.lastSpeed = Date.now()
            misses = !value && data.rpm == null ? misses + 1 : 0
            if (misses >= 4) throw Error('No ECU response')
          }
          publish(data)
        }
        round++
        if ((round === 1 || round % 120 === 0) && useLive.getState().online)
          await this.read().catch(() => {})
      }
      if (this.session === session) throw Error('Adapter disconnected')
    } catch (e) {
      if (this.session === session) {
        this.stop()
        this.reconnect = mode === 'USB'
        this.waitForUnplug = true
        useLive.setState({
          status: e instanceof Error ? e.message : 'Connection failed',
        })
      }
    }
  }
  async attached() {
    const { auto, mode, address } = useSettings.getState()
    if (!this.reconnect || this.session || !auto || mode !== 'USB') return
    const list = await usbDevices().catch(() => [])
    if (!list.some((d) => d.id === address)) {
      this.waitForUnplug = false
      return
    }
    if (this.reconnect && !this.session && !this.waitForUnplug)
      void this.start('USB', address)
  }
  trigger(hot: boolean) {
    if (!this.session) useLive.setState({ hot, codes: hot ? ['P0217'] : [] })
  }
  async read(clear = false) {
    if (!useLive.getState().online) throw Error('Connect to the vehicle first')
    const s = this.session
    if (!s) {
      if (clear) this.trigger(false)
      return
    }
    if (clear) {
      const data = useLive.getState().data
      if (data.speed !== 0 || data.rpm !== 0)
        throw Error('Stop vehicle and engine first. Leave ignition on.')
      if (!/(^|\s)44/i.test(await s.request('04')))
        throw Error('ECU did not confirm clearing')
      useLive.setState({ codes: null })
    }
    const codes = dtcs(await s.request('03'))
    if (this.session === s) useLive.setState({ codes })
  }
}
export const obd = new OBD2Service()
