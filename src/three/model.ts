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
  chrome = 0xc9dce6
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
export function body(paint = 0x83b6d7) {
  const base = new T.Color(paint)
  const light = base.clone().lerp(new T.Color(0xffffff), 0.18).getHex()
  const shade = base.clone().multiplyScalar(0.62).getHex()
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
      const colors = [black, shade, shade, paint, light, paint, light, paint]
      if (i >= 3 && i <= 7) colors[5] = i === 7 ? 0x182b40 : 0x23384f
      if (i === 7 || i === 2)
        colors[6] = colors[7] = i === 7 ? 0x233951 : 0x142232
      for (let j = 0; j < 8; j++) {
        // Round the roof, haunches and bonnet between the measured stations.
        const prev = panel(Math.max(0, i - 2)),
          next = panel(Math.min(sections.length - 1, i + 1))
        const at = (k: number, t: number): V =>
          a[k].map((p, m) => {
            const q = d[k][m],
              u = (q - prev[k][m]) * 0.5,
              v = (next[k][m] - p) * 0.5
            return (
              p +
              (q - p) * t * t * (3 - 2 * t) +
              t * (1 - t) * ((1 - t) * u - t * v)
            )
          }) as V
        for (let n = 0; n < 4; n++) {
          let c = colors[j]
          if (i === 7 && j >= 6) c = [0x30485e, 0x253d54, 0x1c3147, 0x16283a][n]
          b.face(
            c,
            at(j, n / 4),
            at(j, (n + 1) / 4),
            at(j + 1, (n + 1) / 4),
            at(j + 1, n / 4),
          )
        }
      }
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
    // Round wheel openings with a recessed liner and a rolled painted lip.
    for (const cx of [-1.154, 1.185]) {
      const arc = (a: number, r: number, z: number): V => [
        cx + Math.cos(a) * r,
        0.3 + Math.sin(a) * r,
        z,
      ]
      for (let j = 0; j < 28; j++) {
        const a = -0.28 + (j * 3.7) / 28,
          d = a + 3.7 / 28
        for (const [inner, outer, z1, z2, c] of [
          [0.276, 0.311, 0.813, 0.818, black],
          [0.311, 0.325, 0.818, 0.824, shade],
          [0.325, 0.348, 0.824, 0.788, light],
        ]) {
          f(
            c,
            arc(a, inner, z1),
            arc(d, inner, z1),
            arc(d, outer, z2),
            arc(a, outer, z2),
          )
        }
      }
    }
    // Side window rubbers, front quarter light, and sill.
    f(
      black,
      [-1.32, 0.933, 0.761],
      [-0.2, 0.856, 0.774],
      [0.79, 0.779, 0.761],
      [0.79, 0.801, 0.761],
      [-0.2, 0.88, 0.774],
      [-1.32, 0.956, 0.761],
    )
    f(
      black,
      [0.54, 0.816, 0.767],
      [0.574, 0.816, 0.768],
      [0.501, 1.102, 0.642],
      [0.472, 1.116, 0.642],
    )
    f(
      light,
      [-0.84, 0.249, 0.793],
      [0.88, 0.249, 0.793],
      [0.865, 0.265, 0.796],
      [-0.84, 0.265, 0.796],
    )
    // High-mounted teardrop lenses, circular reflectors and amber repeaters.
    const lens = (a: number, r: number, depth: number): V => {
      const y = Math.sin(a) * r,
        u = Math.cos(a) * r * (1 - 0.26 * y)
      return [
        1.617 - 0.138 * y - 0.069 * u + depth,
        0.633 + 0.153 * y + depth * 0.45,
        0.525 + 0.139 * u + 0.026 * y + depth * 0.46,
      ]
    }
    for (let j = 0; j < 36; j++) {
      const a = (j * Math.PI) / 18,
        d = ((j + 1) * Math.PI) / 18
      for (const [r1, r2, z, c] of [
        [0, 0.82, 0.004, 0xdcf3fe],
        [0.82, 0.95, 0.003, chrome],
        [0.95, 1.04, 0.002, black],
      ]) {
        f(c, lens(a, r1, z), lens(d, r1, z), lens(d, r2, z), lens(a, r2, z))
      }
      const disc = (angle: number, r: number, off: number): V => {
        const u = Math.cos(angle) * r,
          v = Math.sin(angle) * r - 0.13
        return [
          1.644 - 0.138 * v - 0.069 * u + off,
          0.633 + 0.153 * v + off,
          0.529 + 0.139 * u + 0.026 * v + off,
        ]
      }
      for (const [radius, depth, c] of [
        [0.6, 0.002, 0x263e50],
        [0.53, 0.005, 0xa0bdd1],
        [0.4, 0.009, 0xf4ffff],
        [0.16, 0.012, chrome],
      ]) {
        f(c, disc(a, 0, depth), disc(a, radius, depth), disc(d, radius, depth))
      }
    }
    f(
      0xffad29,
      [1.539, 0.731, 0.605],
      [1.527, 0.697, 0.664],
      [1.484, 0.757, 0.625],
    )
    // Facelift grille and bright surround
    const grille = (a: number, r: number): V => [
      1.75 - 0.037 * Math.sin(a) ** 2,
      0.342 + 0.149 * Math.cos(a) * r,
      0.469 * Math.sin(a) * r,
    ]
    for (let j = 0; j < 32; j++) {
      const a = (j * Math.PI) / 32,
        d = ((j + 1) * Math.PI) / 32
      f(black, [1.751, 0.341, 0], grille(a, 1), grille(d, 1))
      f(chrome, grille(a, 1), grille(d, 1), grille(d, 1.068), grille(a, 1.068))
    }
    for (const y of [0.24, 0.277, 0.314, 0.351, 0.388, 0.425]) {
      const w = 0.43 * Math.sqrt(1 - ((y - 0.34) / 0.15) ** 2)
      f(
        0x36424e,
        [1.754, y, 0],
        [1.747, y, w],
        [1.747, y + 0.009, w],
        [1.754, y + 0.009, 0],
      )
    }
    f(
      0x192530,
      [1.762, 0.296, 0],
      [1.762, 0.296, 0.233],
      [1.762, 0.392, 0.233],
      [1.762, 0.392, 0],
    )
    for (const y of [0.515, 0.563])
      f(
        0xf6fdff,
        [1.738, y + 0.032, 0],
        [1.733, y, 0.11],
        [1.733, y + 0.025, 0.11],
        [1.738, y + 0.06, 0],
      )
    // Glass tailgate, brake light and wiper
    f(
      0x142433,
      [-1.712, 0.665, 0],
      [-1.709, 0.665, 0.496],
      [-1.704, 1.02, 0.52],
      [-1.617, 1.269, 0.5],
      [-1.617, 1.269, 0],
    )
    f(
      0xff2031,
      [-1.624, 1.247, 0],
      [-1.624, 1.247, 0.167],
      [-1.624, 1.275, 0.167],
      [-1.624, 1.275, 0],
    )
    if (sign > 0)
      f(
        0x070b10,
        [-1.719, 0.779, 0],
        [-1.719, 0.881, 0.43],
        [-1.719, 0.897, 0.43],
        [-1.719, 0.802, 0],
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
        v(a + 0.38, 0.2, 0.01),
        v(a + 0.75, 0.04, 0.01),
      )
  }
  return b.geometry()
}
