# ADR-0007: A data model of our own instead of the CMaNGOS schema

- Status: Accepted; the game data is built, the content is not
- Date: 2026-12-30

## Context

The CMaNGOS schema is where the data comes from, not a design to keep. The references in TBC-DB 1.11.0 are almost all
sound (15 broken ones in 694,000 converted rows); its shape is the problem. One column has two meanings
(`mincountOrRef`), lists are numbered columns, loot is spread over ten tables, and there is no foreign key. An item
can be in a bag, in the mail and on auction at once: only the code prevents it.

## Decision

The server gets a schema of its own, named after the things in the game. The database guards what must always be true,
with foreign keys, `UNIQUE` and `CHECK`; the rules of the game stay in Java. Numbers that the client knows stay the
same.

`script_step` and `ai_rule` keep the parameter columns of CMaNGOS for now: their meaning differs per command, and new
bosses are written in Lua.

It is built after ADR-0003, ADR-0004 and ADR-0005, in this order:

1. A save updates the character row instead of deleting and inserting it (see ADR-0013).
2. The game data. Proof: every character, loaded from the old and the new schema, is equal. Rows of characters that no
   longer exist are skipped, with a list of what was skipped. The old database is kept.
3. The content, subject by subject, loot first. Proof: all loaded values are equal.
4. The old schema goes. Only the import still reads CMaNGOS tables.

Game data goes first, because the faults that lost data were there.

## Consequences

- Only the data layer knows the new tables; the rules do not notice the change.
- An update of TBC-DB needs a conversion (ADR-0010).
- The game data is in `tbc-world/src/main/resources/db/game`, 59 tables; how it works and how an old database is
  converted: [game-database.md](../game-database.md). The proof was given on 316 made characters with 16,831 items.
- What the server does not use yet, such as guilds, has no table. Its first user makes one, in a new numbered file.
