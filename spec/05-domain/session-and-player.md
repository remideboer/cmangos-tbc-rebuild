# Session and player

## Purpose

Bind a TCP connection to an account, then to at most one in-world `Player`.

## Invariants

- One account → one world session (second connection kicks or rejects — match CMaNGOS “already online”).
- `STATUS_AUTHED` handlers must work with `_player == null`.
- Login is async (query holder); ignore duplicate `CMSG_PLAYER_LOGIN`.
- Logout: combat/duel/falling cannot logout; rest/taxi/GM instant; else 20 s stun then save and return to char list. See [logout.md](../03-protocol/packets/logout.md).

## States

See [06-uml/state-player.md](../06-uml/state-player.md).

Session status enum: `STATUS_AUTHED`, `STATUS_LOGGEDIN`, `STATUS_TRANSFER`, …

## Character create

Validate race/class via DBC `ChrRaces`/`ChrClasses` and `PlayerInfo`. Apply `playercreateinfo`, `_item`, `_spell`, `_skill`, `_action`. Team from race. Expansion: TBC races need `expansion >= 1`.

## Login sequence

Ordered wire: [login-burst.md](../03-protocol/packets/login-burst.md). Domain steps:

1. Verify guid belongs to account and not being deleted.
2. Load player + inventory + auras + …
3. Packets before add-to-map (rest, bind, tutorials, spells, actions, factions, time speed)
4. Add to map (grid load, visibility) — create-self [update-object.md](../03-protocol/packets/update-object.md), fields [create-self.md](../03-protocol/packets/create-self.md)
5. Packets after add-to-map (world states, time sync)
6. Group/guild/social online notifications

Logout: [logout.md](../03-protocol/packets/logout.md) (combat/duel/falling cannot; rest/taxi/GM instant; else 20 s stun).

## Persistence

Full character graph: [player-persistence.md](player-persistence.md). Periodic `PlayerSave.Interval` (default 15 min), logout `SaveToDB` while still in world, crash `online` reset at world start.

## 8606 mapping

[packets/character.md](../03-protocol/packets/character.md), [packets/login-burst.md](../03-protocol/packets/login-burst.md), [session-handshake.md](../03-protocol/session-handshake.md), [packets/talents.md](../03-protocol/packets/talents.md).

## Acceptance

US-010–014.

## Source

`WorldSession.cpp`, `CharacterHandler.cpp`, `Player.cpp` load/save/login packets.
