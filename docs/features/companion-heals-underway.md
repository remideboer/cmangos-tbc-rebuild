# Healers that see each other's heals

Seen on 2026-12-28 in a replayed chapel fight: three healing companions closed the same wound at the same moment and ran out of mana within
three minutes. The principle of Rémi (2026-12-27) is that a group with companions works as an alternative to a party of people, and
people do not all heal the same scratch.

The coordinator of the project chose this variant on 2026-12-28; Rémi has not decided on it yet. The alternatives were a friend of its own for
every healer, which leaves a tank under heavy blows with one healer, and no change.

## Goal

Before a companion with a heal chooses, it subtracts from every wound what others are about to heal.

| What | Rule |
|------|------|
| Whose heals count | the player, the others in the party and all their companions |
| Which heals count | those behind a cast bar that still runs; a group heal counts for everyone it reaches |
| How much | the average of the spell, without gear and without a critical heal, so rather too little than too much |
| A light wound | one healer closes it; another helps the next friend or saves its mana |
| A heavy wound | what is left after the first heal is still worth one: the second healer casts as well |
| A cast that ends early | no longer counts from the next moment on |

## What stays as it was

- The order in which friends are helped, and who is "in danger" (40% health or less): both look at the health of now.
- Heals over time that already tick, emergency heals such as Gift of the Naaru, and every order of the player.
- A heal that has begun is not stopped when the wound closes in the meantime.
- Players, enemies, and a group with one healer.

## Undo

Let `HealChoice.underway` return 0.

## Code

`spell/HealsUnderway`, `companion/role/HealChoice`, `companion/CompanionHealPolicy`. Tests: `CompanionHealsUnderwayTest`; client test 6.477.
