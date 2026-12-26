"""Rebuild the bundled equirectangular coastline from Natural Earth's 110m land."""
import hashlib
import io
from pathlib import Path
import struct
import sys
import zipfile

source = Path(sys.argv[1]).read_bytes()
if hashlib.sha256(source).hexdigest() != '1926c621afd6ac67c3f36639bb1236134a48d82226dc675d3e3df53d02d2a3de':
    raise SystemExit('Expected Natural Earth ne_110m_land.zip 4.0.0')
data = zipfile.ZipFile(io.BytesIO(source)).read('ne_110m_land.shp')
offset = 100
out = Path(__file__).resolve().parents[1] / 'app/src/main/assets/land.bin'
with out.open('wb') as fp:
    while offset < len(data):
        length = struct.unpack_from('>I', data, offset + 4)[0] * 2
        start = offset + 8
        offset = start + length
        assert struct.unpack_from('<I', data, start)[0] == 5
        rings, points = struct.unpack_from('<II', data, start + 36)
        parts = struct.unpack_from(f'<{rings}I', data, start + 44) + (points,)
        for a, b in zip(parts, parts[1:]):
            fp.write(struct.pack('>H', b-a))
            for i in range(a, b):
                x, y = struct.unpack_from('<dd', data, start+44+rings*4+i*16)
                fp.write(struct.pack('>hh', round(x*180), round(y*180)))
    fp.write(b'\0\0')
