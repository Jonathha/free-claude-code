"""Read-only comparison. Run from FCC with python3 opencode/verify_import.py PATH_TO_SOURCE."""
from pathlib import Path
import re
import json
import hashlib
import subprocess as sp
import sys
import xml.etree.ElementTree as ET

SOURCE = "5b3fd1743dac63ec0aabeee1e91d3ee03946cd9c"
CHECKPOINT = "0ae988ce57bbde74837893a75ac75367f7c2d0e8"
base = Path(__file__).resolve().parents[1]
native = base / "opencode/native"
origin = Path(sys.argv[1]).resolve()

def tree(path, ref, prefix=""):
    raw = sp.check_output(["git", "-C", path, "ls-tree", "-rz", ref, "--", prefix or "."])
    result = {}
    for line in raw.decode().split("\0"):
        if line:
            attrs, name = line.split("\t", 1)
            result[name.removeprefix(prefix)] = attrs
    return result

original = tree(origin, SOURCE)
imported = tree(base, CHECKPOINT, "opencode/")
current = tree(base, "HEAD", "opencode/")
assert all(original.get(path) == attrs for path, attrs in imported.items())
assert not imported.keys() - current.keys()
for path in original:
    if re.match(r"native/(core|feature|engine|protocol|ui|android|third_party|build-logic)/|native/androidApp/src/main/|engine/phone/", path):
        assert path in imported, path
changed = sorted(path for path in imported if current[path] != imported[path])
print("Original files:", len(imported), "unchanged:", len(imported)-len(changed))
print("Adapted:", *changed, sep="\n")
modules = {}
for layer in ("core", "ui", "android", "engine", "protocol", "feature", "tools", "third_party"):
    for script in sorted((native / layer).glob("*/build.gradle.kts")):
        modules[f":{layer}:{script.parent.name}"] = script
modules[":androidApp"] = native / "androidApp/build.gradle.kts"
for name, script in modules.items():
    for target in re.findall(r'project\(\s*"(:[\w:-]+)"', script.read_text()):
        assert target in modules, (name, target)
targets = set(re.findall(r'"(:[\w:-]+)"', modules[":androidApp"].read_text()))
assert not targets - modules.keys(), targets - modules.keys()
print("Gradle modules:", len(modules), "direct project references:", len(targets))
xml = [p for p in native.rglob("*.xml") if "/src/main/" in str(p) or "/src/commonMain/" in str(p)]
for p in xml + [base / "app/src/opencode/AndroidManifest.xml", base / "app/src/main/AndroidManifest.xml"]:
    ET.parse(p)
print("XML parsed:", len(xml)+2)
assert "android.intent.category.LAUNCHER" not in (native/"androidApp/src/main/AndroidManifest.xml").read_text()
jni = native / "android/linux/src/main/jniLibs"
pins = json.loads((jni.parent / "assets/aiteam-engine-manifest.json").read_text())["abis"]
for abi, machine in [("arm64-v8a",183),("x86_64",62)]:
    libs = list((jni / abi).glob("*.so"))
    assert len(libs) == 7
    for name, expected in pins[abi]["sha256"].items():
        assert hashlib.sha256((jni / abi / name).read_bytes()).hexdigest() == expected, name
    for lib in libs:
        data = lib.read_bytes()[:20]
        assert data[:6] == b"\x7fELF\x02\x01" and int.from_bytes(data[18:20],"little")==machine, lib
        entries = sp.check_output(["readelf","-d",lib],text=True)
        for dep in re.findall(r"NEEDED.*?\[(.+?)\]", entries):
            assert dep in {"libc.so","libdl.so","liblog.so","libm.so","libz.so"} or (lib.parent/dep).is_file(), dep
    print(abi, len(libs), "ELF64")
