# ADR-0012: An item has one owner and one place

- Status: Accepted
- Date: 2026-12-30

## Context

In the CMaNGOS schema an item can be in a bag, in the mail and on auction at once. Trades, mail and auctions have lost
or copied items when only a part was saved. Columns for each kind of place, one filled and the others `NULL`, are
against ADR-0011.

## Decision

`item.owner_id` is always filled and refers to `owner`: a character, the auction house or the post office. An item on
auction is owned by the auction house, an item in a cash-on-delivery parcel by the post office.

`item.place` says which one table holds the place: `item_carried`, `item_in_bag`, `mail_item` or `auction`. Each of
them repeats `place` in its foreign key, so a row in a second table is refused.

## Consequences

- The database refuses a second place, two items in one slot, an item in the bag of somebody else and an auction
  without an item.
- It cannot refuse an item without any place. The server checks that at startup and reports it.
- Moving an item to another kind of place touches two tables, in one transaction.
