# EventAI catalog

Enable with `creature_template.AIName = 'EventAI'`. Interpreter: load ACID (`tbc-db/ACID/acid_tbc.sql`) as-is. Tutorials and examples stay in `mangos-tbc/doc/EventAI.txt` — do not copy them here.

Model: IF `event_type` THEN up to **3** actions. Times in **milliseconds**. `event_inverse_phase_mask`: event does **not** fire in those phases.

## `creature_ai_scripts`

| Column | Meaning |
|--------|---------|
| `id` | row id |
| `creature_id` | positive = `creature_template.entry`; negative = `creature.guid`, on top of the rows of its entry |
| `event_type` | see events |
| `event_inverse_phase_mask` | skip in these phases |
| `event_chance` | 0–100 |
| `event_flags` | see flags |
| `event_param1` … `event_param6` | per event type |
| `action1_type` + `action1_param1`…`3` | first action |
| `action2_*` / `action3_*` | same |
| `comment` | |

Related: `creature_ai_texts` (negative text ids for say), `creature_ai_summons` (action 32 spawn coords).

## Events (txt 0–37)

Gap **19–20** in the txt; C++ still defines them (below). Params map to `event_param1`….

| Id | Name | Params |
|----|------|--------|
| 0 | TIMER_IN_COMBAT | InitMin, InitMax, RepeatMin, RepeatMax |
| 1 | TIMER_OOC | InitMin, InitMax, RepeatMin, RepeatMax |
| 2 | HP | HPMax%, HPMin%, RepeatMin, RepeatMax |
| 3 | MANA | ManaMax%, ManaMin%, RepeatMin, RepeatMax |
| 4 | AGGRO | none |
| 5 | KILL | RepeatMin, RepeatMax, PlayerOnly |
| 6 | DEATH | ConditionId |
| 7 | EVADE | none |
| 8 | SPELLHIT | SpellID, Schoolmask, RepeatMin, RepeatMax |
| 9 | RANGE | MinDist, MaxDist, RepeatMin, RepeatMax |
| 10 | OOC_LOS | NoHostile, MaxRange, RepeatMin, RepeatMax, PlayerOnly, ConditionId |
| 11 | SPAWNED | Condition, CondValue1 |
| 12 | TARGET_HP | HPMax%, HPMin%, RepeatMin, RepeatMax |
| 13 | TARGET_CASTING | RepeatMin, RepeatMax |
| 14 | FRIENDLY_HP | HPDeficit, Radius, RepeatMin, RepeatMax, IsPercent |
| 15 | FRIENDLY_IS_CC | DispelType, Radius, RepeatMin, RepeatMax |
| 16 | FRIENDLY_MISSING_BUFF | SpellId, Radius, RepeatMin, RepeatMax, Flags |
| 17 | SUMMONED_UNIT | CreatureId, RepeatMin, RepeatMax |
| 18 | TARGET_MANA | ManaMax%, ManaMin%, RepeatMin, RepeatMax |
| 21 | REACHED_HOME | none |
| 22 | RECEIVE_EMOTE | EmoteId, ConditionId |
| 23 | AURA | SpellID, Stack, RepeatMin, RepeatMax |
| 24 | TARGET_AURA | SpellID, Stack, RepeatMin, RepeatMax |
| 25 | SUMMONED_JUST_DIED | CreatureId, RepeatMin, RepeatMax |
| 26 | SUMMONED_JUST_DESPAWN | CreatureId, RepeatMin, RepeatMax |
| 27 | MISSING_AURA | SpellID, Stack, RepeatMin, RepeatMax |
| 28 | TARGET_MISSING_AURA | SpellID, Stack, RepeatMin, RepeatMax |
| 29 | TIMER_GENERIC | InitMin, InitMax, RepeatMin, RepeatMax |
| 30 | RECEIVE_AI_EVENT | AIEventType, SenderEntry |
| 31 | ENERGY | EnergyMax%, EnergyMin%, RepeatMin, RepeatMax |
| 32 | SELECT_ATTACKING_TARGET | MinRange, MaxRange, RepeatMin, RepeatMax (deprecated) |
| 33 | FACING_TARGET | BackOrFront, unused, RepeatMin, RepeatMax |
| 34 | SPELLHIT_TARGET | SpellID, Schoolmask, RepeatMin, RepeatMax |
| 35 | DEATH_PREVENTED | none |
| 36 | TARGET_NOT_REACHABLE | none |
| 37 | SPELL_CAST | SpellID |

### C++-only events (interpreter extras; unused in TBC ACID)

