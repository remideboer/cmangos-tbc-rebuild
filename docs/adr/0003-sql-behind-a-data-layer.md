# ADR-0003: Only the data layer knows SQL

- Status: Accepted
- Date: 2026-12-30

## Context

112 production classes run SQL. Writing characters is in one place (`persist`), reading the game content is not: 48
classes in `spell` hold both the rules of a subject and the query for it. Such a class changes for two reasons, the
rule and the table.

## Decision

`java.sql` and `DbPool` belong in `persist` (what the game writes) and in the readers of the game content. Rules get
objects, never a `Connection` or a `ResultSet`.

`ArchitectureRulesTest` keeps a list, by name, of the classes that still break this. A class may leave the list; none
may be added. A count alone would let a new class take the place of one that was cleaned up.

## Not chosen

- **One class with all SQL.** Central, but it would change for every reason there is.
- **An ORM (JPA, Hibernate).** Made for objects that are loaded and saved one by one. Content is read once, and saves
  already write only the rows that changed.

## Consequences

- Another schema or another database changes the data layer, not the rules.
- A test of a rule needs no database; only the data layer does.
- Classes leave the list one per commit, with behaviour unchanged and a green suite.
