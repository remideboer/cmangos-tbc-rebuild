# Items: `item_instance` + `character_inventory`

Graph rules and save triggers: [player-persistence.md](../../05-domain/player-persistence.md).

## `item_instance`

PK `guid` (item low GUID). `itemEntry` → `item_template.entry`. `owner_guid` → character (0 if in mail/AH — still linked via those tables).

`charges` and `enchantments` are space-separated text arrays. `durability`, `flags`, `randomPropertyId`, `itemTextId` map to item update fields.

Allocator: at world start `ObjectMgr::SetHighestGuids` sets next guid to `MAX(item_instance.guid)+1`, then deletes dangling `character_inventory` / `mail_items` / `auction` / `guild_bank_item` rows with item guid **≥** that next value. Do not reuse a low guid while mail/AH/guild-bank may still reference it.

## `character_inventory`

PK `item` (item guid). `guid` = owner character. `bag` = 0 for player slots; items inside a bag use that bag’s item guid. `slot` = index. `item_template` denormalized entry.

**Invariant:** every equipped or bagged item has exactly one inventory row and one `item_instance`. Mail/AH/guild-bank items are **not** in inventory.

`(guid, bag, slot)` occupancy is exclusive at runtime. `equipmentCache` on `characters` is a denormalized enum snapshot, not a second source of truth.

## Item `uState` → SQL

`Player::SaveItemToInventory` then `Item::SaveToDB`:

| State | `character_inventory` | `item_instance` |
|-------|----------------------|-----------------|
| `ITEM_NEW` | INSERT | `REPLACE INTO` |
| `ITEM_CHANGED` | UPDATE bag/slot/owner/template | UPDATE all instance fields |
| `ITEM_UNCHANGED` | no-op | no-op |
| `ITEM_REMOVED` | DELETE WHERE item | DELETE instance; also `character_gifts`, `item_loot`, `item_text` if present |

Wrapped items (`ITEM_DYNFLAG_WRAPPED`) UPDATE `character_gifts.guid` on change.

## Buyback is not persisted

On `_SaveInventory`, every occupied buyback slot that is not already `ITEM_NEW`: `DELETE` inventory + instance, then `FSetState(ITEM_NEW)`. Vendor buyback does not survive logout/restart.

## Queue integrity (CMaNGOS quirk)

Dirty items sit in `m_itemUpdateQueue`. Before write, each queued item’s `(bag,slot)` must equal `GetItemByPos`. On mismatch: log, sysmsg `LANG_ITEM_SAVE_FAILED`, **return without writing inventory**. The surrounding `SaveToDB` transaction still commits gold, position, spells, etc. Do not invent a full rollback.

`SaveInventoryAndGoldToDB` is the fast path: `_SaveInventory` + `UPDATE characters SET money` only.

## Load

```
character_inventory JOIN item_instance
  ON character_inventory.item = item_instance.guid
WHERE character_inventory.guid = ?
ORDER BY bag, slot
```

`ORDER BY bag` fills bag objects before their contents. Unknown prototype or `LoadFromDB` failure: DELETE both rows. Item that cannot occupy the stored slot: mailed to the player.

## Character delete

Immediate `DeleteFromDB` (method 0): `DELETE FROM character_inventory WHERE guid` and `DELETE FROM item_instance WHERE owner_guid`. Delayed delete (`deleteDate`) does **not** wipe items until the keep-days purge.

## `item_template` (world DB)

Static definition: class/subclass, quality, stats, damage, armor, spells, bonding, stack, displayid, inventory type, requirements. Filled by tbc-db. Runtime must not UPDATE this table for normal play.

Source: `characters.sql`, `mangos.sql`, `Player::_SaveInventory`, `Item::SaveToDB`, `ObjectMgr::SetHighestGuids`.
