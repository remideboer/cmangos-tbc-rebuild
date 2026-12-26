# Inventory, gossip, quests, loot — index

Deep layouts:

| File | Coverage |
|------|----------|
| [gossip.md](gossip.md) | hello, menu, select, NPC text |
| [quest.md](quest.md) | giver list/details/accept/complete, query, kill credit, quest log fields |
| [loot.md](loot.md) | loot window, take item/gold, release |
| [inventory.md](inventory.md) | swap, split, destroy, vendor buy, player bank |
| [trainer.md](trainer.md) | trainer list / buy |
| [taxi.md](taxi.md) | flight master menu / activate |

GUIDs on gossip/quest/loot/vendor/trainer/taxi/bank are **raw uint64**. Item GUIDs use `HIGHGUID_ITEM`.

## Equipment slots

`EQUIPMENT_SLOT_START = 0` … `TABARD = 18`, `END = 19`. Bags 19–22, then backpack. Constants: `Player.h`.

## Vendor (slice 8 buy 1 item)

### `CMSG_LIST_INVENTORY` (`0x19E`)

| Field | Type |
|-------|------|
| guid | uint64 | vendor NPC |

### `SMSG_LIST_INVENTORY` (`0x19F`)

| Field | Type |
|-------|------|
| guid | uint64 |
| count | uint8 | `0` → extra `uint8` error (`0` = empty vendor) |
| items | count × (see below), cap `MAX_VENDOR_ITEMS = 150` |

Per item (count ≥ 1):

| Field | Type |
|-------|------|
| slot | uint32 | 1-based index written as the running count |
| itemId | uint32 |
| displayId | uint32 |
| maxCount | uint32 | `0xFFFFFFFF` = unlimited |
| price | uint32 | after reputation discount |
| maxDurability | uint32 |
| buyCount | uint32 |
| extendedCost | uint32 | `0` if none |

Buy: `CMSG_BUY_ITEM` — [inventory.md](inventory.md). Success: deduct copper, add item, `SMSG_ITEM_PUSH_RESULT`. Failure: `SMSG_INVENTORY_CHANGE_FAILURE`.

## `SMSG_INVENTORY_CHANGE_FAILURE` (`0x112`)

Source: `Player::SendEquipError`.

| Field | Type |
|-------|------|
| msg | uint8 | `EQUIP_ERR_OK = 0` is **only** this byte |
| itemGuid1 | uint64 | if msg ≠ OK. The client unlocks this item; with 0 it stays locked |
| itemGuid2 | uint64 |
| slot | uint8 | usually bag slot; bind-confirm uses `0` |
| extra | | `CANT_EQUIP_LEVEL_I`: `uint32` requiredLevel. Bind-confirm: `uint64`, `uint32`, `uint64` zeros |

## `SMSG_ITEM_PUSH_RESULT` (`0x166`)

Loot, quest, vendor, create.

| Field | Type |
|-------|------|
| playerGuid | uint64 |
| received | uint32 | `0` looted, `1` from NPC |
| created | uint32 | `0` received, `1` created |
| showInChat | uint32 |
| bagSlot | uint8 |
| itemSlot | uint32 | `0xFFFFFFFF` if merged onto a stack |
| entry | uint32 |
| suffixFactor | uint32 |
| randomPropId | uint32 |
| count | uint32 | this push |
| inventoryTotalCount | uint32 | how many of `entry` the player now has |

## `CMSG_USE_ITEM` (`0x0AB`)

Bag, slot, then a spell cast (count + [SpellCastTargets](spell.md)). Handler `HandleUseItemOpcode`. Full bag/slot/spell-count layout: `ItemHandler.cpp` when implementing use; slice 8 vendor buy does not need it.

## Source

- `mangos-tbc/src/game/Entities/Player.cpp` (`SendEquipError`, `SendNewItem`)
- `mangos-tbc/src/game/Entities/ItemHandler.cpp` (`SendListInventory`)
- `mangos-tbc/src/game/Entities/Player.h` (slot enums)
