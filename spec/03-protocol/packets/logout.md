# Logout handshake

Source: `WorldSession::HandleLogoutRequestOpcode` (`MiscHandler.cpp`), `WorldSession::LogoutPlayer`, `ShouldLogOut`, `ShouldDisconnect`, `KickPlayer`.

Camp position, rest, and SQL: [player-persistence.md](../../05-domain/player-persistence.md).

## `CMSG_LOGOUT_REQUEST` (`0x04B`)

Empty payload.

## Decision

```
cantLogout  = in combat OR dueling OR MOVEFLAG_FALLING OR MOVEFLAG_FALLINGFAR
instLogout  = PLAYER_FLAGS_RESTING OR taxi flying OR account security >= InstantLogout config
```

Instant logout config default is GM-level; players in an inn/city rest flag or on a taxi also instant-logout.

## `SMSG_LOGOUT_RESPONSE` (`0x04C`)

Always sent first.

| Field | Type | Value |
|-------|------|--------|
| reason | uint32 | `1` if `cantLogout`, else `0` |
| instant | uint8 | `1` if `instLogout && !cantLogout`, else `0` |

Then:

| Case | Server action |
|------|----------------|
| `cantLogout` | Clear logout request. Player stays in world. |
| `instLogout` | `LogoutPlayer()` immediately (sit skipped). |
| else | `LogoutRequest(now)`, stun for 20 s: sit if standing and not swimming/spline-moving, set `PLAYER_FIELD_BYTE_LOGGING_OUT`. |

Delayed logout fires when `now >= _logoutTime + 20` (`ShouldLogOut`).

## `LogoutPlayer` side effects (no extra opcodes)

Runs on instant logout, delayed 20 s logout, disconnect after the offline window, and in-place kick. Order from CMaNGOS (playerbots omitted):

1. If `m_playerRecentlyLogout`, return.
2. Finish pending **far teleports** (`HandleMoveWorldportAckOpcode` in a loop) so the saved camp is the destination, not the death spot / old map.
3. Release loot; BG flag drop; leave BG queues.
4. **Camp location:**
   - If `GetDeathTimer()` or Spirit of Redemption: `BuildPlayerRepop` + `RepopAtGraveyard` (camp is the graveyard, not the corpse).
   - Else if in combat: `CombatStopWithPets`.
   - If `!m_InstanceValid` and not GM: `TeleportToHomebind`, then finish far teleports again.
5. `account.active_realm_id = 0`.
6. Guild roster offline; unsummon pet (`PET_SAVE_AS_CURRENT`); empty buyback in memory.
7. **`SaveToDB` if `m_playerSave`** — still **in world**, so the `characters` INSERT writes `online = 1`. Sit/stun from the handshake is already applied; camp xyz is whatever the map coords are after step 4.
8. Leave chat channels; non-raid group remove only if the socket is still open (normal logout, not disconnect).
9. Remove from map / `DeleteFromWorld` (Player object destroyed).
10. Send **`SMSG_LOGOUT_COMPLETE`**.
11. `UPDATE characters SET online = 0 WHERE account = ?` (without playerbots: all chars on the account).
12. Session → character selection. `_logoutTime = 0`. If `m_kickSession`, close the socket.

`KickPlayer(save=false)` (default) sets `m_playerSave` false — no step 7. Graceful world stop uses `KickAll(true)` → `KickPlayer(true, true)` (in-place, **does** save).

TCP close while in-world: `SetOffline()` + `LogoutRequest(now)`. Reconnect window is **`_logoutTime + 60`** (`ShouldDisconnect`). C++ comments say 20 s; follow the **60** in code. After that, `LogoutPlayer` with default `m_playerSave = true`.

Kill of the world process skips this function entirely.

## `SMSG_LOGOUT_COMPLETE` (`0x04D`)

Empty. Sent at the end of `LogoutPlayer` after the player is removed from the map and the `Player` object is deleted. Client returns to character list.

## Cancel

### `CMSG_LOGOUT_CANCEL` (`0x04E`)

Empty. Clears `_logoutTime`, undoes logout stun / stand up, clears logging-out byte flag.

### `SMSG_LOGOUT_CANCEL_ACK` (`0x04F`)

Empty.

## `CMSG_PLAYER_LOGOUT` (`0x04A`)

CMaNGOS handler is a no-op. Do not treat it as a substitute for `CMSG_LOGOUT_REQUEST`.

## Invariants

- Combat / duel / falling: cannot logout (reason `1`).
- Rest / taxi / instant-GM: no 20 s wait.
- Otherwise 20 s rooted/stunned sit, cancellable.
- After complete, `CMSG_CHAR_ENUM` works again on the same encrypted session.
- Save happens before `SMSG_LOGOUT_COMPLETE` while the player is still in the world; `online = 0` is a follow-up UPDATE.
- Default kick does not save; graceful shutdown does.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp`
- `mangos-tbc/src/game/Server/WorldSession.cpp` (`LogoutPlayer`, `ShouldLogOut`, `ShouldDisconnect`, `KickPlayer`, `SetOffline`)
- `mangos-tbc/src/game/Entities/Player.cpp` (`SetStunnedByLogout`, `SaveToDB`)
