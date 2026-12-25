import { obd } from '../src/services/obd2/OBD2Service'
import { useLive, useSettings, restore, save } from '../src/store'
import { classic } from '../src/services/obd2/classic'
import { ble } from '../src/services/obd2/ble'
import { PermissionsAndroid } from 'react-native'

jest.mock('react-native', () => ({
  Platform: { Version: 34 },
  PermissionsAndroid: {
    PERMISSIONS: { BLUETOOTH_CONNECT: 'connect', BLUETOOTH_SCAN: 'scan' },
    requestMultiple: jest.fn(async () => ({
      connect: 'granted',
      scan: 'granted',
    })),
  },
}))
jest.mock('../src/services/obd2/ble', () => ({ ble: jest.fn() }))
jest.mock('../src/services/obd2/classic', () => ({ classic: jest.fn() }))
jest.mock('@react-native-async-storage/async-storage', () => {
  let value: string
  return {
    setItem: async (k: string, v: string) => {
      value = v
    },
    getItem: async () => value,
  }
})
afterEach(() => {
  obd.stop()
  jest.useRealTimers()
})
test('first launch is offline, simulator is opt-in, updates history and clears simulated faults', async () => {
  jest.useFakeTimers()
  expect(useSettings.getState().mode).toBe('Offline')
  await obd.start('Simulator')
  jest.advanceTimersByTime(90000)
  expect(useLive.getState().history).toHaveLength(120)
  obd.trigger(true)
  jest.advanceTimersByTime(200)
  expect(useLive.getState().codes).toEqual(['P0217'])
  expect(useLive.getState().data.coolant).toBeGreaterThan(100)
  await obd.read(true)
  expect(useLive.getState().codes).toEqual([])
})
test('settings survive a storage round trip', async () => {
  save({ lite: true, auto: true, address: 'A', scale: 0.99, mph: true })
  useSettings.setState({ lite: false, mph: false, address: '' })
  await restore()
  expect(useSettings.getState()).toMatchObject({
    lite: true,
    auto: true,
    address: 'A',
    scale: 0.99,
    mph: true,
  })
})
test.each(['Classic', 'BLE'] as const)(
  '%s adapter, fragmented replies, polling and DTC',
  async (mode) => {
    const calls: string[] = []
    const stop = jest.fn()
    const replies: Record<string, string> = {
      '010C': '410C0FA0',
      '010D': '410D1A',
      '0111': '411180',
      '0105': '410580',
      '03': '43010301',
    }
    let finish!: () => void
    const done = new Promise<void>((r) => (finish = r))
    const driver = mode === 'Classic' ? classic : ble
    jest.mocked(driver).mockImplementation(async (_id, receive) => ({
      async write(text: string) {
        expect(text.endsWith('\r')).toBe(true)
        const key = text.trim()
        calls.push(key)
        const raw = replies[key] || 'OK'
        if (calls.length === 33) {
          finish()
          throw Error('Disconnected')
        }
        receive(raw.slice(0, 1))
        receive(raw.slice(1) + '\r>')
      },
      close: stop,
    }))
    const running = obd.start(mode, 'A')
    await done
    expect(calls.slice(0, 11)).toEqual([
      'ATZ',
      'ATE0',
      'ATL0',
      'ATS0',
      'ATH0',
      'ATSP0',
      '010C',
      '010D',
      '0111',
      '0105',
      '03',
    ])
    expect(calls).toEqual(
      expect.arrayContaining(['0104', '010F', 'ATRV', '0106', '0107']),
    )
    expect(useLive.getState().data).toMatchObject({
      rpm: 1000,
      speed: 26,
      coolant: 88,
    })
    expect(useLive.getState().codes).toEqual(['P0301'])
    await expect(obd.read(true)).rejects.toThrow('Stop vehicle')
    expect(calls).not.toContain('04')
    await running
    expect(stop).toHaveBeenCalledTimes(1)
    expect(useLive.getState().online).toBe(false)
  },
)
test('permission denial leaves the service offline', async () => {
  jest
    .mocked(PermissionsAndroid.requestMultiple)
    .mockRejectedValueOnce(Error('Permission denied'))
  await obd.start('BLE', 'A')
  expect(useLive.getState()).toMatchObject({
    online: false,
    status: 'Permission denied',
  })
})
