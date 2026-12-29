# Healers that see each other's heals

Seen on 2026-12-28 in a replayed chapel fight: three healing companions closed the same wound at the same moment. The principle of Rémi
(2026-12-27) is that a group with companions works as an alternative to a party of people, and people do not all heal the same scratch.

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
| Who goes first | the healer with the most mana left, as a part of its maximum; so the work goes round |
| A cast that ends early | no longer counts from the next moment on |

## What stays as it was

- The order in which friends are helped, and who is "in danger" (40% health or less): both look at the health of now.
- Heals over time that already tick, emergency heals such as Gift of the Naaru, and every order of the player.
- A heal that has begun is not stopped when the wound closes in the meantime.
- Players, enemies, and a group with one healer.

## Measured

The chapel fight with the same three healers, ten times each (servertest, not the client):

| | Wins | Healers |
|---|------|---------|
| Before | 7 of 10 | none ran out of mana |
| Counting heals underway, by slot | 7 of 10 | two saved much mana, but the first one was at 10 percent or less after 167 to 247 seconds in 4 of 10 |

On 2026-12-29 by slot and by mana were replayed next to each other (servertest). The lowest mana of the three healers per fight, from the worst fight to the
best:

| Bar of the fighting companion | Order | Wins | Greater Heal | Flash Heal | Renew and shield | Fights with a healer at 10 percent or less |
|---|---|---|---|---|---|---|
| Mortal Strike and Whirlwind | by slot | 10 of 10 | 10-24% | 68-100% | 78-100% | 2 |
| | most mana first | 10 of 10 | 45-89% | 46-90% | 65-94% | 0 |
| The old bar | by slot | 13 of 20 | 10-67% | 0-100% | 81-100% | 6 |
| | most mana first | 8 of 20 | 52-77% | 53-82% | 58-89% | 0 |

The gain is in the mana, not in the fights won. The lost fights end after 300 seconds with Mograine alive: too little damage, not too little healing. 8 against
13 can be chance: the first ten gave 3 against 9, a repeat 5 against 4.

Whether the order slows the heals down was measured apart, in a simulation with the same blows for both orders (three healers of 2600, 1200 and 750 a
heal, a friend with 7000 health, 25 or 30 fights of at most three minutes each). The heals per minute, the healing per second and the lowest health of the friend are
the same within the noise:

| Damage per second | Order | Heals per minute | Healing per second | Lowest health, average |
|---|---|---|---|---|
| 300 | by slot / most mana | 17.3 / 17.4 | 288 / 288 | 66% / 66% |
| 400 | by slot / most mana | 19.9 / 19.8 | 383 / 384 | 54% / 52% |
| 500 | by slot / most mana | 21.8 / 21.8 | 469 / 468 | 29% / 27% |
| 1100, much mana | by slot / most mana | 47.1 / 48.0 | 1037 / 1035 | 6% / 6% |

## Undo

Let `HealChoice.underway` return 0, and let `CompanionBehavior.turns` leave the order of the slots.

## Code

`spell/HealsUnderway`, `companion/role/HealChoice`, `companion/CompanionHealPolicy`, `companion/CompanionBehavior.turns`. Tests: `CompanionHealsUnderwayTest`; client tests 6.477 and
6.479.
