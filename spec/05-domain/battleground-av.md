# Alterac Valley

Map **30**, `BATTLEGROUND_AV = 1`, zone **2597**. Team size from `BattlemasterList.dbc`. Queue/join: [battleground.md](../03-protocol/packets/battleground.md). Do not invent nodes.

**Win:** enemy reinforcements &lt; 1, **or** kill enemy general (Vanndar **11948** / Drek'Thar **11946**).

```mermaid
flowchart TB
  start[600 reinforcements]
  death[player death -1]
  cap[captain -100]
  tower[tower destroyed -75]
  mine[mine tick +1 / 45s]
  start --> death
  start --> cap
  start --> tower
  start --> mine
```

## Reinforcements / world states

Initial **600**. Near-lose **120** (warn + sound). Player death **−1**. Captain kill **−100**. Tower finish-assault **−75** to the **defending** team. Owned mine: **+1** every **45000** ms.

WS: Alliance score **3127**, Horde **3128**, show **3134** / **3133**.

## Timers

| Constant | ms |
|----------|-----|
| Assault (`BG_AV_CAPTIME`) | 240000 |
| First Snowfall claim | 300000 |
| Mine tick | 45000 |
| Mine reclaim to neutral | 1200000 |
| Banner interact range | 25 yd |

## Graveyards (nodes 0–6)

States: assaulted=0, controlled=1. WS quartet Ally / AllyGrey / Horde / HordeGrey.

| id | Name | Init | GY | WS |
|----|------|------|-----|-----|
| 0 | Stormpike Aid | A | 751 | 1325/1326/1327/1328 |
| 1 | Stormpike GY | A | 689 | 1333/1335/1334/1336 |
| 2 | Stonehearth GY | A | 729 | 1302/1304/1301/1303 |
| 3 | Snowfall | N | 169 | 1341/1343/1342/1344 + N **1966** |
| 4 | Iceblood GY | H | 749 | 1346/1348/1347/1349 |
| 5 | Frostwolf GY | H | 690 | 1337/1339/1338/1340 |
| 6 | FW Relief Hut | H | 750 | 1329/1331/1330/1332 |

Always: main Alliance GY **611**, Horde **610**. Controllable GY: owner when `CONTROLLED`; assault → `TEAM_INVALID` (spirit TP); capture complete → assaulting team.

## Towers (nodes 7–14)

No GY. Destroy on timer → marshal despawn, −75 enemy. 4 towers per team.

| id | Name | Init | WS |
|----|------|------|-----|
| 7 | Dun Baldar South | A | 1361/1375/1370/1378 |
| 8 | Dun Baldar North | A | 1362/1374/1371/1379 |
| 9 | Icewing | A | 1363/1376/1372/1380 |
| 10 | Stonehearth Bunker | A | 1364/1377/1373/1381 |
| 11 | Iceblood Tower | H | 1368/1390/1385/1395 |
| 12 | Tower Point | H | 1367/1389/1384/1394 |
| 13 | FW East | H | 1366/1388/1383/1393 |
| 14 | FW West | H | 1365/1387/1382/1392 |

Destroyed towers stay destroyed (not flip-defendable as living bunkers).

## Mines

Both start **neutral**. Kill boss → claim. Credit NPC **13796**. Revert to neutral after 20 min.

| id | Name | WS A/H/N | Leaders | Supplies GO |
|----|------|----------|---------|-------------|
| 0 Irondeep | North | 1358/1359/1360 | 11657 / 13078 / 13079 | 178785 |
| 1 Coldtooth | South | 1355/1356/1357 | 11677 / 13086 / 13088 | 178784 |

## Banners / quests

Tower GOs: 178925 A, 178943 H, 178940 A-cont, 179435 H-cont. GY: 178365 A, 178364 H, 179286 A-cont, 179287 H-cont. Snowfall 180418 (spell 24677). Event1 on GO = node id.

Credits: GY assault **13756**, tower **13778**. Boss kill spell **23658** (quests 7141/7142). Armor scraps upgrade GY defenders at 500/1000/1500.

Honor/rep (non-weekend / holiday): boss 4 honor / 350–525 rep; captain 3 / 125–185; tower destroy 3 / 12–18.

## Source

`mangos-tbc/src/game/BattleGround/BattleGroundAV.cpp`, `BattleGroundAV.h`
