# ADR-0004: One class reads `spell_template`

- Status: Accepted
- Date: 2026-12-30

## Context

In `tbc-world` 44 classes read `spell_template`, with 58 queries. A column name such as `AttributesEx` is spread over
13 classes in `spell`. [ADR-0003](0003-sql-behind-a-data-layer.md) takes SQL out of the rules, but would still allow a
reader per subject, each with its own query on the same table.

## Decision

`SpellTemplateReader` is the only class that reads `spell_template`. Column names, unsigned numbers and joins stop
there. A rule takes what it needs from the result: `void load(SpellTemplates all)`.

What the result looks like is [ADR-0015](0015-spell-model-of-our-own.md).

## Not chosen

- **A reader per subject.** Smaller classes, but a changed column would still touch many of them.

## Consequences

- All spells are held in memory while loading. Rules that need few spells filter in Java instead of in SQL.
- For every class the old and the new way of loading are compared on the full TBC-DB before the old query goes.
