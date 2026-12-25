import { DeviceEventEmitter, NativeModules } from 'react-native'
import { useSettings } from '../../store'
let sequence = 0
export const usbDevices = (): Promise<{ id: string; name: string }[]> =>
  NativeModules.Drive.usbList()
export async function usb(
  id: string,
  receive: (chunk: string) => void,
  lost: () => void,
  register: (cancel: () => void) => void,
) {
  const token = String(++sequence)
  const drive = NativeModules.Drive
  const data = DeviceEventEmitter.addListener('usbChunk', (event) => {
    if (event.token === token) receive(event.data)
  })
  const drop = DeviceEventEmitter.addListener('usbLost', (key) => {
    if (key === token) lost()
  })
  let closed = false
  const close = () => {
    if (closed) return
    closed = true
    data.remove()
    drop.remove()
    drive.usbClose(token)
  }
  register(close)
  try {
    await drive.usbOpen(id, useSettings.getState().baud, token)
    return {
      close,
      async write(text: string) {
        await drive.usbWrite(token, text)
      },
    }
  } catch (e) {
    close()
    throw e
  }
}
