# Feature: all flight paths known

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day.
**Code:** `content/FlightPaths`, `session/TaxiHandler`, `persist/TaxiPersist`. **Setting:** `AllFlightPaths.Enable`
(default 1), a checkbox in the launcher ([deviation settings](deviation-settings.md)), read at world start.
**Tests:** `TP-SL34-1022` to `1027`, client 6.456 to 6.459, account `tester31`.

The story: the flying animals know the way, not the character. No level and no discovery is asked; only the chance to
survive decides whether a region is possible. Choices marked (C) are Claude's.

## On (default)

- The flight map shows every node with a flight master of the own side or a neutral one, at the first talk. The sign for a
  new path above a flight master is gone.
- Prices, routes and flying times stay as they are. The two continents and Outland still have a map each.
- A node counts when a flight master stands at it (C). That leaves out the nodes of `TaxiNodes.dbc` for quests, ships,
  tests and Alterac Valley, which the client would otherwise get as places to fly to.
- Flight masters of the other side do not take part (C), also with `CrossFactionNeutral` on. In `TaxiNodes.dbc` their nodes
  have no animal for this side, and the two networks have only the neutral stops in common. They say so in the chat:
  "Doras only flies for the Horde."
- Each visit is still remembered as in 2.4.3, without a message.

## Off, as in 2.4.3

- The map has what the character has visited itself, also while the setting was on, and what its race is born with: its own
  capital or first town, Honor Hold or Thrallmar, and the Shattered Sun Staging Area (`PlayerTaxi::InitTaxiNodesForLevel`).
- The first talk teaches the node and shows no map, also at a flight master with a menu.

## Repairs that came with it

- D-72: discovered paths were never saved. They are in `characters.taximask` now, 16 unsigned numbers. The nodes of the race
  were missing too, and a flight master with a menu, which is most of them, taught nothing.
- D-73: nodes from which only a spell flies are no part of the network (`sTaxiNodesMask`). Without that rule the flight master
  of Area 52 used the start of a quest flight for the Horde, and no flight was possible there.
- With neutral factions a flight master of the other side taught the nearest node of the own side, however far away.
