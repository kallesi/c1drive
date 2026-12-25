import Bluetooth from 'react-native-bluetooth-classic'
export async function paired() {
  return (await Bluetooth.getBondedDevices()).map((d) => ({
    name: d.name,
    id: d.address,
  }))
}
export async function classic(id: string, receive: (text: string) => void) {
  const device = (await Bluetooth.getBondedDevices()).find(
    (d) => d.address === id,
  )
  if (!device) throw Error('Pair this adapter in Android settings first')
  if (!(await device.connect({ delimiter: '>' }))) throw Error('RFCOMM failed')
  const subscription = device.onDataReceived((e) => receive(e.data + '>'))
  return {
    async write(text: string) {
      if (!(await device.write(text))) throw Error('Write failed')
    },
    close() {
      subscription.remove()
      device.disconnect().catch(() => {})
    },
  }
}
