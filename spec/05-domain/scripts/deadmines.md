# The Deadmines

Map **36**, entrance trigger **78**. Sources: `scripts/eastern_kingdoms/deadmines/{deadmines.h,deadmines.cpp,instance_deadmines.cpp,boss_mr_smite.cpp}`. The other bosses are EventAI (`creature_ai_scripts`) and `dbscripts_on_creature_death`.

Rebuild: `org.tbc.world.instance` (`DeadminesInstance`, `MrSmiteAI`). Instance rules around it: [instances-and-pvp.md](../instances-and-pvp.md).

## Ids

| Creature | Entry | | Object | Entry |
|---|---:|---|---|---:|
| Rhahk'Zor | 644 | | Factory door | 13965 |
| Sneed's Shredder | 642 | | Mast room door | 16400 |
| Sneed | 643 | | Foundry door | 16399 |
| Gilnid | 1763 | | Iron Clad door | 16397 |
| Mr. Smite | 646 | | Defias Cannon | 16398 |
| Edwin VanCleef | 639 | | Smite's chest | 144111 |
| Defias Blackguard | 636 | | Mysterious Chest | 180024 |

## Instance script

| When | What |
|---|---|
| Rhahk'Zor dies | factory door opens and stays open; patrol guids 3600200, 3600201 appear |
| Sneed (not the Shredder) dies | mast room door opens; 3600202, 3600203 appear |
| Gilnid dies | foundry door opens; 3600204–3600206 appear |
| Cannon used, by hand or by Defias Gunpowder (item **5397**, spell **6250**, effect 59) | once per instance; 500 ms later the Iron Clad door goes to state **2** (alternative: blown out) |
| Door blown | Mr. Smite zone-yells text **1148** (sound **5775**); guards 3600148, 3600149 run and 3600150 walks to the door |
| 15 s after the first yell | text **1149** (sound **5777**) |
| Player enters with quest **7938** complete in the log | Mysterious Chest is there for one hour; otherwise it is not |

The patrols have `spawnMask` **0**: in the table, never placed by the map, only by the script.

Sneed's Shredder: death script 642 casts **5141** after 3.5 s, which puts Sneed on the ground.

## Mr. Smite (`boss_mr_smite`)

| Phase | Weapon | Buff on himself | Attack |
|---|---|---|---|
| start | the sword of his template | Nimble Reflexes **6433** | melee |
| below 66% | two axes (item **2183**) | Thrash **12787** | melee |
| below 33% | hammer (item **10756**) | Smite's Hammer **6436** | melee, Smite Slam **6435** |

Between two phases: Smite Stomp **6432** stuns everyone around him, he drops the phase buff, says his line, runs to chest 144111, kneels, takes the weapons, stands up and returns to his victim. He does not swing or chase meanwhile. Evade puts him back in the first phase.

The stomp also stuns companions, since they fight as party members.

## Not covered

Fleeing (EventAI action 25) is not implemented; the texts of rows that flee are left out so nobody announces a flight that does not come. Encounter bits are not saved to `instance.data`.

## Tests

`DeadminesInstanceTest` (`TP-SL10-010`–`028`).
