import { BleManager } from 'react-native-ble-plx'
import { Buffer } from 'buffer'
let manager: BleManager
function radio() {
  return (manager ??= new BleManager())
}
export function scan() {
  return new Promise<{ id: string; name: string }[]>((resolve, reject) => {
    const found = new Map<string, string>()
    const timer = setTimeout(() => {
      radio().stopDeviceScan()
      resolve(Array.from(found, ([id, name]) => ({ id, name })))
    }, 6000)
    radio().startDeviceScan(null, null, (err, d) => {
      if (err) {
        clearTimeout(timer)
        reject(err)
      }
      if (d) found.set(d.id, d.name || d.localName || 'BLE device')
    })
  })
}
export async function ble(id: string, receive: (text: string) => void) {
  const d = await radio().connectToDevice(id, { timeout: 11000 })
  const close = () => {
    d.cancelConnection().catch(() => {})
  }
  try {
    await d.discoverAllServicesAndCharacteristics()
    const services = await d.services()
    const rank = (uuid: string) =>
      /^(0000fff0|0000ffe0|000018f0|6e400001|0000ff00)/i.test(uuid) ? 0 : 1
    for (const s of services.sort((a, b) => rank(a.uuid) - rank(b.uuid))) {
      const chars = await s.characteristics()
      const rx = chars.find((c) => c.isNotifiable || c.isIndicatable)
      const writable = chars.filter(
        (c) => c.isWritableWithResponse || c.isWritableWithoutResponse,
      )
      const tx =
        writable.find((c) => /^0000fff2|^6e400002|^00002af1/i.test(c.uuid)) ||
        writable.find((c) => c.uuid !== rx?.uuid) ||
        writable[0]
      if (rx && tx) {
        const sub = rx.monitor((err, c) => {
          if (!err && c?.value)
            receive(Buffer.from(c.value, 'base64').toString('ascii'))
        })
        await new Promise((r) => setTimeout(r, 350))
        return {
          async write(text: string) {
            const payload = Buffer.from(text).toString('base64')
            if (tx.isWritableWithResponse) await tx.writeWithResponse(payload)
            else await tx.writeWithoutResponse(payload)
          },
          close() {
            sub.remove()
            close()
          },
        }
      }
    }
    throw Error('No compatible BLE serial service')
  } catch (e) {
    close()
    throw e
  }
}
