# Feature: give an item to a companion by dropping it

**Status:** built on 2026-12-30, green in `mvn test`, works in the client (2026-12-31, 6.508 by hand); the line in the chat (6.508b) is not tested there. Wish of Rémi of the same day: drop an item on a
companion as food is dropped on a pet, and hear it when the companion has no room, also in the trade window. (C) marks a choice of Claude.
**Code:** `session/CompanionGift`, `session/TradeHandler`, `companion/CompanionSpeech`, `companion/CompanionPartyAddon` (`Give`), add-on
`CompanionPartyBar`. **Tests:** `TP-COMP-030` to `TP-COMP-033`, client 6.508 to 6.511 with `Almsgiver`, `Haversack` and `Packmule` on `tester38`.

## Rules

| Situation | Result |
|---|---|
| Item from the backpack or a carried bag dropped on the body or the portrait | It lies in the bags of the companion at once, without a trade window |
| Part of a stack, split with shift | That part passes, the rest stays (C) |
| It has arrived | The chat of the player shows "Traded [item] with Haversack.", with x5 behind the item for five of them (wish of Rémi, 2026-12-31) |
| No room for all of it | Nothing moves. The companion says "No room in my bags for that." in party chat |
| Further away than a trade allows | Nothing moves. The companion says "I'm too far away for that." (C) |
| Worn item, bag in use, item offered in a trade window | Nothing moves (C) |
| Trade window accepted, no room for an item | That item stays with the player and the companion says the same sentence |

Room counts the carried bags of the companion and stacks that are not full. In a trade the items of the player pass first, so what the
companion gives back in the same trade makes no room for them.

## In the client

The 8606 client opens a trade for an item dropped on a player and feeds the own pet. For any other creature it does nothing and
keeps the item on the cursor. The add-on sees the drop, asks the server for the gift and clears the cursor. A drop, and a click with the item on
the cursor, both work. Addresses: `client-re/notes/item-on-unit.md` (outside git).

Without the add-on, nothing changes. Dropping food on the own pet and an item on another player work as before.

## Limits, not changed here

- A companion takes soulbound and unique items as it did in the trade window: neither binding nor the unique limit is checked.
- A quiver or ammo pouch counts as ordinary room, also for loot.
- A split stack put in the trade window still offers the whole stack.
- A trade between two players with full bags still ends without a message.
