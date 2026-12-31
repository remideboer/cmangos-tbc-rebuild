# ADR-0013: Delete a character by cascade

- Status: Accepted
- Date: 2026-12-30

## Context

Code that deletes table by table forgets one (D-95). But an auction, a letter or a cash-on-delivery parcel also concerns
somebody else, who must not lose an item because a character is deleted.

## Decision

Deleting a character is one `DELETE FROM owner`. `ON DELETE CASCADE` removes what is only of that character: its lists,
its ordinary mail and its items, also those inside bags. A running auction and a parcel stay, because the auction house
and the post office own them (ADR-0012); only the row that links them to the character goes.

## Consequences

- A save may no longer delete and insert the character row: that would lose every spell and quest. It becomes
  `INSERT ... ON DUPLICATE KEY UPDATE`, before anything else is built.
- Three triggers refuse a direct `DELETE` of a character, a letter with items or a filled bag, because it would leave
  items behind. MySQL does not fire triggers for cascades, so `DELETE FROM owner` passes.
- A mistaken `DELETE` removes much more than it does today. The backup covers that, not the schema.
- What then happens to the money and items of others is in ADR-0014.
