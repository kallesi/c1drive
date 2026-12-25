import { Buffer } from 'buffer'
import { vehicles } from '../src/utils/car'

const parts: Record<string, [string, string]> = require('../src/three/car.json')

// CarViewManager decodes each part independently, including unsigned indices
// that exceed the signed short range on the JVM.
test.each(['base', 'wheel', 'three', 'five', ...Object.keys(vehicles)])(
  'software renderer can safely read the %s mesh',
  (name) => {
    const [vertices, faces] = parts[name].map((s) => Buffer.from(s, 'base64'))
    expect(vertices.length % 10).toBe(0)
    expect(vertices.length / 10).toBeLessThanOrEqual(65536)
    expect(faces.length % 6).toBe(0)
    expect(faces.length).toBeGreaterThan(0)
    let maximum = 0
    for (let i = 0; i < faces.length; i += 2)
      maximum = Math.max(maximum, faces.readUInt16LE(i))
    expect(maximum).toBeLessThan(vertices.length / 10)
    let paletteIndex = 0
    for (let i = 9; i < vertices.length; i += 10)
      paletteIndex = Math.max(paletteIndex, vertices[i])
    expect(paletteIndex).toBeLessThan(13)
  },
)
