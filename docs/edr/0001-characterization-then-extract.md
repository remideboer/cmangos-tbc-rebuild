# EDR-0001: Characterization then Fowler Extract Class; lower-only ratchets

- Status: Accepted
- Date: 2026-10-29

## Context

Refactoring large composition roots (`World`, `WorldSession`, `SpellEngine`,
`ObjectMgr`) without changing wire bytes is the active backlog in
[`features/refactor/refactoring-plan.md`](../features/refactor/refactoring-plan.md).
Dave Farley's characterization tests lock observable behavior before a structural
change; Martin Fowler's Extract Class / Move Method then move one cohesive
family. Architecture ratchets in `ArchitectureRulesTest` are lower-only.

## Decision

1. **Prefer rebuild** when a hollow non-PvP player-visible `TP-*` / Milestone gap
   exists; otherwise enter the refactor track.
2. **Feature cycles:** failing public-contract test first (Gherkin / domain JUnit),
   then minimum green (workspace TDD/BDD rules).
3. **Refactor cycles:** add or extend a characterization test that pins the public
   or wire contract *before* moving code; then Extract Class / Move Method; no
   new opcodes, ids, or `@VisibleForTesting` leaks.
4. **Prove** with the full reactor `mvn -f tbc-server/pom.xml test` (JaCoCo on).
5. **Lower** matching ratchets to the new measured size; never raise them.
6. **ADR** only for material ownership or policy changes; skip for mechanical
   mirrors of an established handler/effect/registry pattern.

## Consequences

- Refactors stay oracle-neutral and reviewable as one family per cycle.
- Agents have a single process authority for “tests before move.”
- Soft session cycle caps may be waived by explicit user mandate; stop only on
  user stop or `blocked` criteria (lab / DataDir / untestable).
