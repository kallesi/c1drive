// C1 petrol manual, nominal 155/65 R14 rolling circumference in metres.
export const ratios = [3.545, 1.913, 1.31, 1.027, 0.85]
export const kmPerK = ratios.map((r) => (60 * 1.75) / (3.55 * r))
export function gear(speed: number, rpm: number, scale = 1) {
  if (speed < 4 || rpm < 550) return 'N'
  const ratio = (speed * 1000) / rpm / scale
  const errors = kmPerK.map((v) => Math.abs(ratio / v - 1))
  const least = Math.min(...errors)
  return least < 0.19 ? String(errors.indexOf(least) + 1) : 'N'
}
export function shift(g: string, rpm: number) {
  return g === 'N'
    ? ''
    : rpm >= 2600 && g !== '5'
      ? '↑'
      : rpm < 1400 && g !== '1'
        ? '↓'
        : ''
}
