export const pids = {
  '010C': ['rpm', (a: number, b: number) => (a * 256 + b) / 4],
  '010D': ['speed', (a: number) => a],
  '0105': ['coolant', (a: number) => a - 40],
  '010F': ['intake', (a: number) => a - 40],
  '0111': ['throttle', (a: number) => (a * 100) / 255],
  '0104': ['load', (a: number) => (a * 100) / 255],
  '0106': ['short', (a: number) => ((a - 128) * 100) / 128],
  '0107': ['long', (a: number) => ((a - 128) * 100) / 128],
} as const
export type Command = keyof typeof pids | 'ATRV'
export type Data = Partial<
  Record<(typeof pids)[keyof typeof pids][0] | 'volts', number>
>
