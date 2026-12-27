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

## NPCs that follow (CMaNGOS `FollowerAI`)

- Mist (938), Kerlonian (5321), Tooga (1560), Ringo (4491), Wandering Shay (2845) and Kernobee (2904) follow the player from the moment the quest is accepted, two yards beside them, at 8 yards a second, or walking when the player walks. A mounted player outruns them.
- Credit comes when the one they look for is within the range of the script; Kernobee has to reach the way out of Gnomeregan. After its last lines the NPC leaves.
- The group may be 100 yards away. When the player dies, the NPC follows a living member of the group within that range. Without one it leaves, and the quest fails; CMaNGOS lets the NPC leave without telling the player that the quest cannot be done any more.
- After a fight the NPC goes back to where that began and follows again.
- Kerlonian falls asleep after 10 to 45 seconds, and again 25 to 90 seconds after the Horn of Awakening. Ringo faints after 30 to 60 seconds, and again 60 to 120 seconds after Spraggle's Canteen. Shay wanders off after 30 seconds, and again 60 seconds after her bell brought her back. Horn and canteen reach 5 yards.
- Ringo lies on the ground while he waits; no table says so.

## Quests that are a fight

- The NPC stays where it is. Calvin Montague (590), Dashel Stonefist (1447), Tapoke "Slim" Jahn (1249, taken from Mikhail), Private Hendel (1324) and Overlord Mok'Morokk (1173) fight the player and give up at 15 to 30 percent of their health. No blow kills them before that, however strong the player is, and nobody can attack them afterwards.
- When the player dies or leaves, the quest fails at once and the NPC is ready for the next try. CMaNGOS does that for Dashel, Slim and Mok'Morokk only; with the others the quest stays in the log without a way to finish it.
- Deathstalker Faerleia (452) and the player meet four groups of the Pyrewood Council, 8 to 10 seconds after the last of the group before. The quest fails when she dies.
- The Second Trial (9686) begins when the player uses the Harbinger. Each champion comes 15 seconds after the one before fell. It fails when the player dies.
- Tervosh's part with Hendel is `creature_movement_template` 4967 with its scripts; the quest is done when his teleport reaches Hendel.
- Simplified: Slim's friend appears without the spell Call Friends; the council goes for Faerleia at once instead of walking up first.

## Quests in which the NPC holds out

- Bartleby (1640) is a fight as above: at 15 percent he gives up and the quest is done.
- Triage (6622 Hammerfall, 6624 Theramore): after 10 seconds, and then every 8 to 10 seconds with at most one patient left, there are two or three soldiers in the bunks with 75, 50 or 30 percent of their health. That lasts 43, 30 or 24 seconds. CMaNGOS takes 30 health a second, from health by level; `MinLevelHealth`, which this server uses, would give Theramore twice the time and Hammerfall half. A Triage Bandage saves one. Fifteen saved is enough, the sixth death is one too many.
- Counterattack! (4021): the banner completes the quest, not the battle, so Regthar keeps talking to everybody and nothing fails. A dead Kolkar is replaced after 10 seconds, a dead defender after 12, or after 1 when more than three others are gone too. After twenty dead Kolkar the warlord comes. The battle ends with his death or after 20 minutes; who still fights then stays a minute.
- The Balance of Light and Shadow (7622): five waves of 11 to 15 peasants walk from the road to Eris, eight archers shoot at them and now and then two or three footsoldiers come for the player. A wave comes when nobody of the last one is on the way any more. Fifty safe completes the quest, fifteen dead fails it. The group may be 150 yards away.
- On a way: Kanati (4966) meets three assassins, Belnistrasz (3525) does not fight back during the four and a half minutes of his ritual, and Sha'heen (10218) stops for two ambushes, two nexus terrors and Shadow Lord Xiraxis.
- Not built: Regthar's gossip option that starts the battle again (give up the quest and take it again), and The Cleaner, who comes for helpers of the priest.

## Code

`escort/EscortPlan` is the story of one quest, `escort/Escort` runs it, `escort/Trail` is the way of a follower, `escort/Escorts` holds those of a map. The plans are in `KalimdorEscorts`, `EasternEscorts`, `OutlandEscorts`, `Followers`, `Rivals`, `Triage`, `Counterattack` and `SafePassage`; 78 quests.

## Left out

- Not built: Taelan Fordring (5944) and Marshal Windsor (4322, 6403), who need scripts of other NPCs first, and the corrupted kitten that follows the player from the moonwell (4506).
- Simplified: Grark Lorkrub talks to everyone he is friendly to, as in the database; the shackles (4122) do not subdue him. Daphne Stilwell does not take a rifle in her hands; the enemies of Drijya come from the nearest trigger.

## Acceptance

`TP-SL34-798` to `807` and `809` to `815`, client 6.370 to 6.375 and 6.379 to 6.388.
