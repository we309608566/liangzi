# Verified action lookup import

Place `action_lookup.json` beside the selected client `Data` directory, for example:

`/storage/emulated/0/mir2/Data/action_lookup.json`

The app imports this file when it scans the selected data directory. The importer accepts schema version 1 only and rejects unknown fields, duplicate lookup keys, unsafe WIL paths, malformed evidence metadata, invalid frame numbers, and out-of-range integer values.

Each row is one exact key: `appr + actionType + direction`. Its `frameIndices` array is the playback order. The importer and player do not infer contiguous ranges, direction strides, or direction ordering.

## Evidence requirements

- `sourcePath`: path of the original configuration/source used to establish this row.
- `sha256`: SHA-256 of that source file.
- `locator`: exact section/key/record locator in that source.
- `verified`: explicit verification state. Rows with `false` are imported for inspection but are blocked by `MirActionResolver`.

The app validates the SHA-256 string shape and preserves the evidence reference. It does **not** independently hash an arbitrary external source file or certify that the row matches original-client behavior. Set `verified: true` only after the referenced source and mapping have been checked externally.

No official client action configuration format has yet been confirmed in the current repository. This JSON is an explicit interchange format, not a claim that an original INI/DB exporter exists. The empty template deliberately contains no guessed action definitions.
