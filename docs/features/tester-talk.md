# Feature: `.tester talk`, the window of an NPC for the client tests

**Status:** built on 2026-12-28, not tried in the client. Rémi chose it on that day ("Ja, bouw het testcommando").
**Goal:** a client test cannot right-click in the world: the client takes the place of the real mouse and Lua has no function for it
(`client-re/notes/mouse-input.md`). Once the window of an NPC is open an add-on can do the rest. So the test server opens it.
**Code:** `tester/TesterTalk`. **Tests:** `TP-SL34-1091` to `1095` in `TesterTalkTest`; `tools/client-e2e` from round 27 on.

## Rules

- `.tester talk` is a right click on the selected NPC. Nothing else: no name, no number, no choice of window.
- Only for the test accounts of the roster, and only while `TestAccount.Enable = 1`. An administrator is refused as well.
- It does what the client does with a click, in the same order (`client-re/notes/npc-right-click.md`):
  1. **May I talk to it?** The player is alive or a ghost, has control of itself, is not on a flight path and has a shape that may
     talk. The NPC is alive, can be clicked, does not fight, obeys nobody else, has npc flags, and the reaction is neutral or better both ways.
     This is the question that every handler of the server asks as well (`content/NpcAccess`, D-82).
  2. **Near enough?** Less than 5.56 yards between the two places. The server itself allows more.
  3. **Which packet?** One, by the first npc flag that fits: gossip, quest giver with a mark, vendor, flight master, trainer and so on.
- That packet then goes through the session as if it came from the client. All that follows is the normal handler with its own checks:
  the command makes no window itself and skips no check.
- The chat tells what happened: `Talk: CMSG_GOSSIP_HELLO to Lilyssia Nightbreeze.` or `No talk: too far away (7.3 yards).`

## What a test with it does not prove

That the click itself works: the cursor, the range in which the client lets you click, and the walk to the NPC. Every scenario and result
that uses the command says so. Everything after the click is the real client: the window, its texts, its buttons and the packets they send.

## What the add-on does in the window

`tools/client-e2e/ClientE2E/Windows.lua` writes down which window is open, its text and its lines, and has one function per kind of window
for the helper keys. Where the client has a button, the function presses that button, and only when it is there and not grey.

| Window | Function | What it uses |
|---|---|---|
| Conversation | `ClientE2E_Choose(text)` | the row of the window |
| Quest | `ClientE2E_Quest()`, `ClientE2E_Abandon(title)` | Accept, Continue, Complete Quest; the functions of the quest log |
| Trainer | `ClientE2E_Learn(name, rank)` | the row, and then Train |
| Merchant | `ClientE2E_Buy(name)` | `BuyMerchantItem` |
| Flight map | `ClientE2E_Fly(name)` | the point on the map |
| Stable | `ClientE2E_Stable(place)` | `StablePet`, `UnstablePet` |
| Auction house | `ClientE2E_Buyout(name)` | `PlaceAuctionBid` |
| Auction house, to sell | `ClientE2E_Offer(name)`, then `ClientE2E_Sell(least, buyout)` | the field for the item, the fields for the prices, Create Auction |
| Auction house, to look | `ClientE2E_Search(name, class)` | the name and the kind at the left, Search |
| Rename Pet | `ClientE2E_Rename(name)` | `PetRename`, only while the menu of the pet offers it |
| A question of the client | `ClientE2E_Press("StaticPopup1Button1")` | the button |

None of these is protected in the way of a spell. `PlaceAuctionBid` alone wants a key press or a click, and a helper key is one. That is
read from the client, not yet seen in it: the first round with these tests shows it.

## Not included

Objects, mailboxes, corpses and doors.
