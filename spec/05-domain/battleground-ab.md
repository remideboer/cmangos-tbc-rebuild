# Arathi Basin

Map **529**, `BATTLEGROUND_AB = 3`, zone **3358**. Team size from DBC. Queue/join: [battleground.md](../03-protocol/packets/battleground.md).

**Win:** resources ≥ **2000**. Near victory **1800**.

All five nodes start **neutral**. Capture time **60000** ms contested → occupied. Banner respawn delay **3000** ms.

```mermaid
flowchart LR
  n[neutral]
  c[contested 60s]
  o[occupied]
  n --> c
  c --> o
  o --> c
```

## Nodes

| id | Name | Neutral WS | Occupied A/H | Contested A/H | Banner GO | GY |
|----|------|------------|--------------|---------------|-----------|-----|
| 0 | Stables | 1842 | 1767/1768 | 1769/1770 | 180087 (23932) | 895 |
| 1 | Blacksmith | 1846 | 1782/1783 | 1784/1785 | 180088 (23936) | 894 |
| 2 | Farm | 1845 | 1772/1773 | 1774/1775 | 180089 (23935) | 893 |
| 3 | Lumber Mill | 1844 | 1792/1793 | 1794/1795 | 180090 (23938) | 897 |
| 4 | Gold Mine | 1843 | 1787/1788 | 1789/1790 | 180091 (23937) | 896 |

Team banners: A 180058, A-cont 180059, H 180060, H-cont 180061.

Status: Neutral=0, AllyCont=1, HordeCont=2, AllyOcc=3, HordeOcc=4.

Click: Neutral→Contested (60 s) · steal Contested (reset 60 s) · Contested→Occupied if previous was Occupied (**defend**, instant) · Occupied→Contested (owner bases −1, GY invalid).

## Resources

Tick interval ms by owned bases: `{0, 12000, 9000, 6000, 3000, 1000}`. Points per tick: `{0, 10, 10, 10, 10, 30}`. Cap 2000.

Honor every **260** resource (weekend **160**) → 1 HK honor. Rep every **160** / weekend **120** → +10 to faction **509** Alliance / **510** Horde.

WS: Ally resources **1776**, Horde **1777**, max **1780**, warning **1955**, occupied bases **1779** / **1778**.

## Graveyards

Per-node GYs: team when **occupied**; `TEAM_INVALID` when contested/neutral. Exit bases A **898** / H **899** enabled at door open. Inside starts A **890** / H **889** linked pre-start, **disabled** at door open.

## Quests

Occupy ≥4: spell **24061** (8114/8121). ≥5: **24064** (8115/8122).

## Source

`mangos-tbc/src/game/BattleGround/BattleGroundAB.cpp`, `BattleGroundAB.h`
