# tbc-server architecture

Package boundaries and dependency direction for the Java 8606 rebuild. Enforced by
`tbc-world/src/test/java/org/tbc/world/ArchitectureRulesTest.java` (hard rules + ratchets) and the
JaCoCo branch gate in `tbc-world/pom.xml`. Refactoring history: `maintainability-refactoring-plan.md`.
Active remaining cycles: `docs/features/refactor/refactoring-plan.md`.
Architecture decisions: [`docs/adr/`](adr/). Engineering (process/test) decisions: [`docs/edr/`](edr/).

## Modules (Maven reactor)

| Module | Role | May depend on |
|---|---|---|
| `tbc-common` | `WowBuffer`, `DbPool`, `Conf`, crypto | — |
| `tbc-auth` | realmd (3724): `AuthSession` (SRP6, realm list), `AccountStore` (all SQL, writes `account.sessionkey`) | `tbc-common` |
| `tbc-world` | worldd (8085): everything below | `tbc-common` |
| `tbc-content` | YAML quest/spell deltas → SQL / DBC patches | `tbc-common` |
| `tbc-admin`, `tbc-editor`, `tbc-launcher` | operator tools over the same catalogs and stores | `tbc-world`, `tbc-common` |
| `tbc-tests` | `WowClientDouble`, `clientpath/` (`ClientPathRunner`), Gherkin glue, `Slice*P0Test` | all of the above (test scope) |

Auth and world are two processes; the only handoff is `account.sessionkey` in MySQL.

## `tbc-world` packages

```
net.wow8606  ──► session ──► world ──► {content, spell, combat, entity, map, pvp, loot, ai, companion}
                                 │
                                 └──► persist ──► entity
```

Arrows point from the depender to the dependency. The domain row must not depend back on
`session`; the ratchet `DOMAIN_SESSION_DEPENDENCIES_MAX` counts the remaining legacy lines
(seeds that reference handler constants, `Gossip` → `TrainerHandler`/`TaxiHandler`/`AuctionHandler`).

| Package | Owns | Notes |
|---|---|---|
| `net.wow8606` | Netty transport, header crypto, `Opcodes`, `UpdateBuilder`/`UpdateFields` | only place `io.netty` is imported (plus `WorldMain`) |
| `session` | `WorldSession` (auth, login, logout, ping, seen objects), `PlayerTick` (what a player needs every step), `SessionGate` (status routing), `OpcodeTable` + one `*Handler` per opcode family, `LoginBurst`, `PacketSink` | handlers are static `PacketOperation`s registered in `OpcodeTable.loggedIn()`; `WorldSession.handle(world, opcode, payload)` is frozen for `WowClientDouble` |
| `world` | `World` composition root, `Maps` (every loaded map and who is on it), `Accounts`, `Teleports`, `CreatureSight` (what clients see of a creature that dies or returns), `WorldConfig` (record), `WorldTicker` (ordered tick steps), `Broadcaster` (`toPlayer`, `nearby`, `nearbyAndSelf`), `ChannelRegistry`, `WorldTimers`, `CreatureLifecycle` / `CreatureTickService`, `KillRewardService` (ADR-0002) | `World.inMemory()` is the test harness entry |
| `content` | `ObjectMgr` (templates, relations, spawns) + `*Seed` (in-memory defaults) + `*Loader` (one SQL table each) + `SqlText`; `catalog/` read interfaces; `Content` facade over `QuestGiver`, `Gossip`, `Vendor`, `Banker` | consumers read through `catalog/*Catalog`; spawn mutation only via `addSpawnIfMissing` / `moveSpawn` (`RAW_CATALOG_MAP_READS_MAX = 0`) |
| `gamedata` | What the rules read from the world database, as records in the words of the game: `SpellTemplate`, `SpellTables`, `CreatureTables`, together `GameData` | read once at the start; `SpellTemplateReader` is the only reader of `spell_template` (ADR-0004); no layout of a table leaves this package (ADR-0015); `Loot` and `Items` each have a reader for the content database and one for that of CMaNGOS (ADR-0016) |
| `spell` | `SpellEngine` (the course of a cast), `SpellCatalog` (what every spell is), `AuraLanding` / `PeriodicAuraTicks` / `AuraRemoval` (the life of an aura), `SpellCastTargets`, `effects/` (`EffectTable` → `<Family>Effects`) | each effect family does its own work and gets the `SpellEngine` handed; direct hits and heals are in `DirectDamage` and `DirectHeal`; `SMSG_CAST_RESULT = 0x130` |
| `combat` | `Combat`, `MeleeReach`, `MeleeTable`, threat | formulas from `docs/tbc-game-mechanics.md` |
| `entity` | `Unit` with one class per subject that auras change (`Speeds`, `Shields`, `Immunities`, `HitChances`, `DamageDone`, `DamageTaken`, ...), `Player` with one per subject (`Skills`, `Experience`, `Rest`, `Recovery`, `WeaponPower`, `Duel`, `Charms`, ...), `Creature`, `GameObject`, `Item`, `Guid`, update-field storage | no SQL, no packets |
| `persist` | `CharacterStore` (orchestrates `save`/`load`/`clearOnline`), `PlayerPersist` (snapshot copy), `InventoryPersist`, `QuestStatusPersist`, `AuraPersist`, `SpellPersist` (one table family each) | all that the game writes; `load` returns a new `Player`; null `DbPool` = in-memory |
| `map`, `vmap`, `mmap` | `GameMap`, grids, visibility, graveyards, LoS / pathing | |
| `instance` | `Instances` (binds, reset, entrances), `InstanceScript` + one class per dungeon, the Java boss AIs; new bosses are Lua | a dungeon script reaches the client through `CreatureCasts` and `Doors`; rules in `spec/05-domain/scripts/` |
| `routine` | WorldSim routines of humanoid NPCs: a guard post where two guards relieve each other | data in `content/worldsim/posts`; asks `MotionMaster` for ordinary walks; off by default |
| `ecology` | WorldSim habitats: shared recovery instead of a respawn timer per creature | rules in `HabitatPopulation` (no world), data in `content/worldsim`, SQL in `persist/HabitatPersist`; off by default |
| `scripting` | NPC scripts from `content/bosses` (always) and `content/scripts` (`Scripts.Enable`): `ScriptHost` (load, reload, faults), `NpcApi` (all that a script can do), `ScriptTimers`; `scripting/lua` holds the engine | only `scripting/lua` imports `org.luava`; events come from `ai/NpcEvents` |
| `pvp`, `loot`, `ai`, `companion`, `classless`, `profession`, `gm`, `script`, `events` | feature domains | reached from handlers via `World` |

