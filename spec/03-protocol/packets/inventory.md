# Inventory mutate, vendor buy, player bank

GUIDs **raw uint64**. Bags/slots are `uint8`. Combined pos: `(bag << 8) | slot`. `INVENTORY_SLOT_BAG_0` is the player (equipment + backpack). Index: [inventory-gossip-quest.md](inventory-gossip-quest.md). Failures: `SMSG_INVENTORY_CHANGE_FAILURE`.

All integers little-endian.

## Swap / split / destroy

### `CMSG_SWAP_ITEM` (`0x10C`)

| Field | Type |
|-------|------|
| dstbag | uint8 |
| dstslot | uint8 |
| srcbag | uint8 |
| srcslot | uint8 |

Same pos: ignore. Else `SwapItem`.

### `CMSG_SWAP_INV_ITEM` (`0x10D`)

| Field | Type |
|-------|------|
| srcslot | uint8 | bag 0 |
| dstslot | uint8 | bag 0 |

### `CMSG_SPLIT_ITEM` (`0x10E`)

| Field | Type |
|-------|------|
| srcbag | uint8 |
| srcslot | uint8 |
| dstbag | uint8 |
| dstslot | uint8 |
| count | uint8 |

count 0 or same pos: ignore.

### `CMSG_DESTROYITEM` (`0x111`)

| Field | Type |
|-------|------|
| bag | uint8 |
| slot | uint8 |
| count | uint8 | 0 = whole stack |
| data1..3 | uint8 | unused |

`ITEM_FLAG_NO_USER_DESTROY`: `EQUIP_ERR_CANT_DROP_SOULBOUND`. Combat may block unequip of worn items.

## Vendor buy

### `CMSG_BUY_ITEM` (`0x1A2`)

| Field | Type |
|-------|------|
| vendor | uint64 | **raw** |
| item | uint32 | item id |
| count | uint8 |
| unk | uint8 | client sends `1` |

`BuyItemFromVendor`. Success: deduct copper, add item, `SMSG_ITEM_PUSH_RESULT`.

## Player bank

Banker NPC: `UNIT_NPC_FLAG_BANKER`.

### `CMSG_BANKER_ACTIVATE` (`0x1B7`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** banker |

### `SMSG_SHOW_BANK` (`0x1B8`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

### `CMSG_BUY_BANK_SLOT` (`0x1B9`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** |

Next slot from `BankBagSlotPrices.dbc`. Result `SMSG_BUY_BANK_SLOT_RESULT` (`0x1BA`, uint32 error).

### `CMSG_AUTOSTORE_BANK_ITEM` (`0x282`)

| Field | Type |
|-------|------|
| srcbag | uint8 |
| srcslot | uint8 |

If source is a bank pos → store to inventory; else → bank. Buyback is **not** SQL ([player-persistence.md](../../05-domain/player-persistence.md)).

### `CMSG_AUTOBANK_ITEM` (`0x283`)

| Field | Type |
|-------|------|
| srcbag | uint8 |
| srcslot | uint8 |

Always inventory → bank (`CanBankItem`).

## Auto-equip / bag store / ammo

### `CMSG_AUTOEQUIP_ITEM` (`0x10A`)

| Field | Type |
|-------|------|
| srcbag | uint8 |
| srcslot | uint8 |

`CanEquipItem` then equip or swap. Bag destination → `SMSG_OPEN_CONTAINER` (`0x113`, raw item guid).

### `CMSG_AUTOEQUIP_ITEM_SLOT` (`0x10F`)

| Field | Type |
|-------|------|
| itemGuid | uint64 |
| dstslot | uint8 | `EQUIPMENT_SLOT_*`, bag 0 |

Sent by `/equipslot`. Ignored when `dstslot` is no equipment slot or the item is there already; else `Player::SwapItem`.

### `CMSG_AUTOSTORE_BAG_ITEM` (`0x10B`)

| Field | Type |
|-------|------|
| srcbag | uint8 |
| srcslot | uint8 |
| dstbag | uint8 |

Store into any free slot of `dstbag` (`NULL_SLOT`). Same-slot no-op → `EQUIP_ERR_NONE`.

### `CMSG_SET_AMMO` (`0x268`)

| Field | Type |
|-------|------|
| item | uint32 | item id; **0** = clear ammo |

Dead → equip error. Else `SetAmmo` / `RemoveAmmo`.

## Sell / buy-in-slot / buyback / repair

### `CMSG_SELL_ITEM` (`0x1A0`)

| Field | Type |
|-------|------|
| vendor | uint64 | **raw** `UNIT_NPC_FLAG_VENDOR` |
| item | uint64 | **raw** |
| count | uint8 | **0** = whole stack |

Money: `SellPrice × count` (scaled if negative spell charges). Item → buyback FIFO. No success SMSG.

### `SMSG_SELL_ITEM` (`0x1A1`) — fail only

| Field | Type |
|-------|------|
| vendor | uint64 |
| item | uint64 |
| param | uint32 | only if `param > 0` |
| result | uint8 | `SellResult` 1–6 |

