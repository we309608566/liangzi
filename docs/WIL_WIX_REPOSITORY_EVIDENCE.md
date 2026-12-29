# WIL/WIX asset evidence (repository inspection)

Inspection source: `we309608566/mir2`, branch `main`, paths under `Data/`.
This note records bytes and metadata directly retrieved from that repository. It is not a complete WIL format specification.

## Verified sample pairs

| Pair | WIL object | WIL storage | WIX file size | WIX entry count | First raw entry | Last raw entry |
|---|---:|---|---:|---:|---:|---:|
| Hum | 52,464,856 bytes | Git LFS object; SHA-256 `d66f7b4cf1d69d713a8e12f66b5c90e7fa7634be0f6fedb1145a9deae3f24604` | 57,648 bytes | 14,400 | 1,080 | 52,464,844 |
| Mon1 | 3,819,772 bytes | Git LFS object; SHA-256 `a9195961fa489f5555b064e57d1887e74f1173da13476970fe0422871d7a9f8a` | 4,392 bytes | 1,086 | 1,080 | 3,819,763 |
| Magic | 34,117,268 bytes | Git LFS object; SHA-256 `be46a0258349b26db9ba7dba595abac1f0767d52fef11d9f508e704f2f6deaac` | 16,088 bytes | 4,010 | 1,080 | 34,103,164 |

All three WIX samples share the ASCII signature `#INDX v1.0-WEMADE Entertainment inc.`. The following byte-level observations were verified against the retrieved WIX binary payloads:

- The 32-bit little-endian value at byte offset 44 equals the entry count.
- The WIX length is exactly `48 + entryCount * 4` bytes in all three samples.
- A sequence of 32-bit little-endian values begins at byte offset 48.
- All entries in these three samples are strictly increasing and each value is less than the paired WIL byte length.
- The first entry is 1,080 in all three samples.

These are empirical properties of the three named samples. The values at offsets 36 and 40 differ between samples and are intentionally left uninterpreted. The entry values are called *raw offsets* in code; their full record semantics have not yet been proven by reading the corresponding WIL payload.

## Access limitation

The repository API returns the WIL files as Git LFS pointer documents rather than the 3.8–52.4 MB binary payloads. The WIX index files were retrievable as binary/base64 content and their lengths, signatures, entry counts, ordering, and bounds were checked. Therefore this evidence does not validate WIL frame records, palette encoding, hot points, pixel layout, compression, or decode semantics.

## Implementation boundary

- `ObservedWixIndexReader` validates only the empirically observed WIX envelope and raw offset table.
- It does not decode WIL data, infer the meaning of other header fields, or create animation/action groups.
- Keep the WIL parser and renderer explicitly stubbed until the actual WIL payload and record layout are independently verified.
- Do not infer frame-group/action mappings from global frame numbers.
- Do not treat this note as approval to enable WILI or a speculative parser.
