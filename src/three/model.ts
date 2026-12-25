// Adapted from 3DDomino's Citroen C1 (CC BY 4.0), see ATTRIBUTION.md.
import { Buffer } from 'buffer'
import { BufferAttribute, BufferGeometry, Color } from 'three'
import type { Vehicle } from '../utils/car'
const parts: Record<string, [string, string]> = require('./car.json')
function geometry(keys: string[], paint: number) {
  const palette = [
    0x191c21,
    0xc0c9d6,
    paint,
    0xeb2632,
    0x15181c,
    0x12161a,
    0xe2f3ff,
    0xd02231,
    0xc5d5e0,
    0x536375,
    0x080f1c,
    0x172b40,
    0x20344a,
  ].map((c) => new Color(c))
  const buffers = keys.map((key) =>
    parts[key].map((s) => Buffer.from(s, 'base64')),
  )
  const count = buffers.reduce((sum, [v]) => sum + v.length / 10, 0)
  const index = new Uint16Array(
    buffers.reduce((sum, [, f]) => sum + f.length / 2, 0),
  )
  const p = new Float32Array(count * 3),
    n = new Float32Array(count * 3),
    rgb = new Float32Array(count * 3)
  let start = 0,
    offset = 0
  for (const [bytes, faces] of buffers) {
    const v = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength)
    const f = new DataView(faces.buffer, faces.byteOffset, faces.byteLength)
    if (start === 0 && faces.byteOffset % 2 === 0) {
      index.set(
        new Uint16Array(faces.buffer, faces.byteOffset, faces.length / 2),
      )
      offset = faces.length / 2
    } else
      for (let i = 0; i < faces.length; i += 2)
        index[offset++] = start + f.getUint16(i, true)
    for (let i = 0; i < bytes.length; i += 10) {
      const j = 3 * start++
      for (let a = 0; a < 3; a++) {
        p[j + a] = v.getInt16(i + 2 * a, true) * 0.0001
        n[j + a] = v.getInt8(i + 6 + a) / 126
      }
      const id = bytes[i + 9]
      const gain =
        id === 2
          ? 0.37 + Math.min(1, Math.max(0, (p[j + 1] - 0.37) / 0.48)) * 0.85
          : 1
      rgb[j] = palette[id].r * gain
      rgb[j + 1] = palette[id].g * gain
      rgb[j + 2] = palette[id].b * gain
    }
  }
  const g = new BufferGeometry()
  g.setIndex(new BufferAttribute(index, 1))
  g.setAttribute('position', new BufferAttribute(p, 3))
  g.setAttribute('normal', new BufferAttribute(n, 3))
  g.setAttribute('color', new BufferAttribute(rgb, 3))
  return g
}
export const body = (
  paint = 0x2477cc,
  vehicle: Vehicle = 'C1',
  doors: 3 | 5 = 5,
) => geometry(['base', vehicle, doors === 5 ? 'five' : 'three'], paint)
export const rim = () => geometry(['wheel'], 0)

export const lenses = () => geometry(['lenses'], 0)
