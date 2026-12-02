# Create-self update fields (level-1 starter)

How a new (or freshly loaded) player’s update-field array is filled so the 8606 client draws a body. Packet wrapper, movement flags, and bit mask: [update-object.md](update-object.md). Offsets: [update-fields.yaml](../update-fields.yaml). DBC columns: [dbc-files.md](../dbc-files.md).

Source: `Player::Create` (~769), `InitDisplayIds`, `InitStatsForLevel`, `ObjectMgr::LoadPlayerInfo`.

Slice 4: fill the fields below. Skip full combat-rating / crit / AP recalc (`UpdateAllStats`); zeros in those PRIVATE fields are fine for a standing starter.

## Two paths, same field map

| Path | Position / appearance / stats source |
|------|--------------------------------------|
| **Create** (`CMSG_CHAR_CREATE`) | SQL `playercreateinfo*` + DBC + `player_classlevelstats` / `player_levelstats` at level 1 |
| **Login** (`CMSG_PLAYER_LOGIN`) | `characters` row (and item/spell graphs). Same update-field **names**; do not re-run create recipes |

## Object identity

| Field | Value |
|-------|--------|
| `OBJECT_FIELD_GUID` | 2 slots. `HighGuid` player = `0`, entry = `0`, low = character guid |
| `OBJECT_FIELD_TYPE` | `TYPEMASK_OBJECT \| TYPEMASK_UNIT \| TYPEMASK_PLAYER` = `0x0001 \| 0x0008 \| 0x0010` = **`0x0019`** (`ObjectGuid.h`) |
| `OBJECT_FIELD_SCALE_X` | `1.0` (`DEFAULT_OBJECT_SCALE`) |

CMaNGOS sets type from the constructor chain (`Object` ORs `UNIT` then `PLAYER`) then writes `m_objectType` in `Object::_Create`.

## Position (create only)

SQL `playercreateinfo` (`race`, `class`, `map`, `zone`, `position_x/y/z`, `orientation`) → map id, bind/zone defaults, `Relocate`. Must be a non-instanceable continent (`Map.dbc` `map_type = MAP_COMMON`). Login uses `characters` position instead.

`ChrRaces.model_m` / `model_f` are copied onto `PlayerInfo` at load (`LoadPlayerInfo`); create does not read the DBC again for display ids.

## Bytes and appearance

`UNIT_FIELD_BYTES_0` (public):

| Byte | Offset name | Source |
|------|-------------|--------|
| 0 | race | create packet / `characters.race` |
| 1 | class | create packet / `characters.class` |
| 2 | gender | create packet / `characters.gender` (`0` male / `1` female only) |
| 3 | power type | `ChrClasses.powerType` |

`PLAYER_BYTES` (public):

| Byte | Source |
|------|--------|
| 0 | skin |
| 1 | face |
| 2 | hairStyle |
| 3 | hairColor |

`PLAYER_BYTES_2`: byte 0 = facial hair; byte 3 = `REST_STATE_NORMAL` (`0x02`).

`PLAYER_BYTES_3`: low 16 bits = gender (drunk bits 0); byte 3 = arena faction `0`.

`UNIT_FIELD_BYTES_2` byte 1 (`DEBUFF_LIMIT`) = `40` (`UNIT_BYTE2_PLAYER_CONTROLLED_DEBUFF_LIMIT`).

## Faction, flags, display

| Field | Source |
|-------|--------|
| `UNIT_FIELD_FACTIONTEMPLATE` | `ChrRaces.FactionID` (`Player::getFactionForRace`) |
| `UNIT_FIELD_DISPLAYID` / `UNIT_FIELD_NATIVEDISPLAYID` | `PlayerInfo.displayId_m` or `_f` from `ChrRaces.model_m` / `model_f` (`InitDisplayIds`) |
| `UNIT_FIELD_FLAGS` | `UNIT_FLAG_PLAYER_CONTROLLED` = `0x00000008` |
| `UNIT_MOD_CAST_SPEED` | `1.0` (float) |
| `PLAYER_FIELD_WATCHED_FACTION_INDEX` | `-1` |

