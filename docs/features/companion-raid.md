# Raids, and a raid of ten for one player

Decision of Rémi (2026-12-27, S-19): a player alone may bring up to nine companions in a raid; outside a raid the most stays four. It
follows from the principle that a group with companions has to work as an alternative to a group of people. (C) marks a choice of Claude.

## Raids of players

A group stopped at five, also after it became a raid. It now follows CMaNGOS: forty players in eight parties of five.

- The first party with room gets who joins. The leader and assistants invite, remove, move people and mark targets.
- Party chat, auras and party spells stay in the party. Raid chat, the raid leader's color and raid warnings reach everyone.
- Ready check, main tank, main assist and `/roll` work. A roll was always the lowest number.
- Who leaves, leaves alone, and the first member online leads when the leader goes. Leaving used to end the group for everyone.
- Who logs out leaves a party, but keeps the place in a raid. Who loses the connection keeps it in both.

## A raid of ten with companions (custom)

- **Form raid** in the right-click menu of a companion, or `.companion raid on`, opens five more places. An account has ten characters, so
  a full account fills the raid.
- The player and the first four companions are the first party, the others the second (C). Auras, totems and party spells reach one
  party. Buffs and heals on one target reach everyone.
- **End raid**, or `.companion raid off`, sends the companions of the second party home.
- It is for one player. In a group with other players everyone brings up to four companions, that take no place in the raid (C). A raid of
  companions ends when another player joins.
- Save party remembers the raid, and Summon party forms it again. Play takes it along. After a login it is off.
- The client does not know that this is a raid: it shows no raid frames, only a second row of portraits.

Outside a raid nothing changes for companions, except that they also learn from a kill in a group with other players, as they do alone.

## Choices

- A dungeon for five does not refuse a raid: on this server players decide for themselves (FR-INS-003).
- Quests also count in a raid. CMaNGOS stops all but raid quests, unless `Quests.IgnoreRaid` is on (C).

## Missing

- A group of which nobody is online is forgotten; CMaNGOS keeps it in the database.
- Raid locks (S-3), and the raid frames do not get news about members who are far away unless the client asks.

## Code

`entity/Group`, `session/GroupHandler`, `session/GroupPresence`, `companion/CompanionService.setRaid`, `spell/PartyMembers`,
`content/addons/CompanionPartyBar`. Tests: `RaidTest`, `TP-SL34-878` and `990` to `999`; client tests 6.415 to 6.419. Loot: `group-loot.md`.
