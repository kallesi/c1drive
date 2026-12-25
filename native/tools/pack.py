"""Produce compact little-endian meshes without loading JSON/Base64 on the head unit."""
from pathlib import Path
import base64
import json
import struct

root = Path(__file__).resolve().parents[1]
parts = json.loads((root.parent / 'src/three/car.json').read_text())
target = root / 'app/src/main/assets'
for name, blocks in parts.items():
    if name == 'lenses':
        continue
    vertices, faces = [base64.b64decode(block, validate=True) for block in blocks]
    assert len(vertices) % 10 == len(faces) % 6 == 0
    assert max(vertices[9::10]) < 13
    assert max(index for index, in struct.iter_unpack('<H', faces)) < len(vertices)//10 <= 65536
    (target / (name + '.mesh')).write_bytes(struct.pack('>II', len(vertices), len(faces)) + vertices + faces)
