# Read-only DBF/DBT integration

## Source and license

The native DBF reader is vendored from [vrstks/dbase](https://github.com/vrstks/dbase), including its wxWindows Library Licence and LGPL exception texts in this directory. The Android port compiles the C reader and its bundled file-I/O adapter as a static target.

## Read-only contract

- Open `.DB`/`.DBF` with `dbf_editmode_readonly`; the bundled I/O adapter maps this mode to `fopen(..., "rb")`.
- Open the matching memo sidecar in the same read-only mode. Mir2 `.DB` files use the matching `.DBT` name; the upstream filename helper was extended to support this suffix as well as standard `.DBF -> .DBT`.
- Never call the library's write APIs. The close path writes a DBF header only when the library's modified flag is set; this loader only calls record positioning, deleted-record checks, field reads, and close.
- Deleted records are skipped. Field descriptors are enumerated from each file header, not from fixed column positions.
- Field aliases: Monster key `Appr/Appearance`, Monster name `MonName/Name`; Magic key `Effect/EffectId/MagicID`, Magic name `MagName/Name`.
- Raw field values are returned with each row for future server-side logic. Text is decoded as GBK to UTF-8 when conversion succeeds.

## Version and asset selection

Version folders are scanned under `/storage/emulated/0/mir2/server`. A folder is listed only when it contains a readable `DBC/Monster.DB`; `DBC/Magic.DB` is optional. The version's `client` directory wins over the public `/storage/emulated/0/mir2/client` directory. A nested `Data` directory is preferred when present.

DBC identifiers remain gameplay identifiers only. They are passed to the separate appearance mapping layer. The bundled `mon_appr_map.json` and `magic_effect_map.json` intentionally contain no guessed mappings. A readable version-local `override_appearance.json` takes precedence; malformed overrides fall back to the empty baseline and therefore show “缺少外观映射”.

## Verification boundary

The reference repository `we309608566/mir2` contains real binary fixtures at `mirserver/Mud2/DB/Monster.DB` (75,776 bytes, Git blob `a38b6c8b78b5093efe86781f1bde252b5af03522`) and `Magic.DB` (18,432 bytes, Git blob `fa8effc231bb77dee26a345e8c3a8df35e555155`). A separate host-side CI workflow now compiles the same native loader against those files, checks that both tables yield records, and compares SHA-256 hashes before/after to prove the source files remain unchanged. This validates those repository fixtures; it does not yet prove every third-party 1.76/1.80 variant or every DBT memo encoding. The fixture tree currently has no matching `.DBT` sidecar, so memo-field decoding still needs a real DBT sample. If a file named `.DB` is Paradox/another database format rather than dBase DBF, the loader must reject it; it must not attempt conversion or repair. The existing `Data/Database.mdb` Access reader remains a separate code path.

This integration does not complete WIL/WIX decoding or actual frame playback. The current preview canvas still reports that real WIL/WIX decoding is not connected. Do not interpret a successful DBC load as a successful animation render.
