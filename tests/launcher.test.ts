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

test('C1 body stays in the five-door envelope and shares normals at the roof seam', () => {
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
  expect(Math.abs(max.y - 1.47)).toBeLessThan(0.03)
  const p = mesh.getAttribute('position')
  const normal = mesh.getAttribute('normal')
  const seam = []
  for (let i = 0; i < p.count; i++) {
    if (Math.abs(p.getZ(i)) < 0.0001 && p.getY(i) > 1.42)
      seam.push(normal.getZ(i))
  }
  expect(seam.length).toBeGreaterThan(10)
  expect(seam.every((z) => Math.abs(z) < 0.001)).toBe(true)
})
import * as packed from '../src/three/packed'
import { rim } from '../src/three/model'
test('bundled mesh retains every triangle, normal and paint color', () => {
  for (const [source, compressed] of [
    [body(0xff0022), packed.body(0xff0022)],
    [rim(), packed.rim()],
  ]) {
    const restored = compressed.toNonIndexed()
    for (const key of ['position', 'normal', 'color']) {
      const original = source.getAttribute(key).array
      const copy = restored.getAttribute(key).array
      expect(copy.length).toBe(original.length)
      expect(copy.every((n, i) => n === original[i])).toBe(true)
    }
    expect(compressed.getAttribute('position').count).toBeLessThan(
      source.getAttribute('position').count,
    )
  }
})
