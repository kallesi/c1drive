import json, struct
import sys, base64

f = open(sys.argv[1], "rb")
f.seek(12)
n, t = struct.unpack("II", f.read(8))
j = json.loads(f.read(n))
import numpy as np

f.read(8)
buf = f.read()


def read(i):
    a = j["accessors"][i]
    v = j["bufferViews"][a["bufferView"]]
    return np.frombuffer(
        buf,
        dtype={5126: "<f4", 5125: "<u4", 5123: "<u2"}[a["componentType"]],
        offset=v.get("byteOffset", 0) + a.get("byteOffset", 0),
        count=a["count"] * (3 if a["type"] == "VEC3" else 1),
    ).reshape(a["count"], -1)


meshes = []


def walk(i, m):
    x = j["nodes"][i]
    m = m @ np.array(x.get("matrix", np.eye(4))).reshape(4, 4).T
    if "mesh" in x:
        for p in j["meshes"][x["mesh"]]["primitives"]:
            a = p["attributes"]
            pos = read(a["POSITION"]) @ m[:3, :3].T + m[:3, 3]
            norm = read(a["NORMAL"]) @ np.linalg.inv(m[:3, :3])
            norm /= np.maximum(np.linalg.norm(norm, axis=1)[:, None], 1e-10)
            idx = read(p["indices"]).reshape(-1, 3)
            if np.linalg.det(m[:3, :3]) < 0:
                idx = idx[:, ::-1]
            meshes.append((pos, norm, idx, p["material"]))
    for c in x.get("children", []):
        walk(c, m)


walk(0, np.eye(4))
# 3DDomino, Citroen C1, CC BY 4.0. See ATTRIBUTION.md.
assert "334053c217c749c2ab12f664050c9435" in j["asset"]["extras"]["source"]
parts = {}


def add(group, p, n, t, c):
    parts.setdefault(group, []).append((p, n, t, c))


for i, (p, n, t, c) in enumerate(meshes):
    if i < 15 or i >= 212:
        if 10 <= i < 15:
            add("wheel", p - [-273.9, 71.1, 179.1], n, t, c)
        continue
    # Separate factory badges for the other profiles.
    if i in (178, 179, 187, 188, 189, 147):
        group = "C1"
    else:
        group = "base"
    if i in (101, 108):
        c = 2
    if i in (198, 205):
        c = 12
    if i in (32, 116):
        group = "lenses"
    add(group, p, n, t, c)
    if i in (129, 130, 138, 140, 141, 143, 174, 175):
        add("five", p + [157, 8, 0], n, t, c)
# Sample the actual skin of the car for the trim and second door outlines.
faces = np.vstack([p[t] for p, n, t, c in parts["base"] if c in [2, 5, 12]])
faces = faces[(faces[:, :, 2].min(axis=1) > 110)]


def skin(x, y):
    a, b, c = faces.transpose(1, 0, 2)
    u, v = b - a, c - a
    d = u[:, 0] * v[:, 1] - u[:, 1] * v[:, 0]
    d[np.abs(d) < 1e-8] = 1e-8
    xx, yy = x - a[:, 0], y - a[:, 1]
    r = (xx * v[:, 1] - yy * v[:, 0]) / d
    s = (yy * u[:, 0] - xx * u[:, 1]) / d
    return max(
        (a[:, 2] + r * u[:, 2] + s * v[:, 2])[(r >= 0) & (s >= 0) & (s + r <= 1)],
        default=0,
    )


def line(group, path, width, c, depth):
    for side in (-1, 1):
        points = []
        for start, end in zip(path, path[1:]):
            dx, dy = np.subtract(end, start)
            length = np.hypot(dx, dy)
            for x, y in np.linspace(start, end, max(2, int(length / 4))):
                z = skin(x, y)
                if z < 110:
                    continue
                for direction in [-1, 1]:
                    points.append(
                        [
                            x + direction * dy / length * width / 2,
                            y - direction * dx / length * width / 2,
                            side * (z + depth),
                        ]
                    )
        if len(points) > 2:
            t = np.array(
                [
                    [i, i + 1, i + 2] if i % 2 == 0 else [i + 1, i, i + 2]
                    for i in range(len(points) - 2)
                ]
            )
            add(
                group, np.array(points), np.tile([0, 0.1, side], (len(points), 1)), t, c
            )


line("base", [(-153, 141), (199, 151)], 10, 4, 2.4)
line("five", [(123, 90), (124, 240), (138, 363)], 2, 5, 2)
line("five", [(251, 171), (284, 222), (293, 253), (298, 318)], 2, 5, 2)
line("five", [(122, 245), (139, 363)], 16, 2, 4.2)
line("three", [(122, 245), (139, 363)], 10, 4, 4.2)


# Profile-specific trim, upper grilles and badge silhouettes.
def front(group, coords, c, x=421):
    pts = np.array([[-x, y, z] for y, z in coords])
    add(
        group,
        pts,
        np.tile([-1, 0, 0], (len(pts), 1)),
        np.array([[0, i - 1, i] for i in range(2, len(pts))]),
        c,
    )


for group in ("Aygo", "107"):
    if group == "Aygo":
        front(group, [(153, -85), (181, -108), (184, 108), (153, 85)], 5)
        for w, h in [(26, 17), (7, 16), (20, 7)]:
            for a in np.linspace(0, 2 * np.pi, 34):
                front(
                    group,
                    [
                        (177 + r * h * np.cos(k), r * w * np.sin(k))
                        for r, k in [(1, a), (1, a + 0.19), (0.8, a + 0.19), (0.8, a)]
                    ],
                    8,
                    422,
                )
    else:
        front(group, [(89, -108), (176, -137), (177, 137), (89, 108)], 4, 426)
        front(group, [(105, -109), (112, -110), (112, 110), (105, 109)], 8, 427)
        front(group, [(175, 0), (192, -20), (213, -19), (213, 19), (192, 20)], 5, 417)
        front(group, [(182, 0), (198, -10), (207, 9), (193, 7)], 8, 418)


def pack(arr, wheel):
    points = []
    tri = []
    count = 0
    for p, n, t, c in arr:
        # Merge fine tread and subpixel detail, preserving material edges.
        cell = 3.6 if wheel else (1.45 if len(t) > 1000 else 0.45)
        key = np.round(p / cell)
        _, ix, inv = np.unique(key, axis=0, return_index=True, return_inverse=True)
        inv = inv.reshape(-1)
        t = inv[t]
        t = t[np.all(t != np.roll(t, 1, axis=1), axis=1)]
        if not len(t):
            continue
        p = p[ix] / [-248, 260, -257]
        n = n[ix] * [-1, 1, -1]
        pos = np.round(p * 10000).astype("<i2").view("u1").reshape(-1, 6)
        normal = np.round(n * 126).astype("i1").view("u1")
        points.append(np.column_stack((pos, normal, np.full(len(p), c, "u1"))))
        tri.append(t + count)
        count += len(p)
    assert count < 65535
    print(count, sum(len(t) for t in tri))
    enc = lambda x: base64.b64encode(x.tobytes()).decode()
    return [enc(np.vstack(points)), enc(np.vstack(tri).astype("<u2"))]


data = {k: pack(v, k == "wheel") for k, v in parts.items()}
json.dump(data, open("src/three/car.json", "w"))
