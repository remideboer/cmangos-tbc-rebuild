# Who packets

`/who` list. **No GUIDs** on this path.

## `CMSG_WHO` (`0x062`)

`MiscHandler.cpp` `HandleWhoOpcode`.

| Field | Type |
|-------|------|
| levelMin | uint32 | |
| levelMax | uint32 | client often sends `100`; CMaNGOS raises that to `STRONG_MAX_LEVEL` so high-level GMs still match |
| name | string | substring, case-insensitive after lowercasing |
| guild | string | substring |
| raceMask | uint32 | bit `(1 << race)` |
| classMask | uint32 | bit `(1 << class)` |
| zoneCount | uint32 | **≤ 10**; more → ignore packet |
| zoneIds | uint32 × zoneCount | |
| strCount | uint32 | **≤ 4**; more → ignore packet |
| strings | string × strCount | match player name, guild name, or zone name |

## `SMSG_WHO` (`0x063`)

| Field | Type |
|-------|------|
| displayCount | uint32 | rows actually written (≤ 49) |
| matchCount | uint32 | matches found (may be > 49; CMaNGOS still caps displayed rows at 49, then may clamp matchCount by `MaxWhoListReturns`) |
| rows | displayCount × (see below) | |

Per row:

| Field | Type |
|-------|------|
| name | string | |
| guild | string | empty if none |
| level | uint32 | |
| classId | uint32 | not `class` |
| race | uint32 | |
| gender | uint8 | |
| zone | uint32 | area id |

Same-faction only unless `AllowTwoSide.WhoList`. GMs above `GM.InWhoList` are hidden from players. Target must be in-world and globally visible.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp` (`HandleWhoOpcode`)
