# Loot templates

Shared row shape (world DB): `entry`, `item`, `ChanceOrQuestChance`, `groupid`, `mincountOrRef`, `maxcount`, `condition_id`.

Negative `mincountOrRef` references `reference_loot_template`. Chance &lt; 0 means quest-drop only if the player has the quest.

Tables: `creature_loot_template`, `gameobject_loot_template`, `item_loot_template`, `fishing_loot_template`, `pickpocketing_loot_template`, `skinning_loot_template`, `disenchant_loot_template`, `prospecting_loot_template`, `mail_loot_template`, `reference_loot_template`.

Group loot method on the party (`groups.lootMethod`) selects FFA / RR / master / group / NBG. Rolls persist only in memory during the loot session.

Source: `mangos.sql`. Algorithm: `src/game/Loot/LootMgr.cpp`.
