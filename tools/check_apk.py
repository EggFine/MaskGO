"""Check the installable module, including actual class definitions after shrinking."""
import struct
import sys
from zipfile import ZipFile


def classes(dex):
    assert dex.startswith(b'dex\n')
    def word(pos):
        return struct.unpack_from('<I', dex, pos)[0]
    for i in range(word(96)):
        type_id = word(word(100) + i * 32)
        string_id = word(word(68) + type_id * 4)
        pos = word(word(60) + string_id * 4)
        while dex[pos] & 128:
            pos += 1
        pos += 1
        yield dex[pos:dex.index(b'\x00', pos)].decode('utf-8', 'replace')


with ZipFile(sys.argv[1]) as apk:
    meta = 'META-INF/xposed/'
    entry = apk.read(meta + 'java_init.list').decode().strip()
    assert entry == 'com.eggfine.maskgo.hook.MaskModule'
    assert not apk.read(meta + 'scope.list').strip()
    prop = dict(line.split('=', 1) for line in apk.read(meta + 'module.prop').decode().splitlines())
    assert prop == dict(minApiVersion='102', targetApiVersion='102', staticScope='false',
                        exceptionMode='protective', autoHotReload='false')
    assert apk.getinfo('assets/land.bin').file_size == 20830
    declared = {c for path in apk.namelist() if path.endswith('.dex') for c in classes(apk.read(path))}
    assert 'L' + entry.replace('.', '/') + ';' in declared
    assert 'Lio/github/libxposed/service/XposedProvider;' in declared
    assert not any(c.startswith(('Lio/github/libxposed/api/', 'Lcom/privacymask/xposed/',
                                 'Lcom/eggfine/maskgo/test/')) for c in declared)
    print('PASS entry, API 102, dynamic scope, service, offline coastline, class filter')
