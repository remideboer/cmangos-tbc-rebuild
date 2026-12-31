# ADR-0010: Build the content in layers

- Status: Accepted, not built
- Date: 2026-12-30

## Context

Part of the owner's changes exist only in the running database. Nobody can see which rows are theirs, and a new
TBC-DB would overwrite them.

## Decision

The content is built from three layers, and the build can be repeated:

1. TBC-DB with its updates, converted to our schema.
2. Our own changes, in `content/` in git, each with a reason.
3. An optional setup, such as low levels.

A later layer wins. `content_change` records every value that a later layer changed, with the old and the new value.

## Consequences

- A new TBC-DB can be adopted. If it changes a value that we changed too, the build reports it.
- The list of deliberate deviations is a query.
- First the running world must be compared with a fresh installation. The owner decides for each difference: layer 2
  or gone.
