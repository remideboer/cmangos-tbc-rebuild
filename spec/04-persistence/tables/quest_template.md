# `quest_template`

PK `entry`. Title/texts, level gates, race/class masks, prev/next/exclusive group, objectives (item, creature/GO, spell, reputation), rewards (XP, money, items, rep, title).

`Method`: 0 auto-complete, 2 normal. `QuestFlags` / `SpecialFlags` (daily, repeatable, raid, …).

## Runtime (character DB)

`character_queststatus`: status (none/incomplete/complete/failed/rewarded), timers, creature/item counts.

Daily/weekly/monthly: extra tables + `saved_variables` reset timestamps. World tick calls `ResetDailyQuests` at configured local hour.

Questgivers: `creature_questrelation` / `involvedrelation` and GO equivalents. Gossip may also offer quests.

Source: `mangos.sql` + `characters.sql`.
