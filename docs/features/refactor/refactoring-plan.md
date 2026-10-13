# Server Refactoring Plan

**Status:** Active backlog (reconciled 2026-10-13). Behavior-preserving refactoring only — do not combine these cycles with new gameplay or protocol changes.

## Goal

Improve modularity, extensibility, and testability in `tbc-world` while preserving the 2.4.3/build 8606 wire contract and existing CMaNGOS-driven behavior. Keep changes small enough to characterize and validate independently. Prefer extracting cohesive responsibilities over reducing line counts for their own sake.

## Completed (historical)

Phases 0–4 and 5.1–5.3 of [maintainability-refactoring-plan.md](../../maintainability-refactoring-plan.md) are done in tree: `OpcodeTable` / `SessionGate` / `LaterOpcodes` removed, `WorldTicker` / `Broadcaster` / `ChannelRegistry` / `WorldConfig`, ObjectMgr seeds/loaders/`content/catalog`, `EffectTable` + seven effect families, `Content` facade (`QuestGiver`/`Gossip`/`Vendor`/`Banker`), CharacterStore `*Persist` split. Package boundaries: [architecture.md](../../architecture.md). Ratchets: `ArchitectureRulesTest`.

## Current State

Measured line counts 2026-10-13 (`Files.readAllLines` / ratchet measure):

| Class | Lines | Ratchet | Remaining concern |
|---|---:|---:|---|
| `WorldSession` | 1,742 | 1,742 | Logged-in opcode families still in switch (quest/gossip, combat, prefs, leftovers). |
| `World` | 1,661 | 1,678 | `tickCreatures` mixes corpse lifecycle with AI/motion/melee. |
| `ObjectMgr` | 2,064 | 2,067 | Public mutable collections; static catalogs and runtime registries share one owner. |
| `SpellEngine` | 3,685 | 3,685 | Damage/heal/aura/create/dummy still inline in `apply`; constructor hand-seeds spells. |
| `CharacterStore` | 1,301 | 1,320 | Duplicated character-enumeration SQL; mail/social still co-located. |

Observations only — lower ratchets after a verified extraction, never raise them.

## Refactoring Principles

- Preserve opcodes, payload bytes, ordering, state transitions, timing, and error behavior in a `refac/` cycle.
- Treat existing Slice/Gherkin/`WowClientDouble` behavior as the wire oracle. A suspected behavior bug belongs in a separate `fix/` cycle with a failing test first.
- Keep one family or one cohesive extraction per cycle. Do not replace a large class with a broad service locator or a single catch-all context object.
- Retain package boundaries and JaCoCo gates described in [architecture.md](../../architecture.md). New classes extracted from gated spell/content logic need same-module branch tests and corresponding coverage-rule updates in `tbc-world/pom.xml`.
- Follow the repository workflow in `AGENTS.md`: branch from `main`, run `mvn -f tbc-server/pom.xml test`, commit only after the full reactor passes, squash-merge locally, and never push.

## Prioritized Cycles (remaining)

### 1. Extract creature simulation from `World`

**Where:** `world/World.java` `tickCreatures`; new `world/CreatureLifecycle` then `world/CreatureTickService`.

**Characterization:** `WorldRespawnTest`, `WorldTickActiveGridTest`, Slice06P0 / combat Gherkin corpse-respawn; MotionMaster/EventAI domain tests.

**Coverage gate:** none new (not JaCoCo-gated); lower `WORLD_MAX_LINES`.

**Change:** (1a) corpse expiry / respawn / object recreate; (1b) alive path (AI, evade, motion, melee, OOC LoS). Keep map traversal and ticker step order in `World`/`WorldTicker`.

### 2. Complete spell effect dispatch and separate spell definitions

**Where:** `spell/SpellEngine.java` `apply`; `spell/effects/EffectTable.java`; new `CombatEffects` then seed/`SpellCatalog`. Existing: `SpellTemplateLoader`, `SpellProfessionSeed`.

**Characterization:** `EffectTableTest`, spell/aura domain JUnit, Slice combat/spell Gherkin.

**Coverage gate:** JaCoCo BRANCH 1.00 on `SpellEngine` and `spell/effects/*`; lower `SPELL_ENGINE_MAX_LINES`.

**Change:** (2a) damage/heal into `CombatEffects`; later aura/create/dummy; (2b) constructor hand-seeds → catalog/seed. Do not combine with cast-lifecycle extraction.

### 3. Encapsulate `ObjectMgr` data and separate runtime state

**Where:** `content/ObjectMgr.java`, `*Loader`/`*Seed`, `content/catalog/*`, consumers.

**Characterization:** loader/catalog tests; registry operation tests; keep `RAW_CATALOG_MAP_READS_MAX = 0`.

**Coverage gate:** lower `OBJECT_MGR_MAX_LINES`.

**Change:** extract one runtime registry family (auctions or guilds/petitions); named query/mutate APIs; loaders → read-only catalogs without `ObjectMgr` nested types in interfaces.

### 4. Finish moving logged-in opcode families out of `WorldSession`

**Where:** `session/WorldSession.java` `handleLoggedIn`; `session/OpcodeTable.java`; new `QuestHandler` first.

**Characterization:** `OpcodeTableTest.EXPECTED`; SessionGate tests; Slice08 / `slice08_content.feature`.

**Coverage gate:** lower `WORLD_SESSION_MAX_LINES` and `WORLD_SESSION_MAX_CASE_LABELS`.

**Change:** register gossip + questgiver + questlog-remove via `OpcodeTable`; keep auth/char/login/logout/move/ping in session.

### 5. Clarify `CharacterStore` persistence and in-memory ownership

**Where:** `persist/CharacterStore.java`, `*Persist`, persist tests.

**Characterization:** enumeration fallback/error path test before move; H2 round-trip / CharacterStore tests.

**Coverage gate:** lower `CHARACTER_STORE_MAX_LINES`.

**Change:** extract repeated character-enumeration SQL; preserve exception/retry; keep save/load orchestration and `chars == null` in-memory mode.

### 6. Narrow feature dependencies on `World`

**Where:** `World` construction/public fields; handlers that reach through unrelated `World` collaborators.

**Characterization:** `World.inMemory()` harness; startup ordering unchanged.

**Coverage gate:** lower `WORLD_MAX_LINES` / `WORLD_MAX_SESSION_REFS` if applicable.

**Change:** pass narrow collaborators; optional bootstrap extract only if it simplifies tests. No `WorldServices` bag. Last after cycles 1–5.

## Validation Gate Per Cycle

1. Identify the observable behavior and the existing tests that characterize it before moving code.
2. Make one cohesive move with no wire or gameplay change. No `@VisibleForTesting`, test-only getters, new opcodes, or new ids.
3. Narrow tests first, then `mvn -f tbc-server/pom.xml test`.
4. Lower, never raise, the matching architecture ratchet after measuring.
5. Commit and squash-merge only after the full gate is green; never push.

## Out of Scope

No new gameplay, protocol changes, broad `Player` decomposition (maintainability 5.4 deferred), unrelated test cleanup, `mangos-tbc/`, or excluded data/client assets.
