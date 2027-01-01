#!/usr/bin/env python3
"""Read-only WIL/WIX structural validator for the 10th-anniversary format."""
import argparse
import bisect
import struct
from pathlib import Path


def u32(data: bytes, offset: int) -> int:
    return struct.unpack_from('<I', data, offset)[0]


def resolve_row_stride(width: int, height: int, bpp: int, available: int) -> tuple[int, str]:
    """Match the Android reader's physical-record-bounded row-layout decision."""
    if width <= 0 or height <= 0 or bpp not in (1, 2) or available < 0:
        raise ValueError('invalid dimensions, pixel size or record payload length')
    packed_stride = width * bpp
    aligned_stride = ((packed_stride + 3) // 4) * 4
    packed_size = packed_stride * height
    aligned_size = aligned_stride * height
    if available == packed_size:
        return packed_stride, 'packed'
    if available == aligned_size:
        return aligned_stride, 'aligned'
    if available < packed_size:
        raise ValueError(f'pixel payload too small: available={available} packed={packed_size}')
    if available < aligned_size:
        return packed_stride, 'packed'
    return aligned_stride, 'aligned'


def inspect(wil_path: Path, wix_path: Path) -> dict:
    wil = wil_path.read_bytes()
    wix = wix_path.read_bytes()
    if len(wil) < 1080 or len(wix) < 48:
        raise ValueError('WIL/WIX file too small')
    signature = wil[:5]
    if signature.startswith(b'WILI'):
        raise ValueError('WILI signature is not supported')
    if signature not in (b'#ILIB', b'WEMA1'):
        raise ValueError(f'unsupported WIL signature: {signature!r}')

    if signature == b'#ILIB':
        version_flag, count, colors, palette_bytes = struct.unpack_from('<IIII', wil, 40)
        palette_offset = 56
        bt_version = 0 if version_flag == 0 else 1
        record_header = 12 if bt_version == 0 else 8
    else:
        count, colors, palette_bytes, version_flag = struct.unpack_from('<IIII', wil, 41)
        bt_version = 1 if version_flag == 0 else 0
        record_header = 12 if bt_version == 0 else 8
        palette_offset = 53 if bt_version == 1 else 57

    if count <= 0 or count > 100000:
        raise ValueError(f'unsupported WIL frame count: {count}')
    if colors not in (256, 65536):
        raise ValueError(f'unsupported color count: {colors}')
    if palette_offset + 1024 > len(wil):
        raise ValueError('truncated embedded palette')

    wix_signature = wix[:5]
    if wix_signature.startswith(b'WIXI'):
        raise ValueError('WIXI signature is not supported')
    if wix_signature not in (b'#INDX', b'WEMA1'):
        raise ValueError(f'unsupported WIX signature: {wix_signature!r}')
    if wix_signature == b'#INDX':
        wix_count = u32(wix, 44)
        offset_table = 48
    else:
        wix_count = u32(wix, 41)
        wix_version_flag = u32(wix, 45)
        wix_bt_version = 1 if wix_version_flag == 0 else 0
        offset_table = 45 if wix_bt_version == 1 else 49
    if wix_count != count:
        raise ValueError(f'WIX/WIL count mismatch: {wix_count} != {count}')
    if offset_table + count * 4 > len(wix):
        raise ValueError('truncated WIX offset table')
    offsets = struct.unpack_from('<' + 'I' * count, wix, offset_table)
    data_start = max(1080, palette_offset + max(palette_bytes, 1024))
    valid_offsets = sorted(set(offset for offset in offsets if offset >= data_start))
    if any(offset > len(wil) for offset in valid_offsets):
        raise ValueError('WIX offset points beyond end of WIL')

    bpp = 2 if colors > 256 else 1
    max_w = max_h = 0
    packed_frames = 0
    aligned_frames = 0
    empty_slots = 0
    for i, offset in enumerate(offsets):
        if offset < data_start:
            empty_slots += 1
            continue
        next_position = bisect.bisect_right(valid_offsets, offset)
        end = valid_offsets[next_position] if next_position < len(valid_offsets) else len(wil)
        if offset + record_header > end:
            raise ValueError(f'bad record header boundary at frame {i}')
        width, height, _hot_x, _hot_y = struct.unpack_from('<hhhh', wil, offset)
        if not (1 <= width <= 4096 and 1 <= height <= 4096):
            raise ValueError(f'bad dimensions at frame {i}: {width}x{height}')
        max_w, max_h = max(max_w, width), max(max_h, height)
        available = end - (offset + record_header)
        row_stride, layout = resolve_row_stride(width, height, bpp, available)
        payload_end = offset + record_header + row_stride * height
        if payload_end > end:
            raise ValueError(f'pixel payload crosses next physical WIX offset at frame {i}')
        if layout == 'packed':
            packed_frames += 1
        else:
            aligned_frames += 1

    return {
        'signature': signature.decode('ascii', errors='replace'),
        'wix_signature': wix_signature.decode('ascii', errors='replace'),
        'version_flag': version_flag,
        'bt_version': bt_version,
        'wix_version_flag': wix_version_flag if wix_signature != b'#INDX' else None,
        'wix_bt_version': wix_bt_version if wix_signature != b'#INDX' else None,
        'record_header_bytes': record_header,
        'frames': count,
        'empty_slots': empty_slots,
        'colors': colors,
        'palette_bytes': palette_bytes,
        'bytes_per_pixel': bpp,
        'max_width': max_w,
        'max_height': max_h,
        'packed_row_frames': packed_frames,
        'dword_aligned_row_frames': aligned_frames,
    }


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument('wil', type=Path)
    parser.add_argument('wix', type=Path)
    args = parser.parse_args()
    for key, value in inspect(args.wil, args.wix).items():
        print(f'{key}={value}')


if __name__ == '__main__':
    main()
