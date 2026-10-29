# ADR-0002: Kill/XP/loot rewards stay in `world/` (KillRewardService)

- Status: Accepted
- Date: 2026-10-29

## Context

`World.onCreatureKilled` / `rewardKill` / group and companion XP share sit on the composition
root after creature-tick extraction. Putting them in `combat/` would couple threat/melee math
to quest credit, AV end, DB scripts, and companion XP. Putting them behind a generic
`WorldServices` bag was already rejected by the refactoring plan.

## Decision

Extract kill-aftermath orchestration into `world.KillRewardService`, constructed and owned by
`World`. It may call `World.map`, `playerByGuid`, `combat`, `content`, `companions`, `spells`,
and `av` through the `World` reference (same as `CreatureLifecycle`). Do **not** move this
family into `combat/` until threat and rewards share a single domain owner with no ticker
side effects; do **not** introduce a service-locator bag.

## Consequences

- `WORLD_MAX_LINES` lowers when kill/XP helpers leave `World.java`.
- Public entry points `World.onCreatureKilled` / `onCreatureKilledBySpell` remain for callers
  (SpellEngine kill path, melee) and delegate to the service.
- Future ADR if rewards move under `combat/` or a dedicated `rewards` package.
