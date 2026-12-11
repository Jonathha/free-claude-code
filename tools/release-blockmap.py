#!/usr/bin/env python3
"""Write an optional content-defined block map for an already signed APK."""
import hashlib
import pathlib
import sys

MIN = 128 * 1024
MAX = 1024 * 1024
MASK = (1 << 19) - 1
GEAR = [int.from_bytes(hashlib.sha256(bytes([i])).digest()[:8], "big") for i in range(256)]


def block_map(source):
    whole = hashlib.sha256()
    block = hashlib.sha256()
    lines = []
    size = rolling = 0
    with source.open("rb") as stream:
        while data := stream.read(64 * 1024):
            whole.update(data)
            start = 0
            for i, value in enumerate(data):
                rolling = ((rolling << 1) + GEAR[value]) & ((1 << 64) - 1)
                size += 1
                if size >= MIN and ((rolling & MASK) == 0 or size == MAX):
                    block.update(data[start:i + 1])
                    lines.append(f"{size} {block.hexdigest()}")
                    block = hashlib.sha256()
                    size = rolling = 0
                    start = i + 1
            block.update(data[start:])
    if size:
        lines.append(f"{size} {block.hexdigest()}")
    if not lines or source.stat().st_size > 250_000_000:
        raise ValueError("APK size outside release limits")
    result = ("FCCDELTA1\n" + whole.hexdigest() + "\n" + "\n".join(lines) + "\n").encode("ascii")
    if len(result) > 256 * 1024:
        raise ValueError("Block map exceeds client limit")
    return result


if __name__ == "__main__":
    apk = pathlib.Path(sys.argv[1])
    pathlib.Path(str(apk) + ".blocks").write_bytes(block_map(apk))
