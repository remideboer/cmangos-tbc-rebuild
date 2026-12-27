# Escort quests

## Purpose

An NPC walks with the player who took its quest, talks, meets ambushes, and decides whether the quest is done.

## Rules (CMaNGOS `npc_escortAI`)

- Accepting starts it (`Escorts.accepted`): the NPC loses its NPC flags, may get an escort faction and lose immunities, and walks after 2.5 seconds. In the middle of a fight it starts once that is over; CMaNGOS drops the escort then and leaves the player with a quest that nobody can finish.
- The way is that of `script_waypoint` (PathId 0), or a `waypoint_path` of which the database scripts bring part of the story. Points count from 1. A number that a `waypoint_path` leaves out keeps its place.
- During a fight it stands and fights; afterwards it goes back to where it left its way and walks on. Whoever kills its enemy, the NPC leaves the fight.
- Every second: with nobody of the group within 66 yards the quest fails and the NPC leaves. Otherwise it helps against what attacks a player, when its template may assist (type flag 0x1000).
- The quest fails for everybody of the group when the NPC dies, but not for those who had it done.
- Credit goes to the player who took it wherever they are, and to the group within 74 yards.
- After the last point it leaves and comes back after its respawn time, or at once where the script says so.
- Every quest with a plan waits for its NPC, also where `quest_template.SpecialFlags` does not say so (1144, 4770).
- With `CrossFactionNeutral` an NPC of the other team does not turn on the player it walks with.

## Code

`escort/EscortPlan` is the story of one quest, `escort/Escort` runs it, `escort/Escorts` holds those of a map. The plans are in `KalimdorEscorts`, `EasternEscorts` and `OutlandEscorts`; 56 quests.

## Left out

- Not built: Ranshalla (4901), Taelan Fordring (5944), Marshal Windsor (4322, 6403), Grark Lorkrub (4121), and NPCs that follow the player instead of leading: Kerlonian (5321), Tooga (1560), Ringo (4491), Mist (938), Wandering Shay (2845), Kernobee (2904).
- Simplified: Daphne Stilwell does not take a rifle in her hands; the enemies of Drijya come from the nearest trigger.

## Acceptance

`TP-SL34-798` to `802`, client 6.370 to 6.372.
