# Outdoor PvP (SI, EP, ZM, TF, NA)

Same manager as Hellfire: `OutdoorPvPMgr` + `OutdoorPvp.*Enabled`. Hellfire: [instances-and-pvp.md](instances-and-pvp.md). `WORLD_STATE_ADD=1` / `REMOVE=0`. Do not invent GOs or world states.

```mermaid
flowchart TB
  enter[UpdateZone]
  ws[SMSG_INIT_WORLD_STATES]
  cap[HandleEvent capture GO]
  upd[SMSG_UPDATE_WORLD_STATE]
  enter --> ws
  cap --> upd
```

## Silithus (`OutdoorPvPSI`)

Zones **1377**; AQ **3428 / 3429 / 3478**. No capture-point events. Pickup GOs **181597** mound / **181598** geyser → spell **29519**, PvP on, despawn.

WS: Alliance gathered **2313**, Horde **2314**, max **2317** (`MAX_SILITHYST=200`).

Carry to team AT **4162** A / **4168** H → ++ counter, remove 29519, **29534** + honor **19** + Cenarion **609** rep **20**. Drop away from AT: **29533**. Team hits **200** → owns zone, counters 0, buff **30754**. Quests 9419/9422 credits **17090** / **18199**.

## Eastern Plaguelands (`OutdoorPvPEP`)

Zones **139**; Strat **2017**, Scholo **2057**. Four towers:

| Tower | GO | A/H progress | A→N / H→N | WS A/H/N |
|-------|-----|--------------|-----------|----------|
| Northpass | 181899 | 10699/10698 | 11151/11150 | 2372/2373/2352 |
| Crownguard | 182096 | 10705/10704 | 11155/11154 | 2378/2379/2355 |
| Eastwall | 182097 | 10691/10692 | 11149/11148 | 2354/2356/2361 |
| Plaguewood | 182098 | 10701/10700 | 11153/11152 | 2370/2371/2353 |

Banner GO **182106**. Counts **2327** A / **2328** H. Buffs Echoes of Lordaeron by count 1–4: A 11413–11415, 1386; H 30880, 30683, 30682, 29520.

Northpass → shrine 181682/181955. Crownguard → GY **927**. Eastwall → soldiers if Northpass same team. Plaguewood → spectral flight master **17209**. Honor **18** on objective. Quest doodads 17689/17690/17696/17698.

## Zangarmarsh (`OutdoorPvPZM`)

Zone **3521**; SSC/Steamvault/Underbog/Slave Pens **3607/3715/3716/3717**. Beacons:

| Beacon | GO | A/H prog | A→N/H→N | UI WS A/H/N | Map WS |
|--------|-----|----------|---------|-------------|--------|
| East | 182523 | 11807/11806 | 11814/11815 | 2558/2559/2560 | 2650/2651/2652 |
| West | 182522 | 11805/11804 | 11808/11809 | 2555/2556/2557 | 2644/2645/2646 |

Center banners 182529 N / 182527 A / 182528 H. Claim GY with battle standard **32430** A / **32431** H. GY WS 2648/2649/2647. Scout flag ready WS 2655/2656 A, 2658/2657 H. Tokens 32155/32158. Buff **33779** while owning GY **969** (also instance maps 545–548).

Own both beacons → scout flag; use center banner → GY + buff.

## Terokkar (`OutdoorPvPTF`)

Zone **3519**; Auchindoun instances 3789–3792. Five towers:

| Tower | GO | A/H prog | A→N/H→N | WS A/H/N |
|-------|-----|----------|---------|----------|
| West | 183104 | 12226/12225 | 12228/12227 | 2683/2682/2681 |
| North | 183411 | 12497/12496 | 12490/12491 | 2684/2685/2686 |
| East | 183412 | 12486/12487 | 12488/12489 | 2688/2689/2690 |
| SE | 183413 | 12499/12498 | 12492/12493 | 2694/2695/2696 |
| South | 183414 | 12501/12500 | 12494/12495 | 2691/2692/2693 |

Counts 2621/2622; contested mode **2620**. Own all 5 → lock 6 hours (`TIMER_TF_LOCK_TIME`), WS locked 2767/2768, timer digits 2512/2510/2509, deactivate tower GOs, buff **33377**. Expiry: unlock, towers neutral. Quests 11505/11506.

## Nagrand / Halaa (`OutdoorPvPNA`)

Zone **3518**, area **3628**. Banner GO **182210**. Win events 11504 A / 11503 H; progress 11821/11822.

WS: controlled A **2673** / H **2672** / N **2671**; siege 2676/2677. Guards max **15** (WS 2493/2491). Buff **33795**. Tokens 33005/33004. Credit NPC **24867**. GY **993**.

Capture → owner, buff, 15 guards, lock banner, faction vendors. Guard deaths: respawn timer **5 min** first or **1 h** if sieged. Guards 0 → under siege, unlock banner. Vendors A 18817,18822,21485–21488; H 18816,18821,21474,21484,21483. Guards 18256/18192.

## Source

`mangos-tbc/src/game/OutdoorPvP/OutdoorPvPSI.cpp`, `OutdoorPvPEP.cpp`, `OutdoorPvPZM.cpp`, `OutdoorPvPTF.cpp`, `OutdoorPvPNA.cpp` (+ headers)
