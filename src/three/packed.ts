import { BufferGeometry, Color, Float32BufferAttribute } from 'three'
type Packed = {
  position: number[]
  normal: number[]
  palette: number[]
  colors: number[]
  index: number[]
}
const { shell, wheel } = require('./c1.json') as {
  shell: Packed
  wheel: Packed
}
function finishes(hex: number) {
  const base = new Color(hex)
  return [
    hex,
    base.clone().lerp(new Color(0xffffff), 0.18).getHex(),
    base.clone().multiplyScalar(0.62).getHex(),
  ]
}
function unpack(data: Packed, paint?: number) {
  const defaults = finishes(0x83b6d7),
    chosen = finishes(paint ?? 0x83b6d7)
  const palette = data.palette.map(
    (c) => new Color(chosen[defaults.indexOf(c)] ?? c),
  )
  const g = new BufferGeometry()
  g.setAttribute('position', new Float32BufferAttribute(data.position, 3))
  g.setAttribute('normal', new Float32BufferAttribute(data.normal, 3))
  g.setIndex(data.index)
  const rgb = new Float32Array(data.colors.length * 3)
  data.colors.forEach((id, i) => palette[id].toArray(rgb, 3 * i))
  g.setAttribute('color', new Float32BufferAttribute(rgb, 3))
  return g
}
export const body = (paint: number) => unpack(shell, paint)
export const rim = () => unpack(wheel)
