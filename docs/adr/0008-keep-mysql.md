# ADR-0008: Keep MySQL

- Status: Accepted
- Date: 2026-12-30

## Context

With a new schema (ADR-0007) the choice of the database is open again. The server is for one player and holds its state
in memory; the database is read at startup and written by one thread.

## Decision

MySQL 8 stays, with InnoDB for every table.

Not chosen:

- **SQLite.** No database server and a backup in one file, but the admin tools cannot reach it directly in Docker.
- **PostgreSQL.** Stronger checks, but no gain that is worth another server.
- **MongoDB.** A trade, mail and an auction touch several documents, and references are not guarded.

## Consequences

- `tbc-admin`, `tbc-editor`, Docker and the import keep their connection, and `spec/00-overview/constraints.md` stays.
- MySQL 8.0 silently ignores `REFERENCES` behind a column, so foreign keys are written as table constraints.
- MySQL checks a `UNIQUE` row by row: swapping two items first parks one of them on a free slot number.
- No unsigned columns: they caused D-67.
- H2 does not behave like MySQL in all of this: the data layer needs a small set of tests on a real MySQL.
