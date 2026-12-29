"""Build deterministic, independently cacheable modules from the verified release."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import zipfile

ABIS = ('arm64-v8a', 'armeabi-v7a', 'x86_64')


def contract(apk):
    digest = hashlib.sha256(b'fcc-cloud-v1\0')
    def add(name, data):
        digest.update(name.encode() + b'\0' + hashlib.sha256(data).digest())
    for name in sorted(apk.namelist()):
        if name in ('AndroidManifest.xml', 'resources.arsc') or name.startswith('res/'):
            add(name, apk.read(name))
    # Parent-loaded Android entry points, verifier and dependency graph.
    for path in ('gradle/libs.versions.toml', 'app/build.gradle.kts',
                 'app/src/main/java/com/example/FccApplication.kt',
                 'app/src/main/java/com/example/cloud', 'fcc-integrity/src/main', 'fcc-updater/src/main'):
        p = Path(path)
        for f in sorted(p.rglob('*')) if p.is_dir() else [p]:
            if f.is_file():
                add(str(f), f.read_bytes())
    for k in ('FCC_UPDATE_BASE_URL','FCC_UPDATE_PUBLIC_KEY'):
        add(k, os.environ[k].encode())
    return digest.hexdigest()


def pack(apk, out):
    groups = {'code': [], 'assets': [], **{abi: [] for abi in ABIS}}
    for name in sorted(apk.namelist()):
        if re.fullmatch(r'classes(?:[0-9]+)?\.dex', name):
            groups['code'].append(name)
        elif name.startswith(('assets/fcc/', 'assets/git-runtime/')) and not name.endswith('/'):
            groups['assets'].append(name)
        elif name.startswith('lib/') and name.split('/')[1] in ABIS and name.endswith('.so'):
            groups[name.split('/')[1]].append(name)
    files = {}
    for module, names in groups.items():
        if not names:
            raise ValueError('Empty cloud module: ' + module)
        target = out / module
        with zipfile.ZipFile(target, 'w') as archive:
            checksums = {}
            for name in names:
                content = apk.read(name)
                archive.writestr(zipfile.ZipInfo(name), content, zipfile.ZIP_DEFLATED)
                if module in ABIS:
                    checksums[name] = hashlib.sha256(content).hexdigest()
            if checksums:
                archive.writestr(zipfile.ZipInfo('checksums.json'), json.dumps(checksums))
        size = target.stat().st_size
        if size > 95000000:
            raise ValueError('Module exceeds upload limit')
        files[module] = [hashlib.sha256(target.read_bytes()).hexdigest(), size]
    return files


if __name__ == '__main__':
    env = os.environ
    out = Path(env['RUNNER_TEMP']) / 'fcc-release-upload'
    with zipfile.ZipFile(out / 'free-claude-code.apk') as apk:
        expected = contract(apk)
        if not env.get('CLOUD_REVISION'):
            (out / 'contract').write_text(expected)
        else:
            if expected != env['CLOUD_CONTRACT']:
                raise ValueError('Contrato incompatível. Gere uma nova OB.')
            data = dict(kind='fcc-cloud-v1', rev=int(env['CLOUD_REVISION']),
                        code=int(env['FCC_RELEASE_VERSION_CODE']), hash=env['CLOUD_HASH'],
                        contract=expected, commit=env['GITHUB_SHA'], files=pack(apk, out))
            (out / 'cloud.json').write_text(json.dumps(data, separators=(',', ':')))
            subprocess.run(['java','tools/SignReleaseBuild.java',env['KEYSTORE_PATH'],
                            out / 'cloud.json',out / 'cloud-proof.json'],check=True)
