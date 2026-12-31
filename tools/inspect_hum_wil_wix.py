#!/usr/bin/env python3
"""Print forensic facts from the repository's real WEMADE Hum WIL/WIX sample.

This probe intentionally does not infer unknown record layouts. It verifies the
WIX index and emits WIL header/frame bytes so the decoder can be aligned to the
actual LFS object instead of a synthetic fixture.
"""
from pathlib import Path
import struct
import sys

wil_path, wix_path = map(Path, sys.argv[1:3])
wil = wil_path.read_bytes()
wix = wix_path.read_bytes()

def u32(data: bytes, offset: int) -> int:
    return struct.unpack_from("<I", data, offset)[0]

def signature(data: bytes) -> str:
    return data[:40].split(b"\0", 1)[0].decode("ascii", "replace")

assert len(wil) > 1080, f"WIL unexpectedly short: {len(wil)}"
assert len(wix) >= 48, f"WIX header truncated: {len(wix)}"
assert signature(wix).startswith("#INDX v1.0-WEMADE"), signature(wix)

count = u32(wix, 44)
assert count == 14400, f"Expected Hum sample count 14400, got {count}"
assert len(wix) >= 48 + count * 4, "WIX offset table truncated"
offsets = [u32(wix, 48 + i * 4) for i in range(count)]
assert offsets[0] == 1080, f"Unexpected first frame offset: {offsets[0]}"
assert all(a < b for a, b in zip(offsets, offsets[1:])), "WIX offsets are not strictly increasing"
assert offsets[-1] < len(wil), "Last WIX offset lies outside WIL"

print(f"WIL bytes={len(wil)} signature={signature(wil)!r}")
print("WIL first 64 bytes:", wil[:64].hex(" "))
print("WIL u32 fields @40/@44/@48/@52:", [u32(wil, p) for p in (40, 44, 48, 52)])
print(f"WIL first frame bytes @ {offsets[0]}:", wil[offsets[0]:offsets[0] + 32].hex(" "))
print(f"WIX bytes={len(wix)} signature={signature(wix)!r} frame_count={count}")
print("WIX first offsets:", offsets[:5])
print("WIX last offset:", offsets[-1])
print("WIL/WIX sample index probe: PASS (WIX table and file boundaries only)")
