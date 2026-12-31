# Loot packets

Corpse / GO loot window. GUIDs are **raw uint64**. Templates: [loot.md](../../04-persistence/tables/loot.md). Group need/greed: below.

All integers little-endian.

## Open window

### `CMSG_LOOT` (`0x15D`)

| Field | Type |
|-------|------|
| guid | uint64 | corpse, GO, or item |

### `SMSG_LOOT_RESPONSE` (`0x160`)

Source: `Loot::Show` + `GetLootContentFor`.

| Field | Type |
|-------|------|
| guid | uint64 |
| clientLootType | uint8 | `CORPSE = 1`, `PICKPOCKETING = 2`, `FISHING = 3`, `DISENCHANTING = 4` |
| gold | uint32 |
| itemCount | uint8 |
| items | itemCount × (see below) |

Per visible item:

| Field | Type |
|-------|------|
| lootSlot | uint8 |
| itemId | uint32 |
| count | uint32 |
| displayId | uint32 |
| randomSuffix | uint32 |
| randomPropertyId | uint32 |
| slotType | uint8 | `NORMAL = 0`, `VIEW = 1`, `MASTER = 2`, `REQS = 3`, `OWNER = 4` |

Solo starter-zone corpse: `clientLootType = 1`, `slotType = OWNER` (`4`) or `NORMAL` (`0`). Items the player must not see are omitted (not sent with a skip type).

## Take items and gold

### `CMSG_AUTOSTORE_LOOT_ITEM` (`0x108`)

| Field | Type |
|-------|------|
| itemSlot | uint8 | `lootSlot` from the response |

On success: add item, `SMSG_ITEM_PUSH_RESULT` ([inventory-gossip-quest.md](inventory-gossip-quest.md)), `SMSG_LOOT_REMOVED` with that slot.

### `CMSG_LOOT_MONEY` (`0x15E`)

Empty. Solo: add `gold` to the player (no `SMSG_LOOT_MONEY_NOTIFY`). Group share path sends `SMSG_LOOT_MONEY_NOTIFY` (`0x163`, `uint32` copper per player) then `SMSG_LOOT_CLEAR_MONEY` (`0x165`, empty).

### `SMSG_LOOT_REMOVED` (`0x162`)

| Field | Type |
|-------|------|
| lootIndex | uint8 |

## Close

### `CMSG_LOOT_RELEASE` (`0x15F`)

| Field | Type |
|-------|------|
| guid | uint64 |

### `SMSG_LOOT_RELEASE_RESPONSE` (`0x161`)

| Field | Type |
|-------|------|
| guid | uint64 |
| unk | uint8 | `1` |

After full loot, creature corpse may become skinnable (`skinning_loot_template`). No extra CMSG: status `LOOTED` + `SkinningLootId` → `UNIT_FLAG_SKINNABLE`. Spell effect 95 builds loot `LOOT_SKINNING` with `clientLootType = PICKPOCKETING (2)`, same `SMSG_LOOT_RESPONSE`, sent after `SMSG_SPELL_GO`: the client closes an open loot window when its own cast ends. Full skin → `SKINNED` (corpse despawn); release mid-skin → `SKIN_AVAILABLE`.

## Master loot give

### `CMSG_LOOT_MASTER_GIVE` (`0x2A3`)

| Field | Type |
|-------|------|
| lootGuid | uint64 | **raw** |
| itemSlot | uint8 |
| target | uint64 | **raw** |

Sender = loot master; target same group+map; slot type MASTER. Fail → `SMSG_LOOT_RESPONSE` guid, uint8 0, uint8 LootError. `SMSG_LOOT_MASTER_LIST` (`0x2A4`): uint8 count + count × raw player guid.

## Group loot method and rolls

### `CMSG_LOOT_METHOD` (`0x07A`)

Leader only. Then `SMSG_GROUP_LIST` update.

| Field | Type |
|-------|------|
| method | uint32 | `FREE_FOR_ALL=0`, `ROUND_ROBIN=1`, `MASTER_LOOT=2`, `GROUP_LOOT=3`, `NEED_BEFORE_GREED=4` |
| looter | uint64 | **raw** (master looter) |
| threshold | uint32 | item quality |

When group loot or need-before-greed starts a roll (`GroupLootRoll::SendStartRoll`), timeout `LOOT_ROLL_TIMEOUT` = 60 000 ms.

### `SMSG_LOOT_START_ROLL` (`0x2A1`)

| Field | Type |
|-------|------|
| lootGuid | uint64 | **raw** corpse/GO |
| itemSlot | uint32 |
| itemId | uint32 |
| randomSuffix | uint32 |
| randomPropertyId | uint32 |
| timeoutMs | uint32 | 60000 |
| voteMask | uint8 | pass=1 need=2 greed=4; need stripped if NEED_BEFORE_GREED and `CanUseItem` fails |

### `CMSG_LOOT_ROLL` (`0x2A0`)

| Field | Type |
|-------|------|
| lootGuid | uint64 | **raw** |
| itemSlot | uint32 |
| rollType | uint8 | `0` pass, `1` need, `2` greed, `3` disenchant |

`PlayerVote`. Broadcast `SMSG_LOOT_ROLL` as votes come in.

### `SMSG_LOOT_ROLL` (`0x2A2`)

| Field | Type |
|-------|------|
| lootGuid | uint64 | **raw** |
| itemSlot | uint32 |
| player | uint64 | **raw** voter |
| itemId | uint32 |
| randomSuffix | uint32 |
| randomPropertyId | uint32 |
| rollNumber | uint8 | `> 127` = passed |
| rollType | uint8 | |
| autoPass | uint8 | `0` |

### `SMSG_LOOT_ROLL_WON` (`0x29F`)

Same item header as start-roll, then winner **raw** guid, uint8 rollNumber, uint8 rollType.

### `SMSG_LOOT_ALL_PASSED` (`0x29E`)

Item header only (lootGuid, slot, itemId, suffix, property).

### Values while votes come in

`SMSG_LOOT_ROLL` carries number and type together: pass `128, 128`; need `0, 0`; greed `128, 2`. When the roll ends, the numbers
follow for everyone who chose the kind that won, `128, 128` for who said nothing, and then `SMSG_LOOT_ROLL_WON`.

### `SMSG_LOOT_LIST` (`0x3F8`)

To everyone who was near when a corpse becomes loot (not for free for all): lootGuid uint64 **raw**, master looter packed (`0` when the
method is not master loot), whose turn it is packed.

## Source

- `mangos-tbc/src/game/Loot/LootHandler.cpp`
- `mangos-tbc/src/game/Loot/LootMgr.cpp` / `LootMgr.h`
- `mangos-tbc/src/game/Groups/GroupHandler.cpp` (`CMSG_LOOT_METHOD`)
- `mangos-tbc/src/game/Spells/SpellEffects.cpp` (`EffectSkinning`)
