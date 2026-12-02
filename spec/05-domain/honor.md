# Honor and arena points

TBC honor is a **currency wallet**, not classic ranks. Packets for inspect/duel/title: [inspect-duel.md](../03-protocol/packets/inspect-duel.md). Arena team CRUD: [battleground.md](../03-protocol/packets/battleground.md).

## Fields

| Field | Role |
|-------|------|
| `PLAYER_FIELD_HONOR_CURRENCY` | honor points |
| `PLAYER_FIELD_ARENA_CURRENCY` | arena points |
| `PLAYER_FIELD_KILLS` | TWO_SHORT: lo = today HK, hi = yesterday HK |
| `PLAYER_FIELD_TODAY_CONTRIBUTION` | honor gained today |
| `PLAYER_FIELD_YESTERDAY_CONTRIBUTION` | yesterday honor |
| `PLAYER_FIELD_LIFETIME_HONORABLE_KILLS` | lifetime HK |

Config: `MaxHonorPoints` default **75000**; `MaxArenaPoints` **5000**; `Rate.Honor` default **1.0**. **No** daily/weekly honor gain cap and **no** honor decay in this tree — only a midnight roll.

## Day roll (`UpdateHonorFields`)

If last honor update is before today midnight `(now/DAY)*DAY`:

- Also ≥ yesterday midnight: yesterday_contrib ← today_contrib; today_contrib = 0; `KILLS` = `MAKE_PAIR32(0, kills_today)`.
- Else: yesterday_contrib = 0; `KILLS` = 0.

## `RewardHonor(victim, groupsize, honor=-1)`

1. Inside an arena: no points; return true only on enemy player kill (spellproc).
2. `SPELL_AURA_PLAYER_INACTIVE` → false.
3. `UpdateHonorFields()`.
4. If `honor <= 0` (compute):
   - Fail: no victim, self, `SPELL_AURA_NO_PVP_CREDIT`.
   - **Player:** same team (non-FFA) or gray (`v_level ≤ GetGrayLevel(k_level)`) → false.
     `honor = (1 × diff_level × (190 + 10)) / 6` then `× k_level / 70` with `diff_level = (k==grey)? 1 : (v_level−k_grey)/(k_level−k_grey)`. Increment today HK and lifetime HK.
   - **Creature:** racial leader only; `honor = 100`; victim_rank **19**.
5. If victim: `honor *= Rate.Honor`; if `groupsize > 1` then `honor /= groupsize`; `honor *= urand(8,12)/10`.
6. `SMSG_PVP_CREDIT`: honor uint32, victim **raw** guid, victim_rank uint32.
7. `ModifyHonorPoints` clamps ≥ 0 then ≤ MaxHonorPoints.
8. Add to today contribution.

BG helper: `Honor::hk_honor_at_level(level, count) = ceil(count × (−0.53177 + 0.59357 × exp((level+23.54042)/26.07859)))`.

## Arena points (weekly)

`BattleGroundMgr::DistributeArenaPoints` → `UpdateArenaPointsHelper`:

- Skip team if `games_week < 10`.
- Member needs `games_week ≥ ceil(team.games_week × 0.3)`.
- Points = `ArenaTeam::GetPoints(personal_rating)`; keep **max** across the player’s teams.
- Online: `ModifyArenaPoints`; offline: SQL `arenaPoints +=`.

`GetPoints(MemberRating)`: rating = `MemberRating+150 < team.rating ? MemberRating : team.rating`. Season ≥ 6 and rating ≤ 1500 → treat as 1500. ≤1500: `rating×0.22+14`; else `1511.26 / (1 + 1639.28 × exp(−0.00412×rating))`. × **0.76** if 2v2, × **0.88** if 3v3.

Season wipe: honor += arena×4, arena = 0.

## Titles / PvP flag

Known titles: `PLAYER__FIELD_KNOWN_TITLES` (64 bits). `CMSG_SET_TITLE` writes `PLAYER_CHOSEN_TITLE` if `HasTitle`. `SMSG_TITLE_EARNED`: bit index + uint32 1 earned / 0 lost.

`CMSG_TOGGLE_PVP`: ignore in sanctuary. Optional uint8 desired flag; else toggle `PLAYER_FLAGS_PVP_DESIRED`. If desired: `UpdatePvP(true)`.

Inspect highest PvP rank byte: title bits 1–28 mapped `(rank≤14)? rank+4 : rank−10`.

## Source

- `mangos-tbc/src/game/Entities/Player.cpp` (`RewardHonor`, `UpdateHonorFields`, `SetTitle`)
- `mangos-tbc/src/game/BattleGround/ArenaTeam.cpp` (`GetPoints`)
- `mangos-tbc/src/game/BattleGround/BattleGroundMgr.cpp` (`DistributeArenaPoints`)
