# Shadowfang Keep

Map **33**, entrance trigger **145**, exit **194**. Sources: `scripts/eastern_kingdoms/shadowfang_keep/{shadowfang_keep.h,shadowfang_keep.cpp,instance_shadowfang_keep.cpp}`. Rethilgore, Razorclaw, Silverlaine, Springvale, Odo, Fenrus and Nandos are EventAI (`creature_ai_scripts`); the cell levers are `dbscripts_on_go_use`.

Rebuild: `org.tbc.world.instance` (`ShadowfangKeepInstance`, `ArugalAI`, `ArugalVoidwalkerAI`, `DefensiveAI`). Instance rules around it: [instances-and-pvp.md](../instances-and-pvp.md).

## Ids

| Creature | Entry | | Object | Entry |
|---|---:|---|---|---:|
| Sorcerer Ashcrombe | 3850 | | Courtyard door | 18895 |
| Deathstalker Adamant | 3849 | | Sorcerer's door | 18972 |
| Deathstalker Vincent | 4444 | | Arugal's door | 18971 |
| Arugal of the opening scene | 10000 | | Arugal's focus | 18973 |
| Rethilgore | 3914 | | | |
| Fenrus the Devourer | 4274 | | | |
| Arugal's Voidwalker | 4627 | | | |
| Wolf Master Nandos | 3927 | | | |
| Archmage Arugal | 4275 | | | |

## Instance script

| When | What |
|---|---|
| First player enters | after 3 s Vincent falls; 8 s later Arugal appears, speaks four lines (**1456**, **5680**–**5682**) and leaves; about 35 s in all, once per dungeon |
| Player asks Ashcrombe or Adamant for the door (option on their own menu while it is shut) | the prisoner walks `script_waypoint` to point 12 and opens it: Ashcrombe with spell **6421** after 5 s, Adamant by hand after 6 s. Ashcrombe vanishes (**6422**); Adamant runs on to point 31 |
| Rethilgore dies, both prisoners alive | Adamant says **1328**, Ashcrombe **1329** |
| Fenrus dies | Arugal (4275, untouchable) appears, yells **1435**, casts **6422**, the focus flashes, he leaves; four voidwalkers come |
| All four voidwalkers dead | sorcerer's door opens |
| The four wolves placed near Nandos (spawn z above 151.91) dead | Nandos yells **2086** and runs down to −170.6, 2182.45 |
| Nandos dies | Arugal's door opens |
| Vincent is beaten | he says **1458**, turns friendly and lies down again; he does not die |
| New dungeon | 30% the Deathsworn Captain, else the ordinary guard on the same walk (`pool_creature` 45001) |

The voidwalkers walk as one group: the first one alive follows `creature_movement_template` 4627, the others keep a yard from it. Dark Offering **7154** goes to the friend within 10 yards that misses most health, at least 290, and costs the giver 180 health.

## Archmage Arugal (`boss_arugal`)

He stays at 50 yards or less and does not walk to his victim while he can cast.

| Spell | First | Again | Target |
|---|---|---|---|
| Void Bolt **7588** | at once | 2.9–4.8 s | victim |
| Thundershock **7803** | 1 s | 30–38 s | everyone within 5 yards, only with the victim in melee reach |
| Arugal's Curse **7621** | 20–30 s | 20–35 s | a random enemy that is not his victim; nobody when he has one enemy |
| Shadow Port **7586**, **7587**, **7136** | 22–26 s | 48–55 s; 2 s from the upper ledge; 10–15 s when the roll gives the place he is on | himself, to `spell_target_position` |

The curse (auras 6 and 56) gives its target Arugal's faction and the model of a worgen for ten seconds. A player loses control of the character; a companion stops fighting.

## Generic behaviour that came with it

- Aura 56 shows the model of the creature in `EffectMiscValue`. Polymorph now shows its sheep from the database too.
- Effect 5 of a creature moves that creature to `spell_target_position` on its own map.
- Effect 56 of a creature summons a hostile creature, not a pet.
- `script_waypoint` path 0 is loaded per entry.

## Not covered

- A cursed unit stands still. CMaNGOS lets it fight for Arugal.
- The dummy effects of Forsaken Skills **7054** and Haunting Spirits **7057**.
- Ashcrombe is immune to NPCs from the start, as Adamant is in `creature_template`. CMaNGOS relies on walls for him.
- Encounter bits are not saved to `instance.data`.

## Tests

`ShadowfangKeepInstanceTest` (`TP-SL10-029`–`042`). `ArugalLuaTest` runs them again with the trial in Lua, `content/script-trials/arugal.lua` ([lua-scripts.md](../../../docs/features/lua-scripts.md)).
