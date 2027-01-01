# Development history

How this server was built, from the first commit on 2 September 2026 up to 1 January 2027 (`53f312dd`).

The phases, counts and examples come from the commit history. The choice to continue with Claude, and the reason for it, are
the owner's. Where this page interprets the history, it says so.

## In short

| Phase | Period | Commits | Tool | What it was about |
|---|---|---:|---|---|
| 1. Breadth | 2 – 12 Sep | 489 | Cursor | Every slice of the spec, one packet or effect at a time |
| 2. First play | 23 – 30 Sep | 137 | Cursor | Repairs to what a player sees |
| 3. Catalog and own features | 1 – 13 Oct | 393 | Cursor | Auras, the Hero class, companions, the quest editor |
| 4. Structure | 29 – 30 Oct | 113 | Cursor | Splitting large classes without changing behavior |
| 5. Play and repair | 1 Nov – 20 Dec | 115 | Cursor | Movement, bags, gathering, cooking, companions |
| 6. Handover | 21 – 22 Dec | 14 | Claude | Companion faults, spawns, speed of the world step |
| 7. Depth, proven in the client | 23 Dec – 1 Jan | 470 | Claude | Spells, dungeons, companions, client tests, own data model |

Nearly three quarters of all commits date from the Cursor period (1,247 of 1,731). A commit count says how the work was cut up, not how
much was built: in phases 1 and 3 a single aura or opcode was often a commit of its own.

| Measured at | Main Java files | Test Java files | `@Test` methods | Gherkin scenarios |
|---|---:|---:|---:|---:|
| 2 Sep, first commit | 60 | 26 | 69 | 33 |
| 12 Sep, end of phase 1 | 153 | 251 | 1,334 | 91 |
| 13 Oct, end of phase 3 | 342 | 642 | 3,463 | 92 |
| 20 Dec, end of the Cursor period | 500 | 734 | 4,021 | 98 |
| 1 Jan | 1,099 | 1,049 | 6,324 | 736 |

`@Test` includes `@ParameterizedTest`. Most of the scenarios added after 20 December describe tests in the real client; the
others run with a simulated one.

## The approach

The method stayed the same in outline: the spec says what has to be built, CMaNGOS says when and in which order the server
decides, a failing test comes first, and the full suite is green before a commit
([rebuild method](../spec/07-rebuild/rebuild-method.md)). What changed is the definition of proof.

| Period | Proof that something works | What it missed |
|---|---|---|
| September | The suite decodes the packet that the client would receive | Whether the client shows it, and whether the spell does anything |
| October | The same, plus architecture tests and full branch coverage on the core classes | The same |
| November – 20 December | The same, plus faults the owner found while playing | Everything that nobody happened to play |
| From 23 December | The same, plus scripted tests in the real 8606 client with a recorded result | What has no script yet, and what only a person can judge |

Reading the CMaNGOS source is part of the method. The project therefore does not measure how well AI builds from a written
spec alone.

## Phase by phase

### 1. Breadth (2 – 12 September)

The first commit (`4ccddfc9`) held login, characters, entering the world, combat, spells and content up to slice 8. A real
client entered the world the same day. One day later slices 10 to 34 were in place (`e119123d`), with the note that the
handlers from slice 14 on "remain stubs".

Filling those stubs set the rhythm of this phase: 450 of the 489 commits are a `feat`, 17 a `fix`. On 9 September a
[gap inventory](../spec/07-rebuild/gap-inventory.md) named the slices that were hollow (`6b56c520`): a mage without mana, a
rogue without energy, health that never came back.

### 2. First play (23 – 30 September)

Playing in the starting zones turned up faults that the suite had not: corpses that stayed, ghosts sent to the wrong
graveyard, buying and selling that did not complete (`da229318`, `69568441`). Fixes now equalled new features, 62 to 64.

### 3. Catalog and own features (1 – 13 October)

Two lines ran side by side. One was the catalog of aura types, one per commit. The other was the first work that goes beyond a
TBC server: the classless Hero (`ffcef00e`), the quest editor with its map (`a3229ff0`), and companions, which are offline
alts that fight along (`b0826e77`). On 7 October the package boundaries were written down and guarded by tests (`3380016f`).

### 4. Structure (29 – 30 October)

The owner started the refactoring, after inspecting the code. It became two days of nothing else: 107 of 113 commits move
code out of `SpellEngine`, `ObjectMgr`, `World` and `WorldSession` without changing behavior. `SpellEngine` went from 3,414
to 2,642 lines. Decision records started here
([ADR](adr/README.md), [EDR](edr/README.md)).

