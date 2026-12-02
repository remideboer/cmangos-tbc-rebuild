# What to reuse

A rebuild should **not** recreate these.

## Reuse as-is

| Asset | Location | Why |
|-------|----------|-----|
| World content SQL | `tbc-db/` via `InstallFullDB.sh` | Years of spawn/quest/loot work |
| Schema + migrations | `mangos-tbc/sql/` | Client and scripts expect these columns |
| Sample accounts | `sql/base/realmd.sql` | Lab logins |
| Extracted `dbc/` `maps/` `vmaps/` `mmaps/` | produced from 2.4.3 client | Required at runtime; not in git. Slice-4 file list: [dbc-files.md](../03-protocol/dbc-files.md) |
| EventAI + dbscripts **data** | tbc-db ACID + content | Interpreter is new; rows stay |
| ScriptName **bindings** | `sql/scriptdev2/` | Registry keys; implementations optional |
| Extractor binaries | CMaNGOS `contrib/` | No need to reimplement MPQ tools in Java |
| This spec | `spec/` | Rebuild **gate** (slices, opcodes, 8606). Control flow: CMaNGOS — [rebuild-method.md](rebuild-method.md) |

## Reimplement

| Piece | Why |
|-------|-----|
| Auth + world processes | Goal of the rebuild |
| Opcode codecs | Language change |
| Tick, maps, entities, spells | Domain |
| EventAI / dbscripts **engines** | C++ → Java (same data) |
| Boss ScriptName classes | Later, one by one |

## Do not reuse (v1)

- Playerbots repo
- Warden scans
- SOAP/RA
- In-tree `PlayerBot/`
- Other client builds’ realmlist keys

## Legal 2.4.3 client

Operators must provide their own client to extract DataDir and to test. Do not commit MPQ, DBC binaries, or `maps/` into the spec or rebuild repo.

## Suggested lab

1. Install MySQL; run tbc-db installer with `CORE_PATH` = mangos-tbc.
2. Extract DataDir once using CMaNGOS extractors.
3. Run **CMaNGOS** once to confirm the lab works (optional but recommended).
4. Point the Java auth/world at the **same** databases and DataDir.
5. Stop CMaNGOS world/auth before starting the rebuild (same ports).

## C++ as oracle

When the spec says `spec_status: catalog`, open the handler in mangos-tbc. Slices 1–4 login/move/chat are `deep` — implement from [packets/](../03-protocol/packets/). When a 8606 client disagrees with a rebuild, capture packets from CMaNGOS vs rebuild and diff.
