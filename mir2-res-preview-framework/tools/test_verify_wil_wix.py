import base64
import sys
import tempfile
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
