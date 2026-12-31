# Architecture Decision Records (ADR)

Nygard-style records of decisions that change package topology, ownership of a
behavior family, collaborator injection shape, or JaCoCo / ratchet policy for
`tbc-server`.

| ID | Title | Status |
|---|---|---|
| [ADR-0001](0001-record-architecture-decisions.md) | Record architecture decisions here | Accepted |
| [ADR-0002](0002-kill-rewards-in-world-package.md) | Kill/XP rewards in `world.KillRewardService` | Accepted |
| [ADR-0003](0003-sql-behind-a-data-layer.md) | Only the data layer knows SQL | Accepted |
| [ADR-0004](0004-one-reader-for-spell-template.md) | One class reads `spell_template` | Accepted |
| [ADR-0005](0005-own-tables-in-numbered-sql-files.md) | Tables of our own come from numbered SQL files | Accepted |
| [ADR-0006](0006-failed-query-stops-the-server.md) | A failed query for game content stops the server | Accepted |
| [ADR-0007](0007-own-data-model.md) | A data model of our own instead of the CMaNGOS schema | Accepted, game data built |
| [ADR-0008](0008-keep-mysql.md) | Keep MySQL | Accepted |
| [ADR-0009](0009-separate-content-from-game-data.md) | Separate the game content from the game data | Accepted, game data built |
| [ADR-0010](0010-build-content-in-layers.md) | Build the content in layers | Accepted, not built |
| [ADR-0011](0011-no-null-columns.md) | No NULL columns, a table for what can be absent | Accepted |
| [ADR-0012](0012-one-owner-and-one-place-per-item.md) | An item has one owner and one place | Accepted |
| [ADR-0013](0013-delete-a-character-by-cascade.md) | Delete a character by cascade | Accepted |
| [ADR-0014](0014-money-without-a-receiver-lapses.md) | Money without a receiver leaves the game | Accepted |
| [ADR-0015](0015-spell-model-of-our-own.md) | The spell model is ours, not a copy of the table | Accepted |
| [ADR-0016](0016-convert-the-content-by-subject.md) | Convert the content one subject at a time | Accepted, loot is built |

## When to write an ADR

- Package ownership moves (e.g. kill/XP rewards leave `World`)
- A new collaborator pattern appears (not a mechanical mirror of an existing one)
- JaCoCo include rules or ratchet *policy* changes (raising is never allowed)

Skip ADRs for mechanical copies of an established pattern (`QuestHandler` →
`CombatHandler`) — those stay in the refactoring plan and ratchet diffs.

## Template

```markdown
# ADR-NNNN: Title

- Status: Proposed | Accepted | Superseded by ADR-XXXX
- Date: YYYY-MM-DD

## Context
## Decision
## Consequences
```

Related process rules live in [../edr/](../edr/). Package map:
[../architecture.md](../architecture.md).