| Id | Name |
|----|------|
| 19 | QUEST_ACCEPT |
| 20 | QUEST_COMPLETE |
| 38–42 | BOARD_VEHICLE, PASSENGER_BOARDED, VEHICLE_RETURN, PASSENGER_SPAWN, PASSENGER_CONTROL_END |

## Actions (0–65)

C++ names: txt `QUEST_CASTCREATUREGO` / `CASTCREATUREGO_ALL` = `CAST_EVENT` / `CAST_EVENT_ALL`. Unused 6–8 named `RANDOM_SAY/YELL/TEXTEMOTE` in C++.

| Id | Name | Params |
|----|------|--------|
| 0 | NONE | — |
| 1 | TEXT | −TextId1..3 (prefer 54) |
| 2 | SET_FACTION | FactionId, Flags |
| 3 | MORPH_TO_ENTRY_OR_MODEL | CreatureEntry, ModelId |
| 4 | SOUND | SoundId |
| 5 | EMOTE | EmoteId |
| 6–8 | UNUSED | — |
| 9 | RANDOM_SOUND | SoundId1..3 |
| 10 | RANDOM_EMOTE | EmoteId1..3 |
| 11 | CAST | SpellId, Target, CastFlags |
| 12 | SPAWN | CreatureID, Target, DurationMs |
| 13 | THREAT_SINGLE | Threat, Target, IsDirect |
| 14 | THREAT_ALL_PCT | Threat% |
| 15 | QUEST_EVENT | QuestID, Target, RewardGroup |
| 16 | CAST_EVENT | CreatureID, SpellId, Target |
| 17 | SET_UNIT_FIELD | Field, Value, Target (deprecated) |
| 18 | SET_UNIT_FLAG | Flags, Target |
| 19 | REMOVE_UNIT_FLAG | Flags, Target |
| 20 | AUTO_ATTACK | AllowAutoAttack |
| 21 | COMBAT_MOVEMENT | AllowCombatMovement |
| 22 | SET_PHASE | Phase |
| 23 | INC_PHASE | Value |
| 24 | EVADE | CombatOnly? |
| 25 | FLEE_FOR_ASSIST | — |
| 26 | QUEST_EVENT_ALL | QuestId, UseThreatList |
| 27 | CAST_EVENT_ALL | QuestId, SpellId |
| 28 | REMOVEAURASFROMSPELL | Target, Spellid |
| 29 | RANGED_MOVEMENT | Distance, Angle |
| 30 | RANDOM_PHASE | PhaseId1..3 |
| 31 | RANDOM_PHASE_RANGE | PhaseMin, PhaseMax |
| 32 | SUMMON_ID | CreatureID, Target, SummonID |
| 33 | KILLED_MONSTER | CreatureID, Target |
| 34 | SET_INST_DATA | Field, Data |
| 35 | SET_INST_DATA64 | Field, Target |
| 36 | UPDATE_TEMPLATE | TemplateId, Team |
| 37 | DIE | — |
| 38 | ZONE_COMBAT_PULSE | — |
| 39 | CALL_FOR_HELP | Radius |
| 40 | SET_SHEATH | 0/1/2 |
| 41 | FORCE_DESPAWN | Delay ms |
| 42 | SET_DEATH_PREVENTION | 0/1 |
| 43 | MOUNT_TO_ENTRY_OR_MODEL | Entry, ModelId |
| 44 | CHANCED_TEXT | Chance, −TextId1/2 (prefer 54) |
| 45 | THROW_AI_EVENT | EventType, Radius, Target |
| 46 | SET_THROW_MASK | EventTypeMask |
| 47 | SET_STAND_STATE | StandState |
| 48 | CHANGE_MOVEMENT | MovementType, Wander/PathId |
| 49 | REUSE | — |
| 50 | SET_REACT_STATE | ReactState |
| 51 | PAUSE_WAYPOINTS | DoPause |
| 52 | INTERRUPT_SPELL | CurrentSpellTypes |
| 53 | START_RELAY_SCRIPT | RelayId, Target |
| 54 | TEXT_NEW | TextId, Target, TemplateId |
| 55 | ATTACK_START | Target |
| 56 | DESPAWN_GUARDIANS | EntryId (0=all) |
| 57 | SET_RANGED_MODE | RangeModeType, chaseDistance |
| 58 | SET_WALK | WalkSetting |
| 59 | SET_FACING | Target, Reset |
| 60 | SET_SPELL_SET | SetId |
| 61 | SET_IMMOBILIZED_STATE | Apply, CombatOnly |
| 62 | SET_DESPAWN_AGGREGATION | Mask, Entry1, Entry2 |
| 63 | SET_IMMUNITY_SET | SetId |
| 64 | SET_FOLLOW_MOVEMENT | 0/1 |
| 65 | RETREAT | — |

