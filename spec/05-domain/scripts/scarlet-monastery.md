# Scarlet Monastery

Map **189**, one map with four wings. Sources: `scripts/eastern_kingdoms/scarlet_monastery/{scarlet_monastery.h,instance_scarlet_monastery.cpp,boss_herod.cpp,boss_arcanist_doan.cpp,boss_mograine_and_whitemane.cpp}`. Vishas, Thalnos, Loksey, Fairbanks and the rares are EventAI (`creature_ai_scripts`); levers and the torch are `dbscripts_on_go_use`.

Rebuild: the four bosses in Lua, `content/bosses/scarlet_monastery/{herod,arcanist_doan,mograine,whitemane}.lua` ([lua-scripts.md](../../../docs/features/lua-scripts.md)); doors, trainees, pools, a lost fight and the Ashbringer in `org.tbc.world.instance.ScarletMonasteryInstance`. They talk by signals: Mograine tells the dungeon and the dungeon tells Whitemane `mograine_fallen`, he tells her `raised`, and the dungeon tells a survivor `alone`. Instance rules around it: [instances-and-pvp.md](../instances-and-pvp.md).

## Ids

| Wing | Entrance trigger | Boss (entry) | Object (entry) |
|---|---:|---|---|
| Graveyard | 45 | Vishas 3983, Thalnos 4543, one rare of 6488/6489/6490; Vorrel 3981 | |
| Library | 614 | Loksey 3974, Doan 6487 | |
| Armory | 612 | Herod 3975 | Herod's Door 101854 |
| Cathedral | 610 | Mograine 3976, Whitemane 3977, Fairbanks 4542 | Chapel Door 104591, Whitemane's door 104600, Secret Door 97700 |

The doors outside (map 0: Armory 101851, Cathedral 101850) keep their lock, the Scarlet Key.

## Instance script

| When | What |
|---|---|
| New dungeon | one of the three rares (`pool_creature` 46001); chests: 1 of 3 in the library, 2 of 4 in the armory, 1 of 4 in the graveyard |
| Vishas dies | Vorrel says **1376** |
| Herod dies | twenty Scarlet Trainees (6575) at 1939.18, -431.58, 17.09; the first says **2842**; each starts after 1–6 s, runs `script_waypoint` 6575 once and leaves 300 s after the last point |
| Trigger **4089**, alive, no GM, item **22691** carried, once | the chapel door opens, Whitemane leaves when she is not fighting, everyone of 3976, 4294, 4295, 4298–4303, 4540, 4542 who is not fighting gets faction 35 (also after a respawn), Mograine yells **12389** to the zone |
| After that a player within 15 yd of Mograine holds the drawn sword (aura **28282** pulses **28441** every 5 s) | relay **9001**, once |

## Herod (`boss_herod`)

| Action | First | Again |
|---|---|---|
| Rushing Charge **8260** on himself, **6194** | aggro | |
| Cleave **15496** | 7.5 s | 7.5–17.5 s |
| Whirlwind **8989**, **6534** | 14.5 s | 15–25 s |
| Enrage **8269**, **2384**, **6195** | 30% health, not behind a cast | once |

## Arcanist Doan (`boss_arcanist_doan`)

| Action | First | Again |
|---|---|---|
| Silence **8988** (20 yards) | 7.5 s | 15–22 s |
| Arcane Explosion **9433** (10 yards) | 1–3 s | 2.5–8.5 s |
| Polymorph **13323**, a random enemy that is not his victim | 15 s | 20 s |
| Arcane Bubble **9438**; 1 s later Detonation **9435** (5 s cast, 30 yards) with **6200** | 50% health | once |

No other spell and no swing while the bubble is up.

## Mograine and Whitemane

1. Mograine: **2847**, Retribution Aura **8990**, and every living 4299–4303 and 4540 within 80 yards joins. Crusader Strike **14518** 8.4 s, then 6–15 s; Hammer of Justice **5589** 9.6 s, then 7–18.5 s; Divine Shield **642** once below 50% after 40 s.
2. The first lethal hit leaves him one health. He plays dead: no cast, auras gone, attackers stop, sound **1326**, `IMMUNE_TO_NPC | UNINTERACTIBLE`, stand state 7. The players stay in combat with him. Door 104600 opens, Whitemane yells **2973** and runs to 1163.11, 1398.86, 32.53.
3. There, or when somebody attacks her on the way, she fights: Holy Smite **9481** from 25 yards or less, 0.1 s, then 2–3 s at range and 3.5–8 s in melee; Heal **12039** 10 s, then 13 s, on the friend within 50 yards that misses most; Power Word: Shield **22187** 15 s, then 22–45 s.
4. At 50%: Deep Sleep **9256**, she runs to Mograine, 3 s later Scarlet Resurrection **9232** (2 s) with **6532**, salute after 3.4 s, back in the fight after 5.7 s. Until then she cannot die.
5. The resurrection hits Mograine: 3 s later he stands up, says **6533**, casts Lay on Hands **9257** on her; 0.5 s later he roars, 2 s later he fights on with a new Divine Shield. From now on both can die.
6. Dominate Mind **14515** on a player after step 4: first after 5–10 s, then 20–30 s, with a chance of 1 in 51 every 100 ms.
7. Nobody left to fight during 2–6: both leave and are back after 30 s, the door shuts.

## Rebuild choices

- A wipe with one of the two dead: the survivor comes back after 30 s, the door stays open, and there is no second scene. In CMaNGOS Whitemane then stands behind a shut door and Mograine is gone for 12 hours.
- Dominate Mind needs a second enemy. A player alone would otherwise end the fight by it, because a charmed unit leaves the threat list.
- Scarlet Resurrection is cast again when something stops it.
- Whoever cannot cast now, because of another cast or the range, tries again after 0.5 s.
- Highlord Mograine (16440) stays 75 s. The 60 s of relay 9001 end just before "You are forgiven...", 26 s after a walk of 35 s.
- The pulse of the Ashbringer is a check of the dungeon script: the rebuild does not tick the second aura of a spell on a player.

## Not covered

- The Headless Horseman (Hallow's End only).
- CMaNGOS refuses Dominate Mind on a player far above its spell value (`SPELL_FAILED_HIGHLEVEL`). The rebuild has no such check; a level 70 resists the spell anyway.
- Encounter bits are not saved to `instance.data`.

## Tests

`ScarletMonasteryInstanceTest` (`TP-SL10-047`–`065`).
