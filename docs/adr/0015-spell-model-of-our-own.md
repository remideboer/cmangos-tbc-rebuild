# ADR-0015: The spell model is ours, not a copy of the table

- Status: Accepted
- Date: 2026-12-30

## Context

The CMaNGOS schema is where the data comes from, not a design to keep, and the owner wants to be able to change it.
With one reader ([ADR-0004](0004-one-reader-for-spell-template.md)) the rules no longer see the table, but they would
still follow its layout if the reader handed out the same columns.

## Decision

`SpellTemplate` is a record in the words of the game, with a list of effects instead of `Effect1`, `Effect2`,
`Effect3`. It does not follow the layout of the table.

## Not chosen

- **A record that mirrors the table.** Less work, but a new schema would then change the rules as well.
- **A new schema at the same time.** Two changes at once cannot be compared.

## Consequences

- Another schema or another database changes the reader, not the rules.
- A column that a rule newly needs means a change in the reader and in the record as well.
