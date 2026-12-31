# ADR-0011: No NULL columns, a table for what can be absent

- Status: Accepted
- Date: 2026-12-30

## Context

`NULL` can mean unknown, not applicable or gone, and the column does not say which. Every reader has to think of it. In
the first sketch, for example, an auction without a bid and one whose bidder was deleted both had no `bidder_id`.

## Decision

No column may be `NULL`. What can be absent gets a table of its own: no row means that it is not there, as in
`auction_bidder` or `item_maker`. A text without words is an empty text.

The only reason to give up such a table is performance: a measurement shows that the table is the bottleneck. The
measurement is then named in the SQL file. The number of tables is no reason. There is no exception now.

## Consequences

- More tables and joins. Measured on 316 large characters, on one computer with MySQL 8.0 (median): a login reads
  8 ms instead of 4, a periodic save takes 4 to 5 ms instead of 3, a save of everything 24 to 30 ms instead of 13. That
  is no bottleneck: a login happens once, and saves are not on the thread of the world.
- A `LEFT JOIN` still returns `NULL`; the reader in the data layer turns that into an `Optional`.
- The database cannot demand that one of several tables has a row (see ADR-0012).
