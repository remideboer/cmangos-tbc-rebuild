# Loot of a group

Only the player who hit an enemy first could take what it left, a roll was about a sword that did not exist, and the master looter
handed out that same sword. It follows CMaNGOS (`Loot`, `GroupLootRoll`) now. (C) marks a choice of Claude.

## Rules

- Who is within 74 yards when the enemy dies shares it. Nobody else near: it stays the loot of one player.
- **Group loot** is the default, with a threshold of green. The other methods of the client work too.
- Below the threshold the players take turns. What the one whose turn it is leaves, is for everyone.
- From the threshold up the first look starts a roll: a minute for need, greed or pass. The highest need wins, else the highest greed.
  Nobody waits for who is not online. What everyone passes on is for whoever comes first.
- **Need before greed** offers need only to who can use the item. With free equipment on that is everyone.
- **Master loot:** the master hands out what is good. Without the master near it is group loot.
- A winner with full bags keeps the right to it.
- Money is shared equally, except with free for all.
- Quest items show only to who needs them. Items marked so give one to each.
- A kill counts for the quests of everyone who is near and alive. It used to count for one player.
- Who skins an animal takes the hide.

## Companions (custom)

Companions do not roll, and their player gets no extra share (C). They pick up loot ([looting](companion-looting.md)), but not from a corpse that several
players share, because that would pass by the turns (C). Alone, with a raid of companions too, nothing changes.

## Missing

Chests are still for who opens them, also the 58 kinds with `groupLootRules`.

## Code

`loot/SharedLoot`, `loot/LootRoll`, `loot/LootReceipt`, `content/LootTables`. Tests: `GroupLootTest`, `TP-SL34-1000` to `1012`; client
tests 6.436 and 6.437, two clients.
