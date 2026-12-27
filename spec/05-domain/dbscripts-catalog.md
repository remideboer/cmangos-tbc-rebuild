# dbscripts catalog

Delayed command lists on gossip, quest, spell, GO use, death, movement, events, relay. Same row shape on every `dbscripts_on_*` table. Per-command param meaning: `mangos-tbc/doc/script_commands.txt` and comments in `ScriptMgr.h`.

## Tables (`id` meaning)

| Table | `id` is |
|-------|---------|
| `dbscripts_on_creature_death` | creature entry |
| `dbscripts_on_creature_movement` | project-defined (often waypoint script) |
| `dbscripts_on_event` | event id (spell effect 61, taxi, GO data, …) |
| `dbscripts_on_go_use` | gameobject **guid** |
| `dbscripts_on_go_template_use` | gameobject **entry** |
| `dbscripts_on_gossip` | project-defined (gossip option) |
| `dbscripts_on_quest_end` | usually quest entry |
| `dbscripts_on_quest_start` | usually quest entry |
| `dbscripts_on_spell` | spell id |
| `dbscripts_on_relay` | project-defined; launched from EAI action 53 or other scripts |

Strings: `dbscript_string` / broadcast text. Random: `dbscript_random_templates`.

## Shared row

`script_commands.txt` says delay is in **seconds**. C++ schedules `std::chrono::milliseconds(delay)` using the SQL column as the duration — **C++ is wire-truth**. Runtime queue: [scripting-plugin-contract.md](scripting-plugin-contract.md). Prototype DDL: `dbscripts_on_creature_movement`.

| Column | Meaning |
|--------|---------|
| `id` | see table |
| `delay` | C++: milliseconds from script start (txt says seconds) |
| `priority` | order among same delay |
| `command` | see below |
| `datalong` `datalong2` `datalong3` | command-specific |
| `buddy_entry` | search for this creature/GO |
| `search_radius` | buddy search |
| `data_flags` | buddy / reverse / additional (see flags) |
| `dataint` … `dataint4` | command-specific (often text / extra) |
| `datafloat` | extra |
| `x` `y` `z` `o` | position |
| `speed` | movement |
| `condition_id` | skip step if false |
| `comments` | |

## Commands

C++ enum `ScriptCommand`. **39:** txt name `SET_FLY` = C++ `SET_HOVER`. Gap **56–57** (WotLK). Max used **58**.

| Id | Name | Id | Name |
|----|------|----|------|
| 0 | TALK | 30 | SEND_TAXI_PATH |
| 1 | EMOTE | 31 | TERMINATE_SCRIPT |
| 2 | FIELD_SET | 32 | PAUSE_WAYPOINTS |
| 3 | MOVE_TO | 33 | RESERVED_1 |
| 4 | FLAG_SET | 34 | TERMINATE_COND |
| 5 | FLAG_REMOVE | 35 | SEND_AI_EVENT |
| 6 | TELEPORT_TO | 36 | SET_FACING |
| 7 | QUEST_EXPLORED | 37 | MOVE_DYNAMIC |
| 8 | KILL_CREDIT | 38 | SEND_MAIL |
| 9 | RESPAWN_GAMEOBJECT | 39 | SET_HOVER (txt SET_FLY) |
| 10 | TEMP_SPAWN_CREATURE | 40 | DESPAWN_GO |
| 11 | OPEN_DOOR | 41 | RESPAWN |
| 12 | CLOSE_DOOR | 42 | SET_EQUIPMENT_SLOTS |
| 13 | ACTIVATE_OBJECT | 43 | RESET_GO |
| 14 | REMOVE_AURA | 44 | UPDATE_TEMPLATE |
| 15 | CAST_SPELL | 45 | START_RELAY_SCRIPT |
| 16 | PLAY_SOUND | 46 | CAST_CUSTOM_SPELL |
| 17 | CREATE_ITEM | 47 | INTERRUPT_SPELL |
| 18 | DESPAWN_SELF | 48 | MODIFY_UNIT_FLAGS |
| 19 | PLAY_MOVIE | 49 | SET_DATA_64 |
| 20 | MOVEMENT | 50 | ZONE_PULSE |
| 21 | SET_ACTIVEOBJECT | 51 | SPAWN_GROUP |
| 22 | SET_FACTION | 52 | SET_GOSSIP_MENU |
| 23 | MORPH_TO_ENTRY_OR_MODEL | 53 | SET_WORLDSTATE |
| 24 | MOUNT_TO_ENTRY_OR_MODEL | 54 | SET_SHEATHE |
| 25 | SET_RUN | 55 | SET_STRING_ID |
| 26 | ATTACK_START | 58 | SPAWN_SPAWN_GROUP |
| 27 | GO_LOCK_STATE | | |
| 28 | STAND_STATE | | |
| 29 | MODIFY_NPC_FLAGS | | |

## Rebuild status

`tbc-world` package `org.tbc.world.dbscript`. Every command that occurs in the 2026-12 `tbc-db` (15,902 rows) runs. An unsupported command logs once and is skipped; the rest of its script goes on.

- 21 is a no-op on purpose: every loaded map ticks.
- 30 SEND_TAXI_PATH flies the `TaxiPathNode.dbc` route at 32 yd/s; without the DBC files it answers "no route". Logging out in the air lands at the destination.
- 38 SEND_MAIL fills the mail from `mail_loot_template`; the text comes from the client's own mail template.
- 53 SET_WORLDSTATE and 58 SPAWN_SPAWN_GROUP work per map. Only spawn groups with one single condition of type 42 (WORLDSTATE) stay closed until it is met.
- Formations: the seven shapes follow `FormationData::FixSlotsPositions`, without its random variation.
- 35 SEND_AI_EVENT reaches EventAI event 30; an EventAI action the rebuild does not know is skipped there as elsewhere.
- Not supported buddies: by pool.
- A `conditions` row of a type the rebuild cannot evaluate counts as not met: 5, 13, 18, 19, 26, 30, 31, 38, 40.

## `data_flags` (bits)

| Value | Name |
|------:|------|
| `0x001` | BUDDY_AS_TARGET |
| `0x002` | REVERSE_DIRECTION |
| `0x004` | SOURCE_TARGETS_SELF |
| `0x008` | COMMAND_ADDITIONAL; for 10 TEMP_SPAWN_CREATURE: an active object, which also moves with no player near |
| `0x010` | BUDDY_BY_GUID |
| `0x020` | BUDDY_IS_PET |
| `0x040` | BUDDY_IS_DESPAWNED |
| `0x080` | BUDDY_BY_POOL |
| `0x100` | BUDDY_BY_SPAWN_GROUP |
| `0x200` | ALL_ELIGIBLE_BUDDIES |
| `0x400` | BUDDY_BY_GO |
| `0x800` | BUDDY_BY_STRING_ID |

Default without flags: source acts on target after buddy search.

## Source

- `mangos-tbc/doc/script_commands.txt`
- `mangos-tbc/src/game/DBScripts/ScriptMgr.h`
- `mangos-tbc/sql/base/mangos.sql`
