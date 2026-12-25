import * as T from 'three'
type V = [number, number, number]
// Metres, +X toward the nose. Each section gives x, sill width, shoulder
// height, roof height and roof half-width. Batch the paint and glass together.
const sections = [
  [-1.69, 0.55, 0.72, 1.04, 0.55],
  [-1.6, 0.7, 0.9, 1.28, 0.59],
  [-1.38, 0.77, 0.95, 1.4, 0.6],
  [-1.1, 0.79, 0.94, 1.456, 0.59],
  [-0.65, 0.795, 0.91, 1.47, 0.6],
  [-0.18, 0.795, 0.875, 1.45, 0.6],
  [0.14, 0.795, 0.85, 1.39, 0.59],
  [0.83, 0.78, 0.79, 0.9, 0.65],
  [1.16, 0.765, 0.76, 0.84, 0.64],
  [1.45, 0.71, 0.69, 0.76, 0.585],
  [1.62, 0.615, 0.61, 0.67, 0.47],
  [1.715, 0.46, 0.54, 0.58, 0.34],
]
const black = 0x101821,
  chrome = 0xc9dce6,
  paint = 0x78a6c7
class Batch {
  p: number[] = []
  c: number[] = []
  face(color: number, ...points: V[]) {
    const rgb = new T.Color(color)
    for (let i = 2; i < points.length; i++)
      for (const p of [points[0], points[i - 1], points[i]]) {
        this.p.push(...p)
        this.c.push(rgb.r, rgb.g, rgb.b)
      }
  }
  geometry() {
    const g = new T.BufferGeometry()
    g.setAttribute('position', new T.Float32BufferAttribute(this.p, 3))
    g.setAttribute('color', new T.Float32BufferAttribute(this.c, 3))
    g.computeVertexNormals()
    return g
  }
}
export function body() {
  const b = new Batch()
  for (const sign of [-1, 1]) {
    const panel = (i: number): V[] => {
      const [x, w, h, t, r] = sections[i]
      return [
        [x, 0.18, 0],
        [x, 0.18, w * 0.89 * sign],
        [x, 0.27, w * 0.98 * sign],
        [x, 0.53, w * sign],
        [x, h - 0.045, w * 0.99 * sign],
        [x, h, w * 0.958 * sign],
        [x, t - 0.045, r * sign],
        [x, t, r * 0.88 * sign],
        [x, t + 0.014, 0],
      ]
    }
    for (let i = 1; i < sections.length; i++) {
      const a = panel(i - 1),
        d = panel(i)
      const colors = [
        black,
        0x35485d,
        0x5782a7,
        paint,
        0xb5d2e8,
        paint,
        0xb2cfe7,
        0x9ebfde,
      ]
      if (i >= 3 && i <= 7) colors[5] = i === 7 ? 0x182b40 : 0x23384f
      if (i === 7 || i === 2)
        colors[6] = colors[7] = i === 7 ? 0x233951 : 0x142232
      for (let j = 0; j < 8; j++)
        b.face(colors[j], a[j], d[j], d[j + 1], a[j + 1])
      if (i === 1) b.face(black, ...a)
      if (i === 11) b.face(paint, ...d)
    }
    const f = (c: number, ...v: V[]) =>
      b.face(c, ...v.map(([x, y, z]): V => [x, y, z * sign]))
    // Door frames, painted pillars, door cuts and handles
    for (const [x, y, t, w, r] of [
      [-1.37, 0.95, 1.36, 0.74, 0.6],
      [-0.23, 0.88, 1.412, 0.77, 0.6],
      [0.81, 0.79, 0.86, 0.75, 0.66],
    ]) {
      const u = x > 0.6 ? 0.14 : x < -1 ? x + 0.16 : x + 0.018
      f(
        x === -0.23 ? black : chrome,
        [x, y, w + 0.01],
        [x + 0.065, y, w + 0.01],
        [u + 0.065, t, r + 0.014],
        [u, t, r + 0.014],
      )
    }
    for (const x of [-0.22, 0.81]) {
      f(
        0x304c67,
        [x, 0.255, 0.79],
        [x + 0.012, 0.255, 0.79],
        [x + 0.012, 0.81, 0.796],
        [x, 0.81, 0.796],
      )
    }
    for (const x of [-1.04, -0.11]) {
      f(
        0x344c65,
        [x, 0.734, 0.803],
        [x + 0.155, 0.734, 0.803],
        [x + 0.15, 0.77, 0.803],
        [x, 0.77, 0.803],
      )
      f(
        chrome,
        [x, 0.76, 0.808],
        [x + 0.15, 0.76, 0.808],
        [x + 0.14, 0.782, 0.808],
        [x, 0.782, 0.808],
      )
    }
    f(
      black,
      [-0.88, 0.42, 0.801],
      [0.84, 0.42, 0.801],
      [0.86, 0.45, 0.801],
      [-0.9, 0.45, 0.801],
    )
    f(
      0xef233e,
      [-1.686, 0.63, 0.61],
      [-1.59, 0.66, 0.72],
      [-1.48, 1.25, 0.65],
      [-1.615, 1.2, 0.6],
    )
    f(
      0xff3d42,
      [-1.706, 0.64, 0.59],
      [-1.706, 0.65, 0.47],
      [-1.69, 1.06, 0.48],
      [-1.615, 1.2, 0.6],
    )
    // Swept headlights and trapezoidal bumper intake
    f(
      0x26374b,
      [1.726, 0.53, 0.32],
      [1.675, 0.442, 0.6],
      [1.506, 0.56, 0.73],
      [1.27, 0.796, 0.66],
      [1.455, 0.774, 0.48],
    )
    f(
      0xefffff,
      [1.729, 0.56, 0.354],
      [1.687, 0.48, 0.575],
      [1.53, 0.56, 0.726],
      [1.32, 0.798, 0.663],
      [1.48, 0.774, 0.5],
    )
    f(0xffad29, [1.54, 0.56, 0.731], [1.44, 0.64, 0.735], [1.395, 0.744, 0.702])
    f(
      black,
      [1.731, 0.212, 0],
      [1.714, 0.212, 0.46],
      [1.731, 0.436, 0.366],
      [1.734, 0.436, 0],
    )
    for (const y of [0.26, 0.31, 0.36])
      f(
        0x3c4651,
        [1.737, y, 0],
        [1.736, y, 0.385],
        [1.736, y + 0.009, 0.385],
        [1.737, y + 0.009, 0],
      )
    for (const y of [0.48, 0.52])
      f(
        0xffffff,
        [1.74, y + 0.027, 0],
        [1.74, y, 0.107],
        [1.74, y + 0.021, 0.107],
        [1.74, y + 0.056, 0],
      )
    f(
      0x192a38,
      [-1.701, 0.25, 0],
      [-1.701, 0.25, 0.54],
      [-1.701, 0.38, 0.54],
      [-1.701, 0.38, 0],
    )
    f(
      chrome,
      [-1.71, 0.48, 0],
      [-1.71, 0.48, 0.23],
      [-1.71, 0.56, 0.23],
      [-1.71, 0.56, 0],
    )
  }
  return b.geometry()
}
export function rim() {
  const b = new Batch()
  const v = (a: number, r: number, z: number): V => [
    Math.cos(a) * r,
    Math.sin(a) * r,
    z,
  ]
  for (let i = 0; i < 30; i++) {
    const a = (i * Math.PI) / 15,
      h = Math.PI / 15
    b.face(
      0x151821,
      v(a, 0.296, -0.18),
      v(a + h, 0.296, -0.18),
      v(a + h, 0.296, 0),
      v(a, 0.296, 0),
    )
    for (const [inner, outer, z, color] of [
      [0, 0.296, 0.001, 0x151921],
      [0.195, 0.214, 0.005, chrome],
      [0, 0.18, 0.006, 0x374150],
      [0, 0.06, 0.015, chrome],
      [0, 0.032, 0.018, black],
    ]) {
      b.face(
        color,
        v(a, inner, z),
        v(a, outer, z),
        v(a + h, outer, z),
        v(a + h, inner, z),
      )
    }
    if (i % 5 === 0)
      b.face(
        chrome,
        v(a, 0.04, 0.01),
        v(a + 0.15, 0.2, 0.01),
        v(a + 0.47, 0.2, 0.01),
        v(a + 0.75, 0.04, 0.01),
      )
  }
  return b.geometry()
}