## Not supported by this server yet

Counted on 2026-12-23 in the project database (`creature_ai_scripts`, 19,075 rows of 7,113 creatures) as rows / creatures. An unsupported action is skipped and the other actions of its row still run; a row with an unsupported event never runs. Everything else in this file that occurs in the database is handled by `EventAi`.

| Action | Rows / creatures | Why |
|--------|------------------|-----|
| 34 SET_INST_DATA, 35 SET_INST_DATA64 | 75 / 41 | needs the instance script of that dungeon; Shadowfang Keep watches its bosses itself |
| 60 SET_SPELL_SET | 8 / 2 | needs `creature_spell_list` |
| 62 SET_DESPAWN_AGGREGATION, 63 SET_IMMUNITY_SET | 6 / 5 | raids |
| 29 RANGED_MOVEMENT, 16 CAST_EVENT | 2 / 2 | |

| Event | Rows / creatures | Event | Rows / creatures |
|-------|------------------|-------|------------------|
| 26 SUMMONED_JUST_DESPAWN | 0 | 35 DEATH_PREVENTED | 0 |

The map and zone condition of SPAWNED (11) is not read either. Of its casts only the lasting auras on the creature itself arrive (not stealth or invisibility); summons and auras with a duration do not.

Life of a row: aggro rows and in-combat timers start again with every fight, all other one-shot rows after the creature is home, and every row after a respawn (`CreatureEventAI::EnterCombat`, `Reset`, `JustRespawned`).

### Getting help, facing and emotes

- A target that does not exist makes the action fail; it never falls back to the creature itself. SPAWNER is the creature whose script called it, else the unit in `UNIT_FIELD_SUMMONEDBY` or `CREATEDBY`.
- SPAWN and SUMMON_ID: the lifetime runs in milliseconds (`spawntimesecs` too) and only outside a fight; the summoned creature attacks the target of the row at once, unless that is SELF. The client is not told who called it. SUMMONED_UNIT and SUMMONED_JUST_DIED reach a living summoner one map tick later, also for creatures of a summon spell.
- TARGET_CASTING waits param 1 to 2 before the next check; FACING_TARGET needs the target within 5 yards (reach excluded) and looks at the half circle in front of or behind the target.
- FRIENDLY_HP, FRIENDLY_IS_CC, FRIENDLY_MISSING_BUFF and SELECT_ATTACKING_TARGET start with their repeat time at the pull. The radius for a missing buff is the range of the spell.
- CALL_FOR_HELP reaches friends whose faction responds to calls (`FactionTemplate` flag 0x1, not 0x400). ZONE_COMBAT_PULSE pulls every player in a dungeon; elsewhere it does nothing for a creature without enemies.
- RECEIVE_EMOTE takes the id of `EmotesText.dbc`, action EMOTE that of `Emotes.dbc`. A player's text emote is seen and answered within 25 yards.
- UPDATE_TEMPLATE keeps the fight and the health percentage, and goes on with the rows of the new entry. Look, mount, stand state and emote state of the script end with the respawn.

### Enemies that belong together

`world/Allies`, `content/CreatureLinks` and `dbscript/Followings`; sources `CreatureLinkingMgr`, `CreatureGroup::TriggerLinkingEvent`, `Unit::TriggerAggroLinkingEvent` and `UnitAI::CheckForHelp`.

- Two seconds into a fight, when the attacked creature is still alive: its spawn group (flag 1) and its linked creatures join at any distance, and so do the friends that stood within `CallForHelp` yards (5 without a value) in line of sight at the pull and whose faction responds to calls. After that, every second, an idle friend within 5 yards that would attack the enemy on sight. In a dungeon the faction does not matter.
- No help for a creature that is stunned, confused or fleeing, nor from or for extra flag 0x800. Critters, creatures with a master, passive ones and extra flag 0x2 never come.
- Spawn group flag 2: the fallen respawn once a survivor is home or back, after their body is gone. Flag 4: all go home together.
- `creature_linking` (spawn) wins from `creature_linking_template` (entry, `search_range` between the spawns). Flags: 0x1 joins the master, 0x2 brings the master, 0x4 and 0x8 respawn on evade, 0x10 leaves, 0x20 dies and 0x40 respawns on the death of the master, 0x80 respawns and 0x100 leaves when the master comes back, 0x200 walks along, 0x400 and 0x800 respawn only with a living or a dead master, 0x1000 leaves and 0x4000 goes home on evade, 0x2000 leaves with the body.
- Choice: CMaNGOS stores whether a creature has called before and then asks only creatures that had, so a normal pull never calls. The rebuild lets the pulled creature call, and those that were called stay silent.
- Not built: a boss fight that is under way does not hold back a respawn (0x400), linked spawn groups, and following a master that is summoned later.

