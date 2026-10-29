# ADR-0001: Record architecture decisions here

- Status: Accepted
- Date: 2026-10-29

## Context

`tbc-world` is mid-rebuild under a CMaNGOS-driven, spec-gated method. Package
boundaries and lower-only line ratchets already live in
[`architecture.md`](../architecture.md) and `ArchitectureRulesTest`, but
material ownership changes were not captured as durable decision records.
Refactor cycles and future agents need a stable place to find *why* a behavior
family lives in one package rather than another.

## Decision

Use lightweight Architecture Decision Records under `docs/adr/` (Nygard format:
Context / Decision / Consequences). Index them in this folder's README and link
from `architecture.md`. Write an ADR when package ownership, collaborator
shape, or coverage-policy changes; skip mechanical mirrors of existing patterns.

## Consequences

- Important topology decisions are reviewable without reading git archaeology.
- Process/test cycle rules stay in `docs/edr/` so ADRs stay architecture-focused.
- Existing deferred notes (e.g. Player split 5.4) remain in `architecture.md`
  until an ADR supersedes them.
