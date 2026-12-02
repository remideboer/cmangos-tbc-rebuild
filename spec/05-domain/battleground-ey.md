# Eye of the Storm

Map **566**, `BATTLEGROUND_EY = 7`, zone **3820**. Team size from DBC. Queue/join: [battleground.md](../03-protocol/packets/battleground.md).

**Win:** resources ≥ **2000**. Near **1800** (world state only).

```mermaid
flowchart TB
  towers[own towers tick points]
  flag[center flag]
  score[score at owned tower AT]
  towers --> win[2000]
  flag --> score
  score --> win
```

## Towers (4, start TEAM_NONE)

Capture GO is type **CAPTURE_POINT** slider (middle **50**). Tick every **5000** ms in `GameObject.cpp`; rate from GO DBC `minTime`/`maxTime`/`minSuperiority` — **no** fixed `BG_EY_*` capture milliseconds.

| Node | Name | Capture GO | WS A/H/N | GY | Buff AT | Score AT |
|------|------|------------|----------|-----|---------|----------|
| 0 | Fel Reaver | 184081 | 2726/2727/2725 | 1105 | 4569 | 4514 |
| 1 | Blood Elf | 184080 | 2723/2724/2722 | 1106 | 4568 | 4476 |
| 2 | Draenei | 184083 | 2732/2733/2731 | 1107 | 4571 | 4518 |
| 3 | Mage | 184082 | 2730/2729/2728 | 1108 | 4570 | 4516 |

Banners: H **184380**, A **184381**, N **184382**.

## Center flag

GO **184141**. Drop **184142** (spell 34991). Visual at node **184493**. Pickup aura **34976**.

States: ON_BASE=0, WAIT_RESPAWN=1, ON_A_PLAYER=2, ON_H_PLAYER=3, ON_GROUND=4. Respawn **10000** ms after capture or ground drop.

Score: carrier enters an **owned** tower area trigger → points `eyFlagPoints[towerCount−1] = {75, 85, 100, 500}`.

## Resources

Every **2000** ms: if towers owned `n ≥ 1`, add `eyTickPoints[n−1] = {1, 2, 5, 10}`.

WS: resources A/H **2749** / **2750**; tower count **2752** / **2753**; flag ready **2757**; flag on A/H player **2769** / **2770** (2 if carried else 1); slider **2718**.

Honor every **260** resource (weekend **160**) → 1 HK honor.

## Graveyards

Main A **1103** / H **1104** always. Per-tower: owner on capture; `TEAM_INVALID` when lost to neutral.

## Source

`mangos-tbc/src/game/BattleGround/BattleGroundEY.cpp`, `BattleGroundEY.h`
