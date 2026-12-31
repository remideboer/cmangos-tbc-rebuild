# Looting with companions

With companions out, the corpses of your own kills within 15 yards are looted every five seconds, without a click. (R) is a choice of
Rémi, (C) one of Claude.

- Every corpse is the player's (R, W-30). Until then the player and the companions took turns, a corpse each.
- The money of the corpse goes along with it (C).
- What does not fit in the bags of the player goes to the companions, in the order of their slots (C).
- Quest items stay open to everyone in the group (R): whoever still needs one gets it, by turns. Nobody waits for a turn of
  somebody who does not need it. With full bags it stays on the corpse. As before, what the player and the companions carry
  together counts for the quest of each of them.
- Gear that binds on pickup still goes to whom it helps most ([upgrades](companion-consumables-and-upgrades.md)). Other gear is the
  player's, who can give it to a companion.
- A looted beast can be skinned by anyone, whoever killed or looted it (R, D-115). First come, first served, as in 2.4.3.
- Nothing changes between players: a corpse that several players share follows [the rules of the group](group-loot.md).

Known gap, as before: a quest item only drops when the player has the quest too.

## Code

`loot/AreaLoot`, `CompanionLoot.Enable`. Tests: `AreaLootTest`, `TP-SL34-1334` to `1337`; `SkinAfterLootTest`, `TP-SL34-1344` and `1345`;
client tests 6.532 and 6.536.
