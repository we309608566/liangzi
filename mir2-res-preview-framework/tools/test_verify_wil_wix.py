import base64
import sys
import tempfile
import zlib
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
from verify_wil_wix import inspect, resolve_row_stride


class WilWixValidatorTest(unittest.TestCase):
    def test_selects_packed_and_dword_aligned_rows_from_record_boundary(self):
        self.assertEqual((3, "packed"), resolve_row_stride(3, 2, 1, 6))
        self.assertEqual((4, "aligned"), resolve_row_stride(3, 2, 1, 8))
        self.assertEqual((8, "aligned"), resolve_row_stride(3, 2, 2, 16))
        self.assertEqual((6, "packed"), resolve_row_stride(3, 2, 2, 12))
        self.assertEqual((3, "packed"), resolve_row_stride(3, 2, 1, 7))
        with self.assertRaises(ValueError):
            resolve_row_stride(3, 2, 1, 5)


    def test_rejects_unknown_wil_signature(self):
        wil_bytes = bytearray(1089)
        wil_bytes[:5] = b"NO-WL"
        import struct
        struct.pack_into("<IIII", wil_bytes, 40, 1, 1, 256, 1024)
        wil_bytes[1080:1088] = struct.pack("<hhhh", 1, 1, 0, 0)
        wil_bytes[1088] = 0
        wix_bytes = bytearray(52)
        wix_bytes[:5] = b"#INDX"
        struct.pack_into("<II", wix_bytes, 44, 1, 1080)
        with tempfile.TemporaryDirectory() as directory:
            wil = Path(directory) / "unknown.wil"
            wix = Path(directory) / "unknown.wix"
            wil.write_bytes(wil_bytes)
            wix.write_bytes(wix_bytes)
            with self.assertRaisesRegex(ValueError, "unsupported WIL signature"):
                inspect(wil, wix)

    def test_rejects_unknown_wix_signature(self):
        wil_bytes = bytearray(1089)
        wil_bytes[:5] = b"#ILIB"
        import struct
        struct.pack_into("<IIII", wil_bytes, 40, 1, 1, 256, 1024)
        wil_bytes[1080:1088] = struct.pack("<hhhh", 1, 1, 0, 0)
        wil_bytes[1088] = 0
        wix_bytes = bytearray(52)
        wix_bytes[:5] = b"NO-WX"
        struct.pack_into("<II", wix_bytes, 44, 1, 1080)
        with tempfile.TemporaryDirectory() as directory:
            wil = Path(directory) / "known.wil"
            wix = Path(directory) / "unknown.wix"
            wil.write_bytes(wil_bytes)
            wix.write_bytes(wix_bytes)
            with self.assertRaisesRegex(ValueError, "unsupported WIX signature"):
                inspect(wil, wix)

    def test_validates_exact_real_anniversary_hum_frame_fixture(self):
        resources = Path(__file__).parent.parent / "app" / "src" / "test" / "resources"
        wil_bytes = zlib.decompress(base64.b64decode(
            (resources / "hum-anniversary-real-frame.wil.zlib.b64").read_text().strip()
        ))
        wix_bytes = base64.b64decode(
            (resources / "hum-anniversary-real-frame.wix.b64").read_text().strip()
        )
        with tempfile.TemporaryDirectory() as directory:
            wil = Path(directory) / "Hum.wil"
            wix = Path(directory) / "Hum.wix"
            wil.write_bytes(wil_bytes)
            wix.write_bytes(wix_bytes)
            result = inspect(wil, wix)
        self.assertEqual("#ILIB", result["signature"])
        self.assertEqual("#INDX", result["wix_signature"])
        self.assertEqual(4209961, result["version_flag"])
        self.assertEqual(1, result["bt_version"])
        self.assertEqual(8, result["record_header_bytes"])
        self.assertEqual(1, result["frames"])
        self.assertEqual(256, result["colors"])
        self.assertEqual(60, result["max_width"])
        self.assertEqual(71, result["max_height"])
        self.assertEqual(1, result["packed_row_frames"])
        self.assertEqual(0, result["dword_aligned_row_frames"])

    def test_validates_real_hum_one_by_one_packed_record(self):
        resources = Path(__file__).parent.parent / "app" / "src" / "test" / "resources"
        wil_bytes = zlib.decompress(base64.b64decode(
            (resources / "hum-anniversary-real-1x1.wil.zlib.b64").read_text().strip()
        ))
        wix_bytes = base64.b64decode(
            (resources / "hum-anniversary-real-frame.wix.b64").read_text().strip()
        )
        with tempfile.TemporaryDirectory() as directory:
            wil = Path(directory) / "Hum.wil"
            wix = Path(directory) / "Hum.wix"
            wil.write_bytes(wil_bytes)
            wix.write_bytes(wix_bytes)
            result = inspect(wil, wix)
        self.assertEqual(1, result["frames"])
        self.assertEqual(1, result["max_width"])
        self.assertEqual(1, result["max_height"])
        self.assertEqual(1, result["packed_row_frames"])
        self.assertEqual(0, result["dword_aligned_row_frames"])

    def test_validates_real_anniversary_weapon3_rgb565_pair(self):
        resources = Path(__file__).parent.parent / "app" / "src" / "test" / "resources"
        wil_bytes = base64.b64decode((resources / "weapon3-rgb565-sample.wil.b64").read_text().strip())
        wix_bytes = base64.b64decode((resources / "weapon3-rgb565-sample.wix.b64").read_text().strip())
        with tempfile.TemporaryDirectory() as directory:
            wil = Path(directory) / "Weapon3.wil"
            wix = Path(directory) / "Weapon3.wix"
            wil.write_bytes(wil_bytes)
            wix.write_bytes(wix_bytes)
            result = inspect(wil, wix)
        self.assertEqual(1, result["frames"])
        self.assertEqual(65536, result["colors"])
        self.assertEqual(17, result["max_width"])
        self.assertEqual(8, result["max_height"])
        self.assertEqual(1, result["dword_aligned_row_frames"])


if __name__ == "__main__":
    unittest.main()
