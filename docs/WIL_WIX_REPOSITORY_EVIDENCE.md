# WIL/WIX asset evidence (repository inspection)

Inspection source: `we309608566/mir2`, branch `main`, paths under `Data/`.
This note records only bytes and metadata directly retrieved from that repository. It is not a format specification.

## Verified sample pairs

| Pair | WIL object | WIL storage | WIX file size | WIX leading signature |
|---|---:|---|---:|---|
| Hum | 52,464,856 bytes | Git LFS object; SHA-256 `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604` | 57,648 bytes | `#INDX v1.0-WEMADE Entertainment inc.` |
| Mon1 | 3,819,772 bytes | Git LFS object; SHA-256 `a9195961fa489f5555b064e57d1887e74f1173da13476970fe0422871d7a9f8a` | 4,392 bytes | `#INDX v1.0-WEMADE Entertainment inc.` |
| Magic | 34,117,268 bytes | Git LFS object; SHA-256 `be46a0258349b26db9ba7dba595abac1f0767d52fef11d9f508e704f2f6deaac` | 16,088 bytes | `#INDX v1.0-WEMADE Entertainment inc.` |

The WIX byte prefix is not a generic text file header followed by an established structure: after the ASCII signature, the sample bytes diverge immediately. For example, the four bytes at offset 0x24 are `07 00 00 00` for Hum.WIX, `b0 0a db 00` for Mon1.WIX, and `0f 00 00 00` for Magic.WIX. These values are recorded as raw evidence only; no field meaning is assigned.

## Access limitation

The repository API returns the WIL files as Git LFS pointer documents rather than the 3.8–52.4 MB binary payloads. The WIX index files were retrievable as binary/base64 content and their sizes and prefixes were checked. Therefore this inspection is enough to confirm the sample pairing and WIX signature, but not enough to validate WIL frame records, WIX entry layout, palette encoding, hot points, or decode semantics.

## Implementation decision

- Keep the WIL parser and renderer explicitly stubbed until the actual WIL payload and independently verified index layout are available.
- Do not infer frame-group/action mappings from WIX offsets or global frame numbers.
- Keep the app's WIL/WIX pairing check case-insensitive.
- Do not treat this note as approval to enable WILI or a speculative parser.