### 5. Play and repair (1 November – 20 December)

The pace dropped and the direction turned: 85 fixes against 26 features. Creatures and companions stopped walking and casting
through walls, items landed in bags, and herbs, ore, skins and cooking worked. New were **Play** on a companion
(`30b56ed8`), the neutral opposing faction (`f1b87b80`), and the spec inside this repository (`ffc54884`).

### 6. Handover (21 – 22 December)

Claude started on faults of companions: weapon skills that stayed at the maximum of level 1, a combat log that froze as soon
as a companion acted, and ignored cooldowns (`ea843ff3`). Spawns, spawn groups and the speed of the world step followed.

### 7. Depth, proven in the client (23 December – 1 January)

A review on 23 December compared the ledger with the code. On paper the server was nearly complete: every slice was at
`p0_junit` or higher and all 63 rows of the gap inventory were closed. In the code, Execute, Life Tap, Charge, Holy Shock
and more were cast without effect, and the database scripts knew two commands (`ecc8ec58`).

That set a new order of work: first make what exists do what it says, then build further. The main results:

- **Client tests.** A script starts the real client, plays, and records what the player sees (`d0998076`). A failed setup
  counts as inconclusive, never as a pass.
- **Dungeons** scripted for one player with companions: the Deadmines (`920c20ef`), Shadowfang Keep and the Scarlet
  Monastery. New bosses are written in Lua.
- **Companions** that work as an alternative to a party of people: roles, talents, gear, riding, raids.
- **Running it**: Docker Compose with the database included (`aa180efd`).
- **Structure**: `SpellEngine` went from 2,636 to 646 lines, and every large class says what it is for.
- **A data model of our own** for characters instead of the CMaNGOS tables (`656f62f6`, [ADR-0007](adr/0007-own-data-model.md)).

By 31 December the [test report](../spec/07-rebuild/client-e2e/testrapport.md) (in Dutch) held 638 test cases: 438 passed in
the client, 9 were undecided or waiting for a new test, and 191 had not been run. The defect list held 117 entries.

## Why the work continued with Claude

The project began as a test of how far Cursor could carry a complete rebuild. It carried it far: login to raids on the wire,
the tools, the Hero class and the companions all date from that period, and Claude built on that base.

In December the owner decided to continue with Claude, because of the higher quality of its work. The owner's reasons:

- Claude goes about the work more like a developer, and seems to reason from a broader perspective.
- Cursor often repeated the same mistakes.
- Cursor left messy code.

The history fits that judgement on these points:

- **Some subjects needed repair after repair** in the Cursor period. The damage of Seal of Righteousness took nine
  commits on 26 and 27 September (`43e27c07` to `a0b86bf4`). Walls and floors that creatures or companions went through came
  back in fixes from 30 October to 4 December (`f39d3339`, `11ea2aa1`, `97649b5f`, `2f6e5876`). That shows repeated work on
  one subject, not that each fix had the same cause.
- **Code piled up in a few classes.** The [refactoring plan](maintainability-refactoring-plan.md) of 7 October measured 5,768
  lines in `ObjectMgr` and 4,152 in `SpellEngine`. The Cursor period also made a start with splitting them.
- **Hollow features were found and filled.** Spells that were green in the suite and did nothing in the game were named and
  repaired.
- **Proof moved to what the player sees.** Until then, the real client was checked by hand.
- **Faults are on record.** Each has a number, a test case and, once repaired, the commit that did it.
- **Large classes became small ones** while features were still being added.

The history does not prove the judgement, for these reasons:

- The two did different work. Cursor started from nothing; Claude started with a working server, a spec and 4,000 tests.
- The method changed along with the tool. Client tests would have exposed hollow features in the earlier period too.
- Claude makes mistakes as well. The defect list covers faults from before and after the handover and does not say which is
  which.
- Tool and language model changed together. According to the owner, Cursor ran most of the time on its own model, and on
  Grok 4.6 and later Grok 4.7, which came with the takeover of Cursor by SpaceX. The commits do not record which model wrote
  what, so this compares two ways of working, not two models.

## How to read the commits

- All commits up to 22 December carry the owner's name, whatever tool was used. The handover date of 21 December comes from
  the project's conversations, not from the commits.
- From 23 to 27 December, 183 commits carry Claude as author, and some others name Claude in a trailer. Since 27 December the
  owner is the author of every commit again, by choice; the README states that the server is built with AI.
- The counts follow the author date and can be repeated:

```
git log --reverse --format='%h %ad %an %s' --date=short 53f312dd
```