### `CMSG_BUY_ITEM_IN_SLOT` (`0x1A3`)

| Field | Type |
|-------|------|
| vendor | uint64 |
| item | uint32 |
| bagGuid | uint64 | player guid = bag 0, else bag item |
| bagslot | uint8 |
| count | uint8 |

`BuyItemFromVendor`. Fail: `SMSG_BUY_FAILED` / equip error.

### `SMSG_BUY_FAILED` (`0x1A5`)

| Field | Type |
|-------|------|
| vendor | uint64 |
| item | uint32 |
| param | uint32 | if `param > 0` |
| result | uint8 | `BuyResult` |

### `CMSG_BUYBACK_ITEM` (`0x290`)

| Field | Type |
|-------|------|
| vendor | uint64 |
| slot | uint32 | inventory **74–85** (`BUYBACK_SLOT_START=74`, `END=86`, 12 slots) |

Price field `PLAYER_FIELD_BUYBACK_PRICE_1 + (slot−74)`. Not SQL; FIFO overwrite; ~30 h timestamp fields.

### `CMSG_REPAIR_ITEM` (`0x2A8`)

| Field | Type |
|-------|------|
| npc | uint64 | **raw** `UNIT_NPC_FLAG_REPAIR` |
| item | uint64 | **0** = repair all |
| guildBank | uint8 | TBC 2.3.2+ |

Cost: `LostDur × DurabilityCosts[ilvl].mult[subclass] × DurabilityQuality[(Quality+1)×2] × reputationDiscount`; min 1. All: equipped + backpack + bags (not bank/buyback). Guild: withdraw rights + bank gold; log repair. No success SMSG.

## Wrap / open / read / sockets / temp enchant

### `CMSG_WRAP_ITEM` (`0x1D3`)

| Field | Type |
|-------|------|
| gift_bag | uint8 |
| gift_slot | uint8 | wrapping paper (`ITEM_FLAG_IS_WRAPPER`) |
| item_bag | uint8 |
| item_slot | uint8 |

Blocks: equipped, already wrapped, bag, soulbound, stack ≠ 1, unique MaxCount, casting. Writes `character_gifts`; `ITEM_DYNFLAG_WRAPPED`; consume 1 paper.

### `CMSG_OPEN_ITEM` (`0x0AC`)

| Field | Type |
|-------|------|
| bag | uint8 |
| slot | uint8 |

Level/lock checks. Wrapped → unwrap from `character_gifts`. Else loot (`LOOT_PICKPOCKETING`) and show window.

### `CMSG_READ_ITEM` (`0x0AD`)

| Field | Type |
|-------|------|
| bag | uint8 |
| slot | uint8 |

Needs `PageText`. OK → `SMSG_READ_ITEM_OK` (`0x0AE`); fail → `SMSG_READ_ITEM_FAILED` (`0x0AF`) **and** equip error. Both SMSG: raw item guid only.

### `CMSG_SOCKET_GEMS` (`0x347`)

| Field | Type |
|-------|------|
| item | uint64 | **raw** |
| gem[0..2] | 3 × uint64 | empty = 0; `MAX_GEM_SOCKETS=3` |

Socket must exist. Meta socket ↔ meta gem only. Duplicate gem guid rejected. Unique-equip gems checked across sockets/gear. Writes `SOCK_ENCHANTMENT_SLOT+i` from `GemProperties.spellitemenchantement`; destroys gem items.

Bonus (`Item::GemsFitSockets`): each socket `(GemColor & SocketColor) != 0`; empty colored socket fails. Toggle `BONUS_ENCHANTMENT_SLOT` = `socketBonus` or 0. Colors: META=1, RED=2, YELLOW=4, BLUE=8. Silent reject / unique-equip error; no dedicated opcode.

### `CMSG_CANCEL_TEMP_ENCHANTMENT` (`0x379`)

| Field | Type |
|-------|------|
| eslot | uint32 | equipment slot, bag 0 |

Clears `TEMP_ENCHANTMENT_SLOT` if present. No reply.

## Enchant effects (domain)

| Effect | Slot | Rule |
|--------|------|------|
| 53 `ENCHANT_ITEM` | `PERM_ENCHANTMENT_SLOT` (0) | `EffectMiscValue` = enchant id; duration 0 |
| 54 `ENCHANT_ITEM_TEMPORARY` | `TEMP_ENCHANTMENT_SLOT` (1) | duration = `damage` seconds (else 3600); stored ms |
| 92 `ENCHANT_HELD_ITEM` | TEMP on **mainhand** | skip if a different temp enchant exists |

## Source

- `mangos-tbc/src/game/Entities/ItemHandler.cpp`
- `mangos-tbc/src/game/Entities/NPCHandler.cpp` (`HandleBankerActivateOpcode`, `HandleRepairItemOpcode`)
- `mangos-tbc/src/game/Spells/SpellHandler.cpp` (`HandleOpenItemOpcode`)
- `mangos-tbc/src/game/Spells/SpellEffects.cpp` (`EffectEnchantItem*`)
