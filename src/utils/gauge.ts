import type { Data } from './pids'
import { timeParts } from './apps'
export function gaugeText(
  now: Date,
  data: Data | undefined,
  mph: boolean,
  hours12: boolean,
  sim: boolean,
) {
  const { time, period } = timeParts(now, hours12)
  if (!data) return [(time + ' ' + period).trim(), 'OBD2 offline']
  const speed =
    data.speed == null
      ? '–'
      : String(Math.round(data.speed * (mph ? 0.621371 : 1)))
  const rpm = data.rpm == null ? '–' : Math.round(data.rpm)
  const volts = data.volts == null ? '–' : data.volts.toFixed(1)
  return [
    (sim ? 'SIM  ' : '') + speed + (mph ? ' mph' : ' km/h'),
    rpm + ' rpm   ·   ' + volts + ' V',
  ]
}