Team for chat/PvP is **not** `ChrRaces.TeamID`. `TeamID` is language (`1` Horde / `7` Alliance); map it to team 67/469 in process memory only.

First-login cinematic uses `ChrRaces.CinematicSequence` (already in [login-burst.md](login-burst.md)); not an update field.

## Stats (level 1)

SQL `player_classlevelstats` (`class`, `level`, `basehp`, `basemana`):

- `UNIT_FIELD_BASE_HEALTH` ← `basehp`
- `UNIT_FIELD_BASE_MANA` ← `basemana`
- `UNIT_FIELD_MAXHEALTH` / `UNIT_FIELD_HEALTH` ← `basehp` (then optionally add stamina; slice 4 may leave both equal to `basehp`)
- If `powerType` is mana: `UNIT_FIELD_MAXPOWER1` / `UNIT_FIELD_POWER1` ← `basemana`

SQL `player_levelstats` (`race`, `class`, `level`, `str`, `agi`, `sta`, `inte`, `spi`):

| Column | Field |
|--------|--------|
| `str` | `UNIT_FIELD_STAT0` |
| `agi` | `UNIT_FIELD_STAT1` |
| `sta` | `UNIT_FIELD_STAT2` |
| `inte` | `UNIT_FIELD_STAT3` |
| `spi` | `UNIT_FIELD_STAT4` |

Armor: `UNIT_FIELD_RESISTANCES` (school 0) ≈ `agi * 2`. Other schools 0.

`UNIT_FIELD_LEVEL` = start level (config default **1**). `UNIT_FIELD_BASEATTACKTIME` and `+1` (offhand) = **2000** (float milliseconds). `UNIT_FIELD_RANGEDATTACKTIME` = 2000.

`PLAYER_FIELD_COINAGE` = start money (config, often 0). Honor/arena start values may be 0.

## Spells, actions, items

Not update fields (already packets in the login burst):

- `playercreateinfo_spell` → `SMSG_INITIAL_SPELLS`
- `playercreateinfo_action` → `SMSG_ACTION_BUTTONS`
- `playercreateinfo_item` plus `CharStartOutfit.dbc` when present → inventory; **visible-item** player fields only if the item is equipped

Slice 4 may skip outfit DBC and still enter the world (naked model from display ids).

## Minimum set the client needs to show a body

Non-zero (or explicitly `1.0` / type mask) at create-self:

- `OBJECT_FIELD_GUID`, `OBJECT_FIELD_TYPE` (`0x0019`), `OBJECT_FIELD_SCALE_X`
- `UNIT_FIELD_HEALTH` / `MAXHEALTH`, `UNIT_FIELD_LEVEL`
- `UNIT_FIELD_FACTIONTEMPLATE`, `UNIT_FIELD_BYTES_0`, `UNIT_FIELD_DISPLAYID` / `NATIVEDISPLAYID`
- `UNIT_FIELD_FLAGS` (`PLAYER_CONTROLLED`), `UNIT_MOD_CAST_SPEED`
- `PLAYER_BYTES`, `PLAYER_BYTES_2` (at least byte 0), `PLAYER_BYTES_3` gender
- Visible-item display fields only if wearing gear

Owner create also includes PRIVATE + OWNER_ONLY slots (stats, powers). Nearby observers omit those; they still need GUID, type, scale, bytes_0, display ids, faction, flags.

## Source

- `mangos-tbc/src/game/Entities/Player.cpp` (`Create`, `InitDisplayIds`, `InitStatsForLevel`)
- `mangos-tbc/src/game/Globals/ObjectMgr.cpp` (`LoadPlayerInfo`)
- `mangos-tbc/src/game/Entities/ObjectGuid.h` (`TYPEMASK_*`, `HIGHGUID_PLAYER`)
- `mangos-tbc/src/game/Entities/ObjectDefines.h` (`DEFAULT_OBJECT_SCALE`)
