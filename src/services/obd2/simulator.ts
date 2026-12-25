import { kmPerK } from '../../utils/gear'
export function simulate(seconds: number, hot: boolean) {
  const t = (seconds + 22) % 64,
    accel = t >= 5 && t < 30,
    coast = t >= 45
  const speed =
    t < 5
      ? 0
      : accel
        ? (t - 5) * 3.6
        : coast
          ? Math.max(0, 90 - (t - 45) * 6)
          : 90 + 2 * Math.sin(((t - 30) * Math.PI * 2) / 15)
  const index = [23, 42, 59, 76].filter(
    (v) => speed >= v * (coast ? 0.78 : 1),
  ).length
  const wave = Math.sin(t * 2)
  return {
    speed,
    rpm: Math.max(818 + 18 * wave, (speed * 1000) / kmPerK[index]),
    coolant: hot ? 109 : 89 + 3 * Math.sin(t / 12),
    intake: 32 + 2 * Math.cos(t / 8),
    load: (accel ? 64 : coast ? 13 : 32) + 4 * wave,
    throttle: (accel ? 43 : speed && !coast ? 22 : 11) + wave,
    short: 3 * wave,
    long: -1.56,
    volts: 14.1 + 0.14 * wave,
  }
}
