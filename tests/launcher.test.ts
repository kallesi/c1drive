import {
  primaryShortcut,
  defaultApp,
  findCPLink,
  timeParts,
} from '../src/utils/apps'
import { body } from '../src/three/model'
const apps = [
  { name: 'Phone', id: 'com.vendor.cplink/.Main' },
  { name: 'CP Link', id: 'com.vendor.player/.Main' },
  { name: 'Files', id: 'com.android.documentsui/.Files' },
]
test('prefers CPLink launcher label over package and generic phone apps', () =>
  expect(findCPLink(apps)).toBe(apps[1]))
test('detects an OEM CPLink package', () =>
  expect(findCPLink(apps.slice(0, 1))).toBe(apps[0]))
test('does not guess at unrelated apps', () =>
  expect(findCPLink(apps.slice(2))).toBeUndefined())
test('selects the installed file manager or leaves the slot empty', () => {
  expect(defaultApp('files', apps)).toBe(apps[2])
  expect(defaultApp('calculator', apps)).toBeUndefined()
})
test('date and 24h time use local calendar', () =>
  expect(timeParts(new Date(2024, 1, 29, 0, 3), false)).toEqual({
    day: 'Thursday',
    date: '29 February 2024',
    time: '00:03',
    period: '',
  }))
test.each([
  [0, '12:09', 'AM'],
  [12, '12:09', 'PM'],
  [23, '11:09', 'PM'],
] as const)('12h clock at %d', (hour, time, period) =>
  expect(timeParts(new Date(2024, 2, 1, hour, 9), true)).toMatchObject({
    time,
    period,
  }),
)
test('paint affects geometry colours without moving the shell', () => {
  const a = body(0xff0000),
    b = body(0x0000ff)
  const colors = b.getAttribute('color').array
  const positions = b.getAttribute('position').array
  expect(
    a.getAttribute('color').array.some((value, i) => value !== colors[i]),
  ).toBe(true)
  expect(
    a
      .getAttribute('position')
      .array.every((value, i) => value === positions[i]),
  ).toBe(true)
})
test('a custom primary app replaces the target, label and icon', () => {
  const calculator = {
    name: 'Calculator',
    icon: 'data:image/png;base64,abc',
    id: 'com.android.calculator2/.Calculator',
  }
  expect(primaryShortcut(calculator.id, [...apps, calculator])).toEqual({
    app: calculator,
    label: 'Calculator',
  })
})
test('restoring the primary shortcut finds CPLink again', () => {
  expect(primaryShortcut('', apps)).toEqual({ app: apps[1], label: 'CPLink' })
})
test('removed custom apps reopen the picker without launching CPLink', () => {
  expect(primaryShortcut('missing', apps)).toEqual({
    app: undefined,
    label: 'Choose app',
  })
})

test('C1 body stays in the five-door envelope including the roof antenna', () => {
  const mesh = body()
  mesh.computeBoundingBox()
  const { min, max } = mesh.boundingBox!
  expect(Math.abs(max.x - min.x - 3.435)).toBeLessThan(0.01)
  // Mirror stalks extend beyond the body. Measure width at the fenders.
  const positions = mesh.getAttribute('position')
  let width = 0
  for (let i = 0; i < positions.count; i++) {
    if (positions.getY(i) < 0.7)
      width = Math.max(width, 2 * Math.abs(positions.getZ(i)))
  }
  expect(Math.abs(width - 1.63)).toBeLessThan(0.03)
  expect(Math.abs(max.y - 1.67)).toBeLessThan(0.03)
})
import { channels, legible, rgbHex } from '../src/utils/car'
test.each(['#2477CC', '#000000', '#FFFFFF', '#C1249D'])(
  'RGB slider roundtrip %s',
  (hex) => expect(rgbHex(channels(hex))).toBe(hex),
)
test('accent guard and channel bounds', () => {
  expect(legible('#090909')).toBe(false)
  expect(legible('#00D1FF')).toBe(true)
  expect(rgbHex([-1, 11.8, 266])).toBe('#000CFF')
})
test.each(['C1', 'Aygo', '107'] as const)(
  'indexed %s model with three and five doors',
  (vehicle) => {
    const three = body(0x2477cc, vehicle, 3),
      five = body(0x2477cc, vehicle, 5)
    expect(five.index!.count).toBeGreaterThan(three.index!.count)
    for (const mesh of [three, five]) {
      expect(
        mesh.index!.array.every((i) => i < mesh.getAttribute('position').count),
      ).toBe(true)
      expect(mesh.getAttribute('normal').array.every(Number.isFinite)).toBe(
        true,
      )
    }
  },
)
import { gaugeText } from '../src/utils/gauge'
const atNoon = new Date(2026, 1, 1, 12, 30)
test('overlay shows a clock without the ECU', () =>
  expect(gaugeText(atNoon, undefined, false, true, false)).toEqual([
    '12:30 PM',
    'OBD2 offline',
  ]))
test('overlay flags simulation and converts speed', () =>
  expect(
    gaugeText(atNoon, { speed: 100, rpm: 1860, volts: 14 }, true, false, true),
  ).toEqual(['SIM  62 mph', '1860 rpm   ·   14.0 V']))
test('overlay never defaults an absent PID to zero', () =>
  expect(gaugeText(atNoon, { speed: 0 }, false, false, false)).toEqual([
    '0 km/h',
    '– rpm   ·   – V',
  ]))
import { renderScale } from '../src/utils/resolution'
test('4 samples per pixel on a head unit', () =>
  expect(renderScale(480, 327, true)).toBe(2))
test('ultrawide GPU budget', () =>
  expect(renderScale(2000, 900, true) ** 2 * 2000 * 900).toBeLessThanOrEqual(
    2200001,
  ))
test('native-resolution performance option', () =>
  expect(renderScale(480, 327, false)).toBe(1))
