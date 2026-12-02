# Inspect, duel, titles, PvP toggle

Honor math: [honor.md](../../05-domain/honor.md). GUIDs **raw** unless noted.

## Inspect

### `CMSG_INSPECT` (`0x114`)

| Field | Type |
|-------|------|
| target | uint64 | **raw** |

Online, distance ≤ **28** (`INSPECT_DISTANCE`), `!CanAttack`. Reply is **`SMSG_INSPECT_TALENT`**, not `SMSG_INSPECT` (`0x115` is registered but **never built**).

### `SMSG_INSPECT_TALENT` (`0x3F3`)

| Field | Type |
|-------|------|
| target | packed GUID |
| talentPoints | uint32 | `0x3D` |
| bits | 61 × uint8 | talent bitfield |

### `MSG_INSPECT_HONOR_STATS` (`0x2D6`)

C2S: target **raw**. S2C: guid **raw**, uint8 highestPvPRankIndex, uint32 `PLAYER_FIELD_KILLS`, today contrib, yesterday contrib, lifetime HK.

### `MSG_INSPECT_ARENA_TEAMS` (`0x377`)

C2S: guid **raw**. Per occupied slot S2C: player guid **raw**, uint8 slot 0–2, uint32 teamId, rating, gamesSeason, winsSeason, member.games_season, personalRating.

## Duel

Arbiter is a GO created by the duel spell (`SpellEffects`).

### `SMSG_DUEL_REQUESTED` (`0x167`)

| Field | Type |
|-------|------|
| arbiter | uint64 | **raw** GO |
| caster | uint64 | **raw** |

### `CMSG_DUEL_ACCEPTED` (`0x16C`)

| Field | Type |
|-------|------|
| guid | uint64 | **raw** (read, unused) |

Start timer; both get `SMSG_DUEL_COUNTDOWN` **3000** ms.

### `CMSG_DUEL_CANCELLED` (`0x16D`)

Guid **raw** unused. If duel already started: beg spell **7267** + `DuelComplete(DUEL_WON)`. Else `DUEL_INTERRUPTED`.

### `SMSG_DUEL_COUNTDOWN` (`0x2B7`)

uint32 milliseconds (call uses **3000**).

### `SMSG_DUEL_OUTOFBOUNDS` (`0x168`) / `SMSG_DUEL_INBOUNDS` (`0x169`)

Empty. Leave > **50** yd of flag → out; return ≤ **40** yd → in. Flee after **10** s out of bounds (`DUEL_FLED`).

### `SMSG_DUEL_COMPLETE` (`0x16A`)

uint8: **1** if not `INTERRUPTED`, else **0**. Types: INTERRUPTED=0, WON=1, FLED=2.

### `SMSG_DUEL_WINNER` (`0x16B`)

uint8 0=won / 1=fled, loserName string, winnerName string (`SendMessageToSet`).

## Titles / PvP toggle

### `CMSG_TOGGLE_PVP` (`0x253`)

Sanctuary → ignore. Size==1: uint8 desired → set/clear `PLAYER_FLAGS_PVP_DESIRED`. Else toggle. If desired: `UpdatePvP(true)`.

### `CMSG_SET_TITLE` (`0x374`)

int32 title. If `title>0 && title<64` require `HasTitle`; else 0. Set `PLAYER_CHOSEN_TITLE`. `CMSG_SET_TITLE_SUFFIX` (`0x3F6`) is `Handle_NULL`.

### `SMSG_TITLE_EARNED` (`0x373`)

uint32 bit_index, uint32 1 earned / 0 lost.

### `SMSG_PVP_CREDIT` (`0x28C`)

uint32 honor, victim **raw**, uint32 victim_rank.

## Source

- `mangos-tbc/src/game/Entities/MiscHandler.cpp` (inspect)
- `mangos-tbc/src/game/Entities/DuelHandler.cpp`
- `mangos-tbc/src/game/Entities/Player.cpp` (`SendDuelCountdown`, `SetTitle`, `RewardHonor`)
- `mangos-tbc/src/game/BattleGround/ArenaTeamHandler.cpp` (`MSG_INSPECT_ARENA_TEAMS`)
