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
  [0.135, 0.795, 0.85, 1.365, 0.566],
  [0.84, 0.78, 0.789, 0.92, 0.645],
  [1.16, 0.765, 0.76, 0.84, 0.64],
  [1.45, 0.713, 0.686, 0.787, 0.585],
  [1.62, 0.633, 0.59, 0.695, 0.47],
  [1.715, 0.46, 0.506, 0.586, 0.34],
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
  geometry(smooth = false) {
    const g = new T.BufferGeometry()
    g.setAttribute('position', new T.Float32BufferAttribute(this.p, 3))
    g.setAttribute('color', new T.Float32BufferAttribute(this.c, 3))
    g.computeVertexNormals()
    if (smooth) {
      // Weld surface normals by station while preserving the separate material colors.
      const normals = g.getAttribute('normal')
      const sums = new Map<string, T.Vector3>()
      const keys: string[] = []
      for (let i = 0; i < normals.count; i++) {
        const key = this.p
          .slice(3 * i, 3 * i + 3)
          .map((n) => Math.round(n * 100000))
          .join('/')
        keys.push(key)
        const n = new T.Vector3().fromBufferAttribute(normals, i)
        sums.set(key, (sums.get(key) ?? new T.Vector3()).add(n))
      }
      sums.forEach((n) => n.normalize())
      keys.forEach((key, i) => {
        const n = sums.get(key)!
        normals.setXYZ(i, n.x, n.y, n.z)
      })
    }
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
        [x + (i === 7 ? 0.072 : i === 6 ? 0.04 : 0), t + 0.022, 0],
      ]
    }
    for (let i = 1; i < sections.length; i++) {
      const a = panel(i - 1),
        d = panel(i)
      const colors = [black, shade, paint, paint, paint, paint, paint, paint]
      if (i >= 3 && i <= 7) colors[5] = 0x182c43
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
        const sample = (t: number, u: number): V => {
          const before = at(Math.max(j - 1, 0), t),
            start = at(j, t),
            end = at(j + 1, t),
            after = at(Math.min(j + 2, 8), t)
          return start.map((x, m) => {
            const delta = end[m] - x
            // Keep the side glass taut and roll the roof edges and fenders.
            const slope = (a: number) =>
              delta * Math.max(0, Math.min(1.7, a / (delta || 1)))
            const left = slope((end[m] - before[m]) / 2)
            const right = j === 7 && m === 1 ? 0 : slope((after[m] - x) / 2)
            return (
              x +
              delta * u * u * (3 - 2 * u) +
              u * (1 - u) * ((1 - u) * left - u * right)
            )
          }) as V
        }
        const rows = j === 7 ? 8 : 4
        for (let n = 0; n < 6; n++)
          for (let k = 0; k < rows; k++) {
            const t = n / 6,
              u = k / rows,
              v = (k + 1) / rows,
              e = (n + 1) / 6
            const points = [
              sample(t, u),
              sample(e, u),
              sample(e, v),
              sample(t, v),
            ]
            const rubber =
              (j === 5 && i === 3 && n === 0) ||
              (i === 7 && j >= 6 && (n === 0 || n === 5))
            b.face(
              rubber ? black : colors[j],
              ...(sign < 0
                ? [points[0], points[3], points[2], points[1]]
                : points),
            )
          }
      }
      if (i === 1 || i === 11) {
        const edge = i === 1 ? a : d
        const center: V = [edge[0][0], 0.42, 0]
        for (let k = 1; k < edge.length; k++) {
          const pts = [center, edge[k - 1], edge[k]]
          b.face(
            i === 1 ? black : paint,
            ...(sign * (i === 1 ? -1 : 1) > 0 ? pts.reverse() : pts),
          )
        }
      }
    }
    const f = (c: number, ...v: V[]) =>
      b.face(
        c,
        ...(sign < 0 ? v.reverse() : v).map(([x, y, z]): V => [x, y, z * sign]),
      )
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
        u = Math.cos(a) * r * (1 - 0.19 * y)
      return [
        1.622 - 0.121 * y - 0.082 * u + depth,
        0.644 + 0.15 * y + depth * 0.45,
        0.506 + 0.135 * u + 0.044 * y + depth * 0.46,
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
          v = Math.sin(angle) * r - 0.18
        return [
          1.636 - 0.121 * v - 0.082 * u + off,
          0.644 + 0.15 * v + off,
          0.506 + 0.135 * u + 0.044 * v + off,
        ]
      }
      for (const [radius, depth, c] of [
        [0.67, 0.002, 0x243546],
        [0.6, 0.005, 0x98b1c7],
        [0.48, 0.008, 0xe6faff],
        [0.29, 0.011, 0x587891],
        [0.19, 0.014, 0xffffff],
      ]) {
        f(c, disc(a, 0, depth), disc(a, radius, depth), disc(d, radius, depth))
      }
      for (const [cx, cy, cz, radius, tint] of [
        [1.544, 0.728, 0.572, 0.031, 0xff950a],
        [1.68, 0.321, 0.535, 0.059, black],
        [1.685, 0.321, 0.535, 0.041, chrome],
        [1.691, 0.321, 0.535, 0.029, 0x62839a],
      ]) {
        const dot = (t: number): V => [
          cx - 0.44 * radius * Math.cos(t),
          cy + radius * Math.sin(t),
          cz + radius * Math.cos(t),
        ]
        f(tint, [cx, cy, cz], dot(a), dot(d))
      }
    }
    // Mirror stalks and rear door shut line
    f(
      black,
      [0.52, 0.823, 0.754],
      [0.64, 0.82, 0.755],
      [0.629, 0.9, 0.882],
      [0.55, 0.9, 0.88],
    )
    f(
      0x364e62,
      [-1.28, 0.934, 0.79],
      [-1.269, 0.934, 0.79],
      [-1.23, 0.647, 0.797],
      [-1.24, 0.647, 0.797],
    )
    // Facelift grille and bright surround
    const grille = (a: number, r: number): V => [
      1.746 - 0.027 * Math.sin(a) ** 2,
      0.345 +
        0.147 * Math.sign(Math.cos(a)) * Math.abs(Math.cos(a)) ** 0.61 * r,
      (0.448 - 0.046 * Math.cos(a)) * Math.abs(Math.sin(a)) ** 0.63 * r,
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
      0xe0e7eb,
      [1.762, 0.296, 0],
      [1.762, 0.296, 0.233],
      [1.762, 0.392, 0.233],
      [1.762, 0.392, 0],
    )
    // Plate lettering
    if (sign > 0)
      for (const [y, z, h, w] of [
        [0.31, 0.003, 0.067, 0.012],
        [0.31, 0.003, 0.011, 0.043],
        [0.366, 0.003, 0.011, 0.043],
        [0.31, -0.042, 0.067, 0.012],
        [0.363, -0.03, 0.012, 0.01],
      ]) {
        f(
          black,
          [1.764, y, z],
          [1.764, y, z + w],
          [1.764, y + h, z + w],
          [1.764, y + h, z],
        )
      }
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
  // Compress only the overhangs, keeping the 2.34 m axle spacing intact.
  for (let i = 0; i < b.p.length; i += 3) {
    const x = b.p[i]
    if (x > 1.54) b.p[i] = 1.54 + (x - 1.54) * 0.785
    if (x < -1.54) b.p[i] = -1.54 + (x + 1.54) * 0.92
    b.p[i + 1] *= 1.47 / 1.492
  }
  return b.geometry(true)
}
export function rim() {
  const b = new Batch()
  const v = (a: number, r: number, z: number): V => [
    Math.cos(a) * r,
    Math.sin(a) * r,
    z,
  ]
  for (let i = 0; i < 60; i++) {
    const a = (i * Math.PI) / 30,
      h = Math.PI / 30
    b.face(
      0x151821,
      v(a, 0.296, -0.18),
      v(a + h, 0.296, -0.18),
      v(a + h, 0.296, 0),
      v(a, 0.296, 0),
    )
    for (const [inner, outer, z, color] of [
      [0, 0.296, 0.001, 0x151921],
      [0.251, 0.258, 0.003, 0x2d3440],
      [0.218, 0.222, 0.004, 0x3c4656],
      [0.195, 0.208, 0.005, chrome],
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
    if (i % 12 === 0 || i % 12 === 3)
      b.face(
        chrome,
        v(a, 0.04, 0.01),
        v(a + 0.15, 0.2, 0.01),
        v(a + 0.266, 0.2, 0.01),
        v(a + 0.41, 0.04, 0.01),
      )
  }
  return b.geometry()
}
