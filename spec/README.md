# CMaNGOS TBC Rebuild Specification

Language-agnostic specification for reimplementing a **World of Warcraft: The Burning Crusade** private server that stays **binary-compatible with the official 2.4.3 client (build 8606)**.

The reference implementation is [CMaNGOS TBC](../../mangos-tbc) (`mangosd` + `realmd`) plus world content from [tbc-db](../../tbc-db). Rebuild method: **spec-gated, CMaNGOS-driven** — [07-rebuild/rebuild-method.md](07-rebuild/rebuild-method.md). Spec names the 8606 client contract and slice gates. CMaNGOS is the worked control flow. Java is a modular reimplementation, not a C++ file dump.

**Target rebuild language:** Java 21 in [`tbc-server/`](../) (auth + world). This spec lives in that repo. Sketch: [07-rebuild/java-module-sketch.md](07-rebuild/java-module-sketch.md).

## How to use this spec

1. Read [00-overview/vision.md](00-overview/vision.md) and [00-overview/constraints.md](00-overview/constraints.md).
2. Learn the system with C4 diagrams in [01-architecture/](01-architecture/).
3. Implement vertical slices in the order given in [07-rebuild/implementation-order.md](07-rebuild/implementation-order.md). How: [07-rebuild/rebuild-method.md](07-rebuild/rebuild-method.md). A slice is done only when its P0 cases in [07-rebuild/test-cases.yaml](07-rebuild/test-cases.yaml) pass **and** a player would see that slice’s Milestone and Build; see [07-rebuild/test-plan.md](07-rebuild/test-plan.md).
4. For each slice, open the matching domain file in [05-domain/](05-domain/), the 8606 mapping in [03-protocol/](03-protocol/), **and** the CMaNGOS handler for that behavior.
5. When a packet or table is not fully specified here, follow the **source reference** back to CMaNGOS. `spec_status: deep` is the wire layout; C++ is still *when* that packet is sent.

An AI given `spec/` plus `mangos-tbc/` (read-only) plus `tbc-db` plus extracted client data (`dbc/`, `maps/`) implements **auth + world** one slice at a time: CMaNGOS control flow, packet-file wire, Java modules, BDD first. Do not invent opcodes. C++ is **not** required for Vision-Out systems (playerbots, Warden, SOAP/RA, AH-bot internals, extractors) — those stay Out (`TP-NEG-*`). `opcodes.yaml` `catalog` remains for unused / Warden / `Handle_Deprecated` GM-debug cheats.

## Document map

| Folder | Contents |
|--------|----------|
| [00-overview/](00-overview/) | Vision, glossary, constraints, source map |
| [01-architecture/](01-architecture/) | C4 L1–L3, threads, lifecycle, deployment |
| [02-requirements/](02-requirements/) | Functional/NFR, actors, user stories, traceability |
| [03-protocol/](03-protocol/) | SRP6, framing, AuthCrypt, opcode catalog, packets, update fields, DBC/enums |
| [04-persistence/](04-persistence/) | Four databases, schema catalog, core tables |
| [05-domain/](05-domain/) | Entities, world loop, maps, player persistence, spells, combat, social, scripts |
| [06-uml/](06-uml/) | Class, sequence, and state diagrams |
| [07-rebuild/](07-rebuild/) | Implementation order, [rebuild method](07-rebuild/rebuild-method.md), Java sketch, [test plan](07-rebuild/test-plan.md), [test cases](07-rebuild/test-cases.yaml), [acceptance P0 index](07-rebuild/acceptance-tests.md), reuse |

## Domain file template

Every file in `05-domain/` uses the same structure:

1. Purpose and actors
2. Invariants
3. Domain types and state
4. Algorithms / tick responsibilities
5. Persistence reads/writes
6. **8606 mapping** (opcodes, update fields, timing)
7. Acceptance criteria
8. Source references

## Scope of v1

**In:** auth, world loop, 8606 protocol, four-DB persistence, maps/grids/visibility, entities, combat/spells, quests, loot, inventory, mail, auction house, guilds/groups, battlegrounds/arenas, outdoor PvP, GM commands, ScriptDevAI fight algorithms (`spec/05-domain/scripts/`), class spell scripts.

**Out (catalogued, not specified):** playerbots, AH-bot internals, Warden, SOAP/RA, extractors, rewriting `tbc-db` rows, Calendar (not in 8606), player vehicles (not TBC).

## Version pin

| Item | Value |
|------|--------|
| Client | WoW TBC 2.4.3, build **8606** |
| Reference core | CMaNGOS TBC 0.18 |
| Max player level | 70 (`MAX_LEVEL_TBC`) |
| Expansion id on wire | `0` classic, `1` TBC |
| Default ports | realmd **3724**, mangosd **8085** |
| World tick | ~**50 ms** (`WORLD_SLEEP_CONST`) |
| Opcode space | `NUM_MSG_TYPES = 0x424` (1060) |
