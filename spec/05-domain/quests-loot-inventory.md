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

## Learning

- Effect 36 teaches `EffectTriggerSpell`; the client gets SMSG_LEARNED_SPELL, or SMSG_SUPERCEDED_SPELL for a rank that replaces another. `spell_learn_spell` comes along (`spell/Learning`).
- A recipe casts 483 and names its lesson in the second spell column. A known recipe is refused with SPELL_FAILED_SPELL_LEARNED and kept; CMaNGOS uses it up.
- A spell with effect 118 is a rank: skill, step, cap 75 per step (`content/SkillRanks`). Practice stays, Riding is known at once, a lower rank takes nothing away. The first rank also teaches the SkillLineAbility rows with learnOnGet 1.
- Unlearning a primary profession removes every spell of its skill line.
- A point gained by crafting, gathering or fishing goes to the client within the same world step (`SessionTicks`). There is no packet for the chat line: the 8606 client writes "Your skill in ... has increased to ..." (`ERR_SKILL_UP_SI`) when the `PLAYER_SKILL_INFO` field changes.

## Loot

`LootMgr` fills `Loot` from templates. Gold + items. Group: round robin / group loot threshold / master. Need/greed rolls. Skinning after fully looted if skill and `skinning_loot_template`.

## Quests

Accept → status incomplete. Kill/cast/item/explore/timed. Complete → reward. Repeatable/dailies reset. ExclusiveGroup: only one of a set.

- `content/QuestTerms` decides alone whether a quest may be taken: race, class (a Hero has none), skill, `RequiredCondition`, game event, exclusive group, the quests before, reputation, 25 dailies. Mark, menu and click all ask it. Levels never refuse (deliberate).
- `content/QuestItemWatch` compares the bags with the quest log every step of the world, so an item counts however it came: made, mailed, traded, bought back. Looting and buying tell the log at once.
- A companion that does the quest with its owner only needs the quest before, the reputation and a day without this daily.
- Custom: quest items count for the player and the own companions together, bags only, and are handed in together (`docs/features/group-quest-objectives.md`). The client counts only its own bags, so the giver then opens the reward window at once.
- `Method` 0: handed in at once, never in the log. Asked items must be carried (backpack and bags, not the bank); asked money must be there. A reward that cannot be stored refuses the quest.
- Objects and items give and end quests as creatures do. The start item goes, unless the quest asks for it.
- A day starts at 06:00. Dailies of the day are in `character_daily_quest (guid, quest, quest_day)`, which the server creates itself; honor is in `characters.totalHonorPoints`.
- Of the `game_event` rows of a group with a length of a day, one runs each day (`events/DailyEvents`): the random daily of fishing, cooking, dungeon, heroic and battleground. The day decides which, so a restart keeps it.
- Reward: items, one choice, money, XP, reputation, honor (kills), spell cast by the giver or taught, mail after a delay.
- Not built: titles, one timed quest at a time, conditions of an instance script (11 quests stay hidden), the phases of Quel'Danas after the first.

Area triggers: `areatrigger_involvedrelation` / exploration.

## Persistence

`character_inventory`, `item_instance`, `character_queststatus*`. Buyback is **not** written to SQL. Graph, GUID alloc, load `ORDER BY bag,slot`: [player-persistence.md](player-persistence.md), [item_instance.md](../04-persistence/tables/item_instance.md).

## 8606 mapping

[packets/inventory-gossip-quest.md](../03-protocol/packets/inventory-gossip-quest.md) (vendor / push / equip error), [gossip.md](../03-protocol/packets/gossip.md), [quest.md](../03-protocol/packets/quest.md), [loot.md](../03-protocol/packets/loot.md).

## Acceptance

US-032, US-040 for items. Vendor buy deducts copper and adds item.

## Source

`Player.cpp` inventory, `LootMgr.cpp`, `src/game/Quests/`.
