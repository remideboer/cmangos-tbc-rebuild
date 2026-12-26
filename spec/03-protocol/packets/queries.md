# Queries and time sync

The 2.4.3 client fires name/creature/GO/item queries and time packets as soon as objects appear. Missing replies leave nameless units or a stuck clock.

Strings are UTF-8 null-terminated. Fail responses set the high bit of the entry id: `entry | 0x80000000` and send **only that uint32**.

## Name query

### `CMSG_NAME_QUERY` (`0x050`)

| Field | Type |
|-------|------|
| guid | uint64 | player |

### `SMSG_NAME_QUERY_RESPONSE` (`0x051`)

| Field | Type |
|-------|------|
| guid | uint64 |
| name | string | nobody has this GUID → no packet at all. Never send race 0: client 8606 crashes on that portrait ([pet.md](pet.md)) |
| realm | string | empty → single `uint8(0)` |
| race | uint32 |
| gender | uint32 |
| class | uint32 |
| declinedFlag | uint8 | `0` or `1` |
| declined | 5 strings | only if flag `1` (`MAX_DECLINED_NAME_CASES`) |

Online: fill from the `Player` object. Offline: `characters` row (and `character_declinedname` if enabled). Session not yet `READY`: queue until login burst step 7.

Allowed shortly after logout (`STATUS_LOGGEDIN_OR_RECENTLY_LOGGEDOUT`).

## Creature query

### `CMSG_CREATURE_QUERY` (`0x060`)

| Field | Type |
|-------|------|
| entry | uint32 |
| guid | uint64 | may be 0 |

### `SMSG_CREATURE_QUERY_RESPONSE` (`0x061`)

Success (`creature_template` / locale):

| Field | Type |
|-------|------|
| entry | uint32 | **not** high-bitted |
| name | string | localized |
| name2, name3, name4 | uint8 `0` × 3 | empty names |
| subName | string | |
| iconName | string | |
| typeFlags | uint32 | |
| type | uint32 | `CreatureType.dbc` |
| family | uint32 | `CreatureFamily.dbc` |
| rank | uint32 | elite/boss |
| unk | uint32 | `0` |
| petSpellDataId | uint32 | `CreatureSpellData.dbc` |
| displayId0–3 | uint32 × 4 | `MAX_CREATURE_MODEL` |
| healthMultiplier | float | |
| powerMultiplier | float | |
| racialLeader | uint8 | |

Missing template: `uint32(entry | 0x80000000)` only.

## GameObject query

### `CMSG_GAMEOBJECT_QUERY` (`0x05E`)

| Field | Type |
|-------|------|
| entry | uint32 |
| guid | uint64 |

### `SMSG_GAMEOBJECT_QUERY_RESPONSE` (`0x05F`)

Success (`gameobject_template` / locale):

| Field | Type |
|-------|------|
| entry | uint32 |
| type | uint32 |
| displayId | uint32 |
| name | string | |
| name2–4 | uint8 `0` × 3 | |
| iconName | string | |
| openingText | string | lock action 0/1 |
| closingText | string | lock action 2 |
| data0–23 | uint32 × 24 | `raw.data` |
| size | float | |

Fail: `uint32(entry | 0x80000000)`.

## Item query

### `CMSG_ITEM_QUERY_SINGLE` (`0x056`)

| Field | Type |
|-------|------|
| itemId | uint32 |

### `SMSG_ITEM_QUERY_SINGLE_RESPONSE` (`0x058`)

Success (`item_template` / locale). All integers `uint32` unless noted.

| Field | Type |
|-------|------|
| itemId | uint32 |
| class | uint32 |
| subClass | uint32 |
| unk | uint32 | `-1` (`0xFFFFFFFF`) |
| name | string | |
| name2–4 | uint8 `0` × 3 | |
| displayId | uint32 |
| quality | uint32 |
| flags | uint32 |
| buyPrice, sellPrice | uint32 |
| inventoryType | uint32 |
| allowableClass, allowableRace | uint32 |
| itemLevel, requiredLevel | uint32 |
| requiredSkill, requiredSkillRank | uint32 |
| requiredSpell | uint32 |
| requiredHonorRank, requiredCityRank | uint32 |
| requiredReputationFaction, requiredReputationRank | uint32 |
| maxCount, stackable, containerSlots | uint32 |
| stats | 10 × (`uint32 statType`, `uint32 statValue`) | `MAX_ITEM_PROTO_STATS` |
| damage | 5 × (`float min`, `float max`, `uint32 school`) | `MAX_ITEM_PROTO_DAMAGES` |
| armor + 6 resistances | uint32 × 7 | holy, fire, nature, frost, shadow, arcane after armor |
| delay, ammoType | uint32 |
| rangedModRange | float |
| spells | 5 entries | `MAX_ITEM_PROTO_SPELLS` |
| bonding | uint32 |
| description | string | |
| pageText, languageId, pageMaterial | uint32 |
| startQuest, lockId, material, sheath | uint32 |
| randomProperty, randomSuffix | uint32 |
| block, itemSet, maxDurability | uint32 |
| area, map, bagFamily, totemCategory | uint32 |
| sockets | 3 × (`uint32 color`, `uint32 content`) | |
| socketBonus, gemProperties | uint32 |
| requiredDisenchantSkill | int32 |
| armorDamageModifier | float |
| duration | uint32 | seconds; added 2.4.2 |

Per spell slot if `Spell.SpellId` exists in spell store:

| Field | Type |
|-------|------|
| spellId | uint32 |
| spellTrigger | uint32 |
| spellCharges | int32 | negative → consume item when charges run out |
| cooldown | uint32 | DB if `SpellCooldown >= 0` or category CD set; else DBC `RecoveryTime` |
| category | uint32 | |
| categoryCooldown | uint32 | |

Empty spell slot: `0, 0, 0, uint32(-1), 0, uint32(-1)`.

Fail: `uint32(itemId | 0x80000000)`.

Slice 4: implement fail replies; full success layout is required as soon as bags/world items are shown.

## Query time

### `CMSG_QUERY_TIME` (`0x1CE`)

Empty.

### `SMSG_QUERY_TIME_RESPONSE` (`0x1CF`)

| Field | Type |
|-------|------|
| unixTime | uint32 | `time(nullptr)` |
| dailyQuestResetOffset | uint32 | seconds until next daily reset |

## Time sync (movement clock)

Sent in the login burst and then on a timer (`SendTimeSync`).

### `SMSG_TIME_SYNC_REQ` (`0x390`)

| Field | Type |
|-------|------|
| counter | uint32 | 0, then 1, … |

First interval 5 s after login, then 10 s.

### `CMSG_TIME_SYNC_RESP` (`0x391`)

| Field | Type |
|-------|------|
| counter | uint32 | must match a pending request |
| clientTimestamp | uint32 | client MS clock when it processed the req |

Unknown counter: ignore. CMaNGOS estimates RTT/2 and a `clockDelta` so server time ≈ clientTimestamp + clockDelta. Slice 4: accept and discard.

## Source

- `mangos-tbc/src/game/Entities/QueryHandler.cpp`
- `mangos-tbc/src/game/Entities/ItemHandler.cpp` (`HandleItemQuerySingleOpcode`)
- `mangos-tbc/src/game/Server/WorldSession.cpp` (`SendTimeSync`)
- `mangos-tbc/src/game/MotionGenerators/MovementHandler.cpp` (`HandleTimeSyncResp`)
