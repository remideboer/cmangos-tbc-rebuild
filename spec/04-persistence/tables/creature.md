# Creatures

## `creature_template` (world)

PK `Entry`. Display ids, faction, npc flags, unit flags, speeds, multipliers, loot ids, trainer/vendor/gossip ids, `AIName`, `ScriptName`, immunities, rank, type.

`NpcFlags` bits select gossip/quest/vendor/trainer/flight/spirit healer/etc. `AIName='EventAI'` → `creature_ai_scripts` (runtime: [scripting-plugin-contract.md](../../05-domain/scripting-plugin-contract.md)). Non-empty `ScriptName` → plugin registry (missing factory: log, do not crash).

## `creature` (world)

Spawn row. PK `guid`. `id` = template (or 0 if `creature_spawn_entry` picks randomly). `map`, positions, `spawnMask` (difficulty bits), respawn min/max, `spawndist`, `MovementType`.

Loaded when the grid is activated. Respawn times while the server runs are stored in **character DB** `creature_respawn` so a restart does not instantly respawn bosses.

## Related

`creature_addon`, `creature_template_addon`, `creature_movement` / `waypoint_path`, `creature_loot_template`, `creature_template_spells`, `creature_linking`, pools, spawn groups.

Source: `mangos.sql`. Content rows: tbc-db.
