# Architecture Decision Records (ADR)

Nygard-style records of decisions that change package topology, ownership of a
behavior family, collaborator injection shape, or JaCoCo / ratchet policy for
`tbc-server`.

| ID | Title | Status |
|---|---|---|
| [ADR-0001](0001-record-architecture-decisions.md) | Record architecture decisions here | Accepted |
| [ADR-0002](0002-kill-rewards-in-world-package.md) | Kill/XP rewards in `world.KillRewardService` | Accepted |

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
