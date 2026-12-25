import { DeviceEventEmitter, NativeModules } from 'react-native'
import { usb, usbDevices } from '../src/services/obd2/usb'
jest.mock('react-native', () => {
  const bus = new (require('events').EventEmitter)()
  return {
    NativeModules: {
      Drive: {
        usbList: jest.fn(),
        usbOpen: jest.fn(),
        usbClose: jest.fn(),
        usbWrite: jest.fn(),
      },
    },
    DeviceEventEmitter: {
      emit: (key: string, event: unknown) => bus.emit(key, event),
      addListener: (key: string, fn: Function) => {
        bus.on(key, fn)
        return { remove: () => bus.off(key, fn) }
      },
    },
  }
})
jest.mock('../src/store', () => ({
  useSettings: { getState: () => ({ baud: 38400 }) },
}))
const native = NativeModules.Drive
beforeEach(() => jest.clearAllMocks())
test('empty USB bus is valid', async () => {
  native.usbList.mockResolvedValue([])
  expect(await usbDevices()).toEqual([])
})
test('USB sends serial ASCII commands and drops stale events', async () => {
  const receive = jest.fn(),
    lost = jest.fn()
  const port = await usb('1a86:7523', receive, lost, jest.fn())
  const token = native.usbOpen.mock.calls[0][2]
  expect(native.usbOpen).toHaveBeenCalledWith('1a86:7523', 38400, token)
  await port.write('010C\r')
  expect(native.usbWrite).toHaveBeenCalledWith(token, '010C\r')
  for (const [key, data] of [
    ['old', 'bad'],
    [token, '410C'],
    [token, '0FA0>'],
  ])
    DeviceEventEmitter.emit('usbChunk', { token: key, data })
  expect(receive.mock.calls).toEqual([['410C'], ['0FA0>']])
  DeviceEventEmitter.emit('usbLost', token)
  expect(lost).toHaveBeenCalledTimes(1)
  port.close()
  port.close()
  DeviceEventEmitter.emit('usbLost', token)
  expect(lost).toHaveBeenCalledTimes(1)
  expect(native.usbClose).toHaveBeenCalledTimes(1)
})
test('USB permission rejection cleans up the handle', async () => {
  native.usbOpen.mockRejectedValueOnce(Error('denied'))
  await expect(usb('id', jest.fn(), jest.fn(), jest.fn())).rejects.toThrow(
    'denied',
  )
  expect(native.usbClose).toHaveBeenCalledTimes(1)
})
