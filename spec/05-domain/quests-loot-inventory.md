# Quests, loot, inventory

## Purpose

Item containers, loot rolls, quest log and objectives.

## Invariants

- Item guid unique; inventory slot occupancy exclusive.
- Quest log ≤ 25 entries (player fields).
- Loot window is per-corpse/GO; releasing loot allows decay.
- Money and items granted only after successful DB-safe mutations (best-effort: CMaNGOS does in-memory then async SQL).

## Inventory

Slots: equipment 0–18, bags 19–22, backpack, bank, buyback, keyring. Constants in `Item.h`.

Use item: if spell on item, cast with item as source; consume charges.

Swap/split/destroy/bank/vendor buy/sell/repair/sockets: [inventory.md](../03-protocol/packets/inventory.md). Trainers: [trainer.md](../03-protocol/packets/trainer.md).

## Loot

`LootMgr` fills `Loot` from templates. Gold + items. Group: round robin / group loot threshold / master. Need/greed rolls. Skinning after fully looted if skill and `skinning_loot_template`.

## Quests

Accept → status incomplete. Kill/cast/item/explore/timed. Complete → reward. Repeatable/dailies reset. ExclusiveGroup: only one of a set.

Area triggers: `areatrigger_involvedrelation` / exploration.

## Persistence

`character_inventory`, `item_instance`, `character_queststatus*`. Buyback is **not** written to SQL. Graph, GUID alloc, load `ORDER BY bag,slot`: [player-persistence.md](player-persistence.md), [item_instance.md](../04-persistence/tables/item_instance.md).

## 8606 mapping

[packets/inventory-gossip-quest.md](../03-protocol/packets/inventory-gossip-quest.md) (vendor / push / equip error), [gossip.md](../03-protocol/packets/gossip.md), [quest.md](../03-protocol/packets/quest.md), [loot.md](../03-protocol/packets/loot.md).

## Acceptance

US-032, US-040 for items. Vendor buy deducts copper and adds item.

## Source

`Player.cpp` inventory, `LootMgr.cpp`, `src/game/Quests/`.
