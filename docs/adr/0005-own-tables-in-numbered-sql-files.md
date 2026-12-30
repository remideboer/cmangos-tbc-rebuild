# ADR-0005: Tables of our own come from numbered SQL files

- Status: Accepted
- Date: 2026-12-30

## Context

Six `persist` classes run `CREATE TABLE` or `ALTER TABLE` for the tables this server adds. Some do so inside a save,
where MySQL commits the open transaction. No single place shows which tables of our own there are, or which version of
them a database has.

## Decision

Tables of our own are described in numbered SQL files. The server applies them in order at startup and keeps the last
number in the database. Tests make these tables from the same files.

Every database has its own series of files and its own number. A file may contain anything the schema needs, triggers
included.

## Consequences

- No class changes the schema while the game runs, so a save stays one transaction.
- A file that has been applied is never edited; a change is a new file.
- The first file must also accept a database in which these tables already exist.
