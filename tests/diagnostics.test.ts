import { decode, dtcs } from '../src/services/obd2/parser'
import { simulate } from '../src/services/obd2/simulator'
import { gear, shift } from '../src/utils/gear'
import { Command, Data } from '../src/utils/pids'
import { body, rim } from '../src/three/model'
const cases: [Command, string, keyof Data, number][] = [
  ['010C', '010C\rSEARCHING...\r41 0C 1A F8\r>', 'rpm', 1726],
  ['010C', '7E8 04 41 0C 0F A0 00 00 00', 'rpm', 1000],
  ['010D', '410d64', 'speed', 100],
  ['0105', '41 05 7B', 'coolant', 83],
  ['010F', '410F12', 'intake', -22],
  ['0104', '410480', 'load', 50.196078],
  ['0111', '4111FF', 'throttle', 100],
  ['0106', '410670', 'short', -12.5],
  ['0107', '410790', 'long', 12.5],
  ['ATRV', 'ATRV\r14.2 V\r>', 'volts', 14.2],
  ['010D', '18DAF11003410D3C', 'speed', 60],
  ['010D', '410D00', 'speed', 0],
  ['010C', '0:41 0C 0F\r1:A0', 'rpm', 1000],
]
test.each(cases)('%s response %s', (cmd, raw, key, n) =>
  expect(decode(cmd, raw)?.[key]).toBeCloseTo(n, 4),
)
test.each([
  'NO DATA',
  'STOPPED',
  '410C',
  '410C01',
  '410CFF1',
  '410C12XX',
  '410D0200',
  '?',
  '',
  '7F 01 12',
  '7e81009410c00ff0000',
])('reject %s', (raw) => expect(decode('010C', raw)).toBeNull())
test.each(['NO DATA', '12.V', '14.2', 'wrong 12V', '123V'])(
  'bad voltage %s',
  (raw) => expect(decode('ATRV', raw)).toBeNull(),
)
test('mode 03 without count and with padding', () =>
  expect(dtcs('43 01 71 03 02 00 00')).toEqual(['P0171', 'P0302']))
test('mode 03 with CAN count', () =>
  expect(dtcs('03\r43 02 04 20 02 17>')).toEqual(['P0420', 'P0217']))
test('CAN multi-frame', () =>
  expect(
    dtcs('7E8 10 0A 43 04 01 71 03 01\r7E8 21 03 02 03 03 00 00 00'),
  ).toEqual(['P0171', 'P0301', 'P0302', 'P0303']))
test('ELM numbered frames', () =>
  expect(dtcs('00A\r0:430401710301\r1:03020303')).toHaveLength(4))
test('several ECUs', () =>
  expect(dtcs('43010171\r43020171C123')).toEqual(['P0171', 'U0123']))
test('no codes', () => expect(dtcs('43 00')).toEqual([]))
test.each([
  'NO DATA',
  '43',
  '43 02 01 71',
  '7E8100A430401710301\r7E82203020303',
])('bad DTC %s', (raw) => expect(() => dtcs(raw)).toThrow())
test.each<[number, number, string]>([
  [0, 820, 'N'],
  [45, 0, 'N'],
  [4, 2100, 'N'],
  [16.7, 2000, '1'],
  [31, 2000, '2'],
  [45, 2000, '3'],
  [57.6, 2000, '4'],
  [69.6, 2000, '5'],
])('gear at %d and %d', (v, r, g) => expect(gear(v, r)).toBe(g))
test('rolling radius calibration', () =>
  expect(gear(57.6 * 1.16, 2000, 1.16)).toBe('4'))
test.each<[string, number, string]>([
  ['N', 3000, ''],
  ['5', 3000, ''],
  ['2', 2599, ''],
  ['2', 2600, '↑'],
  ['3', 1400, ''],
  ['3', 1399, '↓'],
  ['1', 1200, ''],
])('shift %s %d', (g, r, a) => expect(shift(g, r)).toBe(a))
test('simulation includes all gears, idle and overheat', () => {
  const cycle = Array.from({ length: 64 }, (_, i) => simulate(i, false))
  expect(new Set(cycle.map((d) => gear(d.speed, d.rpm)))).toEqual(
    new Set(['N', '1', '2', '3', '4', '5']),
  )
  expect(simulate(1, true).coolant).toBeGreaterThan(100)
  expect(cycle[0]).toEqual(simulate(64, false))
})
test.each([body, rim])('finite model buffers %p', (make) => {
  const g = make()
  for (const key of ['position', 'normal', 'color'])
    expect(Array.from(g.getAttribute(key).array).every(Number.isFinite)).toBe(
      true,
    )
  expect(g.getAttribute('position').count % 3).toBe(0)
})
