export const vehicles = {
  C1: 'CITROËN C1',
  Aygo: 'TOYOTA AYGO',
  '107': 'PEUGEOT 107',
}
export type Vehicle = keyof typeof vehicles
export function rgbHex(rgb: number[]) {
  return (
    '#' +
    rgb
      .map((x) =>
        Math.max(0, Math.min(255, Math.round(x)))
          .toString(16)
          .padStart(2, '0'),
      )
      .join('')
      .toUpperCase()
  )
}
export function channels(hex: string) {
  return [1, 3, 5].map((i) => parseInt(hex.slice(i, i + 2), 16))
}
export function legible(hex: string) {
  const [r, g, b] = channels(hex).map((x) => Math.pow(x / 255, 2.2))
  return r * 0.2126 + g * 0.7152 + b * 0.0722 > 0.28
}