### Movement

- SET_WALK (0 = run, 1 = walk) counts for paths; the values for the chase (2, 3) do not occur. SET_IMMOBILIZED_STATE holds the creature in place while it fights on; the client gets no root packet for it.
- SET_FOLLOW_MOVEMENT 0 lets the formation of the creature walk on without it. All three end with a respawn.
- `spawn_group_formation` (`dbscript/Formation`): the member with the lowest slot alive leads along `waypoint_path` (MovementType 2 = loop, 4 = there and back) and the others keep their place. After a fight a member goes back to where it walked.

### Ranged mode and creature casts

`RangedMode` follows `UnitAI::SetRangedMode`. The main spells are the casts with flag 256. Type 1 (full caster) goes to melee when its main spell lacks mana or is silenced, and back after the next one that works. Type 2 (proximity) also goes to melee when the victim is in reach, and back when the victim is 3 yards out of reach or rooted and more than twice the cost is left; from a rooted victim it first steps back. Type 3 never goes to melee. Type 4 behaves like type 2, as in this CMaNGOS version.

An untriggered EventAI cast checks silence, range and mana (`NpcCastCheck`). A creature without a mana bar casts for free: the database has 38 casters without `MinLevelMana`. Mana returns at 1% per second in a fight, 5 seconds after the last spell, and in full once the creature goes home.

Still different from CMaNGOS: an area spell lands on one target; `ManaCostPerlevel` is ignored (2 spells); cast flag 1024 (step back when the spell roots its victim) works through the check for a rooted victim, so only in types 2 and 4.

## Targets (action CAST param2)

| Id | Name |
|----|------|
| 0 | SELF |
| 1 | HOSTILE (top threat) |
| 2 | HOSTILE_SECOND_AGGRO |
| 3 | HOSTILE_LAST_AGGRO |
| 4 | HOSTILE_RANDOM |
| 5 | HOSTILE_RANDOM_NOT_TOP |
| 6 | ACTION_INVOKER |
| 7 | ACTION_INVOKER_OWNER |
| 8 | HOSTILE_RANDOM_PLAYER |
| 9 | HOSTILE_RANDOM_NOT_TOP_PLAYER |
| 10 | EVENT_SENDER |
| 11 | SPAWNER |
| 12 | EVENT_SPECIFIC |
| 13 | PLAYER_INVOKER |
| 14 | PLAYER_TAPPED |
| 15 | NONE (nullptr / self-only spells) |
| 16 | HOSTILE_RANDOM_MANA |
| 17 | NEAREST_AOE_TARGET |
| 18 | HOSTILE_FARTHEST_AWAY |

## Cast flags (action 11 param3, bits)

| Bit value | Name |
|----------:|------|
| 1 | INTERRUPT_PREVIOUS |
| 2 | TRIGGERED |
| 4 | FORCE_CAST |
| 8 | NO_MELEE_IF_OOM |
| 16 | FORCE_TARGET_SELF |
| 32 | AURA_NOT_PRESENT |
| 64 | IGNORE_UNSELECTABLE (deprecated) |
| 128 | SWITCH_CASTER_TARGET |
| 256 | MAIN_SPELL |
| 512 | PLAYER_ONLY |
| 1024 | DISTANCE_YOURSELF |
| 2048 | TARGET_CASTING |
| 4096 | ONLY_XYZ |

## Event flags (`event_flags`, bits)

| Bit value | Name |
|----------:|------|
| 1 | REPEATABLE |
| 2 | NORMAL (instance difficulty) |
| 4 | HEROIC |
| 32 | RANDOM_ACTION (pick one of the 3 actions) |
| 128 | DEBUG_ONLY |
| 256 | RANGED_MODE_ONLY |
| 512 | MELEE_MODE_ONLY |
| 1024 | COMBAT_ACTION (timer resets only if action 1 CAST succeeds) |

Without `REPEATABLE`, a timer/HP event fires once until evade/respawn. AGGRO/DEATH/SPAWNED/EVADE/REACHED_HOME never repeat.

## Source

- `mangos-tbc/doc/EventAI.txt`
- `mangos-tbc/src/game/AI/EventAI/CreatureEventAI.h`
- `mangos-tbc/sql/base/mangos.sql` (`creature_ai_scripts`)
