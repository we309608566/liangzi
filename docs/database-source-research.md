# Mir2 DB source research

Repository reference: https://github.com/we309608566/mir2-heroes (master)

## Verified findings

1. `MirServer/Mud2/DB/readme.txt` explicitly says this directory is not currently used and points to `MirServer/Mir200/Envir/Database.mdb`.
2. The active database connection is declared in `M2Engine/M2Share.pas` as Microsoft Jet OLE DB 4.0 with data source `.\Envir\Database.mdb`.
3. `M2Engine/LocalDB.pas` loads the `Magic` table with `select * from Magic`. Fields read by the server include:
   - `MagId`, `MagName`, `EffectType`, `Effect`
   - `Spell`, `Power`, `MaxPower`, `Job`
   - `NeedL1`, `NeedL2`, `NeedL3`, `L1Train`, `L2Train`, `L3Train`
   - `Delay`, `DefSpell`, `DefPower`, `DefMaxPower`, `Descr`
4. `M2Engine/LocalDB.pas` loads the `Monster` table with `select * from Monster`. Display identity fields include `NAME` and `Appr`; other fields include `Race`, `RaceImg`, `Lvl`, `Undead`, combat stats and movement timings.
5. `MirClient/magiceff.pas` contains client-side hardcoded `EffectBase[0..199]` and `HitEffectBase[0..23]` tables, plus the `TUseMagicInfo` structure. This is a useful client-rendering reference, but its exact indexing and compatibility with the 10th-anniversary client must be verified before generating production mappings.

## Consequences for ybmir2-preview

- Do not implement the active database reader as a generic dBase/DBF reader based only on the `Mud2/DB/*.DB` files. The repository's own readme marks that directory unused; the active source is an Access MDB.
- The DB identity layer should expose Magic `MagName + MagId + EffectType + Effect` and Monster `NAME + Appr`. Keep database IDs separate from protocol message IDs.
- The local simulated packet should carry a typed semantic command (magic-effect or monster-appearance) and the DB row identifier/value required by the client-side dispatch. It is not evidence of a real network opcode or wire layout.
- Keep the renderer mapping independent: Magic `Effect` and Monster `Appr` are resolved through a versioned local mapping table to WIL/WIX frame groups.
- Missing MDB support must be reported clearly. Do not silently substitute example CSV values or assume that `Magic.DB` / `Monster.DB` in the unused directory match the active MDB tables.

## Source files

- [Unused DB directory note](https://github.com/we309608566/mir2-heroes/blob/master/MirServer/Mud2/DB/readme.txt)
- [Database connection string](https://github.com/we309608566/mir2-heroes/blob/master/M2Engine/M2Share.pas)
- [Magic and Monster table loading](https://github.com/we309608566/mir2-heroes/blob/master/M2Engine/LocalDB.pas)
- [Client effect base tables](https://github.com/we309608566/mir2-heroes/blob/master/MirClient/magiceff.pas)

This research describes the linked mir2-heroes source tree, not proof that the 10th-anniversary client uses identical database schemas, mappings, or protocol values.


## Binary verification of the repository MDB

The actual `MirServer/Mir200/Envir/Database.mdb` binary was retrieved from the linked repository through the GitHub contents API and inspected as a Jet database binary.

- File size: 2,277,376 bytes
- Git blob SHA: `4bdc2f110097182518eea9351463e6a331751123`
- Jet signature begins with `Standard Jet DB`
- UTF-16LE catalog strings include table names `Magic` and `Monster`.
- Magic table catalog strings include `MagID`, `EffectType`, `Effect`, `Spell`, `Power`, `Job`, `Delay`, and `MagName`.
- Monster table catalog strings include `Name`, `Race`, `RaceImg`, and `Appr`.

This verifies the linked MDB file contains the expected table/field names at the binary catalog-string level. It does **not** yet verify row values, record counts, column types, or the actual skill/monster name-to-ID rows. A Jet/ACE-compatible record reader is still required for that.

The earlier experimental native DBF reader was removed from the branch because it cannot read this Access MDB and must not be mistaken for a working database implementation.


## Record-level verification through MDBTools

A dedicated GitHub Actions workflow now checks out the linked reference repository, installs MDBTools, and exports **only** the `Magic` and `Monster` tables from the active `Database.mdb`. It completed successfully on 2026-12-30.

- Exported `Magic`: 92 data rows. The CSV header confirms columns including `MagID`, `EffectType`, `Effect`, `Delay`, `Descr`, and `MagName`.
- Exported `Monster`: 323 data rows. The CSV header confirms `Name`, `Race`, `RaceImg`, `Appr`, level/combat attributes, and movement timings.
- The export artifact contained only `Magic.csv` and `Monster.csv`; it did not export the rest of the database.
- Values are not one-to-one: multiple Magic rows can share an `Effect`, and multiple Monster rows can share an `Appr`. The UI must preserve each database row as a list entry while resolving animation configuration by the shared Effect/Appr key.

This is now record-level verification for the linked reference database, beyond the previous catalog-string inspection. It is **not** proof that the target 10th-anniversary phone database is byte-identical, nor does it implement an MDB reader in the Android app. The next runtime step is to integrate a Jet MDB reader or a verified local export format; do not call the application-side DB module complete yet.
