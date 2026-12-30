# A healer stays behind in a fight

Seen by Rémi in the client on 2026-12-29 (D-92): after pressing 1 on the enemy the healers walk up to it as well, get beaten, and fall one by
one. Measured in the chapel on build `c225acd`: three priests with only heals stood at 1.4 to 1.9 yards of Mograine and gave 65 blows.

Cause: the enemy of the player is the enemy of every companion, and only a ranged attack spell on the bar kept one at a distance. The role did
not count.

## Who

A companion with the role Healer and no attack on its bar that it uses by itself: no damage, no damage over time and no Judgement. Choices of
Claude are marked (C).

| What | Rule |
|------|------|
| Blows | it is in the fight, so it does not sit down to drink, but it neither walks up to the enemy nor swings |
| Distance to the enemy | with an engaged enemy within 10 yards it runs to a place 18 yards from the enemy of the group (C) |
| Which place | nearest to its own side; it can be walked to, it sees the friend under attack, that friend is within reach of its heals, and no enemy that is not fighting yet stands within 20 yards of it (C) |
| No such place | it stays where it is |
| An enemy is after the healer itself | with a tank in the group, see `companion-healer-with-aggro.md`; otherwise it stays and heals: running would only take the enemy along (C) |
| Distance to the group | the friend that most enemies hit, or else the player, stays within 90 percent of the reach of its longest heal and in sight; otherwise it walks there until 75 percent (C) |
| Heal or walk | a heal always goes first |
| Attack ordered on the pet bar or with `/petattack` | it goes and fights, until that enemy is dead or the order Follow, Stay or Passive; after Follow it comes to the player, as every companion does |
| Attack spell ordered with a click | it comes within range of the spell, casts it, and stays back again |
| Order Stay | it does not walk at all |

## A friend behind a corner

This one is for every healer, also with an attack spell on its bar, unless it was ordered to attack or to stay.

A heal without line of sight was skipped without a word, and nobody else got one either as long as the hidden friend came first. Now a wound that the
healer does not see does not count in the choice, so a friend in sight is healed. With nobody in sight to heal, and a friend out of sight or out of
range who needs one, the healer walks towards that friend until it sees them. A walk of more than 100 yards is not made.

## What stays as it was

- Healers with an attack on the bar: a priest with Smite still casts from range, a paladin with Judgement still stands beside the enemy.
- Every other role, own pets, and what a companion does outside a fight.
- A companion below 20 percent health runs, healer or not.