## Rules that tests enforce

- No `org.tbc.bdd` import in production; `io.netty` only in `net/` and `WorldMain`.
- Ratchets (lower only): `WorldSession` lines / `case Opcodes.` labels, `World` lines / `.session`
  refs, `ObjectMgr`, `SpellEngine`, `Content`, `CharacterStore` lines, domain → session lines,
  raw catalog map reads. Current values are the constants at the top of `ArchitectureRulesTest`.
- Sizes count code lines only, without blank and comment lines, so documentation never trips a ratchet.
- SQL stands in `persist`, `gamedata` and the `content/*Loader` classes. `SQL_STILL_OUTSIDE` names the classes that still
  break this; a name may leave the list, none may be added (ADR-0003).
- No production class of more than 100 code lines without a header (`LARGE_CLASSES_WITHOUT_HEADER_MAX`).
- JaCoCo `BRANCH` 1.00 on `PlayerPersist`, `Combat`, `CombatPackets`, `MeleeReach`, `CorpseLoot`, `MeleeTable`,
  `SpellEngine`, `SpellCastTargets`, `spell/effects/*`, `DirectDamage`, `DirectHeal`, `SpellCatalog`, `SpellInfo`,
  `AuraLanding`, `EatDrink`, `Content`, `QuestGiver` and the classes it holds, `Gossip`,
  `Vendor`, `Banker`.
  A new branch in a gated class needs a same-module JUnit for every outcome.

## Class headers

A production class starts with Javadoc that says what an IDE cannot show: its role, when it changes, and the few classes it
works with. Not needed where the name says it all, nor in tests.

```java
/**
 * One copy of a map: the continent, or one instance of a dungeon. Knows who and what is on it, and who is near whom.
 *
 * <p>Changes when: the way presence or proximity on a map is tracked changes.
 * <p>Works with: {@link CellIndex} (finds neighbours by cell), {@code World} (creates one per map and instance).
 */
```

A class with more than one reason to change says so, and goes on [split-candidates.md](split-candidates.md). The context of a
package is in its `package-info.java`. Full rule: `.cursor/rules/class-docs.mdc` in the workspace.

## Where new code goes

| You are adding… | Put it in | Register / gate |
|---|---|---|
| a C2S opcode | the matching `session/<Family>Handler` | `OpcodeTable.loggedIn()`; Gherkin + `WowClientDouble` |
| a known 8606 client S2C→C2S handshake | `tbc-tests` `client-paths/*.path` + `ClientPathRunner` | see `docs/client-path-tests.md` (Ghidra exports; not `p0_client`) |
| a spell effect | `spell/effects/<Family>Effects` | `EffectTable.standard()`; JaCoCo gated |
| NPC dialog / vendor / quest behavior | `content/Gossip`, `Vendor`, `QuestGiver` (`QuestObjectives`, `QuestTurnIn`, ...), `Banker` | keep `Content` a facade (`CONTENT_MAX_LINES`) |
| a table or column of our own | the next numbered file in `tbc-world/src/main/resources/db/<database>`, listed in `persist/OwnTables` | never edit a file that was released; one `ADD COLUMN` per statement (ADR-0005) |
| a persisted table | `persist/<Table>Persist` static `write`/`load(Connection, Player)` | call from `CharacterSavePersist`/`CharacterLoadSession`; a key to `player_character` with `ON DELETE CASCADE`, no `NULL` ([game-database.md](game-database.md)); H2 round-trip test |
| something about a spell from the world database | `gamedata/SpellTemplate`, filled by `SpellTemplateReader` | a rule takes it in `load(SpellTemplates)`; compare all spells on a full TBC-DB |
| a column or table that a world database may lack | `gamedata/ChosenAbsence`, with what the server does instead | any other failed query stops the start (ADR-0006) |
| a template catalog read | a `content/catalog` interface method on `ObjectMgr` | never `mgr.items.get(...)` from a handler |
| something that happens to an NPC | a method on `ai/NpcEvents`, called from the world | never call `c.eventAi.on...` from outside `ai` |
| a function for NPC scripts | `scripting/NpcApi` | `docs/features/lua-scripts.md`; `NpcLuaScriptTest`, `BossLuaScriptTest` |
| a new boss | a file in `content/bosses/<dungeon>` | not a new Java `UnitAI`; existing bosses stay Java |
| a tick step | `WorldTicker` | `WorldTickerTest` pins the order |
| config | `WorldConfig` record (`fromConf`, `inMemory`) | |

Deferred (plan 5.4): `PlayerQuestLog` was not split out — quest-log arrays on
`Player` have ~130 production and ~320 test references, so the move is not a small, oracle-neutral
diff. Revisit only with a dedicated plan.
