# Feature: a walking character runs in combat

**Status:** built on 2026-12-30, not yet tested in the client. Wish of Rémi of the same day: a character that walks starts to run by
itself in combat, with a setting, a checkbox in the launcher and one in the game.
**Code:** `world/RunInCombat`, `entity/CombatRun`, `session/RunInCombatAddon`, add-on `content/addons/RunInCombat`.
**Setting:** `RunInCombat.Enable` (default 1, a checkbox in the launcher, see [deviation settings](deviation-settings.md)).
**Tests:** `TP-SL34-1188` to `1194`, client 6.497 to 6.499 with `Stroller` on `tester31`.

Choices marked (C) are Claude's.

## Rules

- A character in walk mode that gets into combat goes over to running, at its normal speed. After combat it walks again.
- One that runs already notices nothing, and still runs after the fight.
- The walk key counts more (C): who chooses to walk or run during the fight keeps that, in the fight and after it, until the next fight.
- Companions and the own pet follow the pace of their player, as always ([the pace on foot](calm-pace.md)).
- While a jump, a fall or fear lasts, it waits until that is over.

## The two checkboxes

- The launcher has "A walking character runs in combat". It counts for the whole server from the next world start, like the other boxes.
- The game has the same words under Interface Options, tab AddOns, "Run in Combat" (add-on **RunInCombat**). It counts at once, from the
  next fight on, for every character of the account (C).
- Both must be on. With the one of the launcher off, the one in the game is grey (C). Without the add-on only the launcher counts.

## Protocol

Walking or running is a state of the client: bit `0x100` of its movement flags, which the walk key turns over. An add-on cannot do that:
`ToggleRun` (`0x533F90`) asks for the control check `0x49DBA0(0)`, which refuses code of add-ons. The server can, in two ways, and the 8606 client
keeps no second record of it that could get out of step. Both were read in the client and not yet seen in the game.

| The player | Packet to its client | Why |
|---|---|---|
| stands still | `SMSG_SPLINE_MOVE_SET_RUN_MODE` `0x30D` / `WALK_MODE` `0x30E`, packed guid | sets the bit and nothing else |
| moves | `MSG_MOVE_SET_RUN_MODE` `0x0C2` / `WALK_MODE` `0x0C3`, packed guid and MovementInfo | the first one would stop the character while the key is down (`0x5CE550`) |

- The second one takes over the place in the packet as well. So it answers a movement packet at once, with the place of that packet, and
  the character does not jump back. A moving client sends one at least every half second, so the change comes within that time.
- The client may answer with `MSG_MOVE_SET_RUN_MODE` of its own. That is no choice of the player: after the change its key gives walking.
- Players nearby get the `MSG_MOVE` form, as for the walk key.
- Add-on messages: `RunInCombat<tab>On` or `Off` from the client at every loading screen and every click; the server answers `Allowed` or `Disabled`.
