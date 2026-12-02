# Rebuild method — spec-gated, CMaNGOS-driven

Slice order stays [implementation-order.md](implementation-order.md). This page is **how** to fill a slice: not spec-only Java, not a C++ file dump.

The rebuild is **spec-gated** and **CMaNGOS-driven**. Spec names what a player must see and forbids invented opcodes. `mangos-tbc/` is the worked control flow for that behavior. Java stays modular ([java-module-sketch.md](java-module-sketch.md)). Tests stay BDD/TDD ([test-plan.md](test-plan.md)).

```mermaid
flowchart LR
  mile[Slice Milestone and Build]
  cpp[CMaNGOS handler]
  red[Failing TP or JUnit]
  java[Minimum Java module]
  ref[Refactor on green]
  mile --> cpp --> red --> java --> ref
```

## Roles

| Layer | Use this |
|---|---|
| **What to build now** | Slice **Milestone** + **Build** in [implementation-order.md](implementation-order.md) |
| **When / how the game decides** | CMaNGOS handler for that behavior (control flow, SQL columns, AI permit, evade HOME, loot fill). `mangos-tbc/` is **read-only**. |
| **What the 8606 client sees** | Packet file: opcode, little-endian fields, packed vs raw GUID. YAML `TP-*` **names** the check; append if the milestone is thinner than C++ |
| **How Java is shaped** | [java-module-sketch.md](java-module-sketch.md) + ISO 25010. Port **logic**, not `Unit.cpp` file shape |

`spec_status: deep` means the **packet layout** is in spec. It does **not** mean “skip C++.” Still open the listed handler (packet Source, or domain) for *when* that packet is sent.

`spec_status: catalog` means there is no packet file yet — implement from the listed C++ handler. Still do not invent opcodes.

## Per-behavior loop

One `TP-*` (or one domain method) per cycle. Do not batch a slice then test.

1. Read this slice’s **Milestone** and **Build**. Continue-rebuild: fill the **lowest hollow non-PvP/BG** Milestone/Build before a new later-slice feature (PvP/Battlegrounds are last — [implementation-order.md](implementation-order.md) Priority).
2. Open the **CMaNGOS** function for that behavior (packet file Source, opcode catalog handler, or domain file Source).
3. Open the **packet file** and any cited SQL `expect` row. Copy ids from spec / tbc-db. Never invent opcodes, spell ids, or world-state ids.
4. **RED** — Gherkin `@tp-slNN-00N` + `WowClientDouble` for S2C the 8606 client uses; JUnit on a domain type’s public API. Decode CMaNGOS-emitted layouts from the packet file. Do not assert a Java field the stub just set.
5. **GREEN** — minimum Java in the right module (`Relations` / `Combat` / `ObjectMgr` / `MotionMaster` / `SpellEngine` / `CharacterStore` — not a growing `WorldSession` god file).
6. **REFACTOR** on green. Re-run `mvn -f tbc-server/pom.xml test` plus `TP-INV-*` after protocol/login changes.

## When spec and C++ disagree

1. Spec already names a better **8606** option → keep spec (same-map teleport is `MSG_MOVE_TELEPORT_ACK`, not `SMSG_NEW_WORLD`).
2. CMaNGOS documents a workaround in-tree → keep it (`SPLINE_FLAG_RUNMODE` on walk splines).
3. Spec is silent and C++ is the 8606 client behavior → **port C++**. A sentence in the packet/domain file may follow; docs do not block the port.
4. Spec would invent a parallel protocol → **do not** implement it.

`blocked` means the opcode, spell id, or world-state id is missing from **both** spec and C++. Thin YAML is not `blocked` — append a `TP-*` and read C++.

## Do not open C++ for (until that slice / Vision-Out)

vmaps LOS, mmaps PathFinder, reputation ranks / at-war, stealth alert, `CheckForHelp` / `CallForHelp`, full `CombatManager` PvP 5s timer, pets/totems/ScriptDevAI bosses (slices 18 / 30), Warden, playerbots, SOAP/RA, AH-bot. See `TP-NEG-*` and [vision.md](../00-overview/vision.md).

## Do not

- Port CMaNGOS wholesale into Java god files.
- Mark a slice `done` / `p0_client` from JUnit alone (from slice 4: real 8606 click).
- Skip BDD because C++ was copied. Without Gherkin, a port is untested Java that looks like C++.
- Edit `mangos-tbc/`, `tbc-db/`, or client assets.
