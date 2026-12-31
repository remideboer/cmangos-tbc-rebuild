# ADR-0014: Money without a receiver leaves the game

- Status: Accepted
- Date: 2026-12-30

## Context

After ADR-0013 an auction, a letter or a cash-on-delivery parcel can outlive one of the characters it concerns. The
server must know who gets the money and the item then.

## Decision

Money never goes to somebody else than it was meant for: without a receiver it leaves the game. CMaNGOS does the same
for a sold auction and for a paid parcel (`AuctionHouseMgr`, `HandleMailTakeItem`).

| Gone | What happens |
| --- | --- |
| Seller, auction sold | The bidder gets the item. The proceeds and the deposit lapse. |
| Seller, auction not sold | The item is deleted. |
| Highest bidder, auction ends | The seller is paid, because the bid was already paid. The item is deleted. |
| Highest bidder, outbid | The auction goes on. The returned bid lapses. |
| Receiver of a parcel | Back to the sender, free of charge, after an hour. |
| Sender of a parcel | The receiver still pays to take the item. The amount lapses. |
| Both sides of a parcel | The parcel and its items are deleted. |
| Receiver of an ordinary letter | The letter goes, with its money and items. |
| Sender of an ordinary letter | The letter stays; it cannot be returned. |

A missing link row means that somebody is gone: `auction_bid` without `auction_bidder`, `parcel` without
`parcel_receiver`, or `mail` of kind `character` without `mail_from_character`.

## Consequences

- CMaNGOS returns every letter with items of a deleted receiver; here only a parcel returns, because an ordinary letter
  already belongs to its receiver.
- A parcel returns in a transaction of its own, after the deletion. If the server stops in between, the parcel is still
  at the post office and goes back when the server next looks for expired characters.
- A letter that expires stays where it is: this server does not return or delete it yet.
- The rules stay in Java; the database only keeps what is left.
- The game shows no name, "Unknown" or a word of our own such as "Anonymous". What the 8606 client does with sender 0
  has not been checked. A made-up character with that name needs a client test first: `ChatHandler.nameQuery` notes that
  the client crashes on the portrait of somebody without a race.
