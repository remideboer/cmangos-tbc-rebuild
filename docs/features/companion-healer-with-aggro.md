# A healer that is attacked goes to the tank

Approved on 2026-12-30: a companion with the role Healer behaves as in an experienced group when an enemy goes for it. Continues
`companion-healer-stands-back.md`, whose rule "it stays and heals" now only holds without a tank or a safe place. Custom behaviour; players, own
pets and other roles do not change, except the tank below. Choices of Claude are marked (C).

## What the healer does, in this order

| Step | Rule |
|------|------|
| 1. Fade | a spell on its bar with autocast on that lowers its own threat, when it is ready. Recognised by the aura (Modify Total Threat on the caster), not by a list of spells |
| 2. To the tank | it runs to a safe place 10 to 14 yards from the tank, nearest to where it stands; from 8 yards on a place where it already stands will do (C) |
| 3. There | it stays, so that the tank or the player can take the enemy over |
| No living tank, or no safe place | as before: it stays and heals, and at 20 percent health it runs |

It is attacked when a living enemy has it as its target. A blow that hits everyone around does not count.

## The tank

Of the players in the group and the companions with the role Tank: whoever holds most enemies, of equals the companion. When nobody holds one any
more, the last one who did in this fight; else a living companion with the role Tank. A damage dealer is never the tank (C).

## A safe place

- no harmful patch on the ground (Blizzard, Consecration of an enemy) reaches it;
- it is 10 yards or more from every other enemy that fights, so out of reach of a blow, a Cleave and a Whirlwind (8 yards). This holds for every
  enemy, whether or not it knows such a spell (C);
- it is outside a spell that an enemy is casting around itself, when that reaches further than 10 yards (C);
- it is 20 yards or more from an enemy that sleeps;
- it can stand there, there is a way to it, and it sees the tank from it.

## Heals while an enemy is after it

| Moment | Heals |
|--------|-------|
| On the way | only for another friend at or below 40 percent; otherwise it keeps running |
| At the place | every heal with a cast time of at most 2 seconds; a longer one, or one for the whole group, only for someone at or below 40 percent. That includes the healer itself: with nothing smaller it would just die (C) |
| A cast that was under way | is finished (C) |
| Without a tank | heals are not limited (C) |

## No running up and down

- It keeps its place until another enemy comes within 8 yards of it, a patch falls on it, or the tank is more than 20 yards away.
- It looks for another place at most once in 3 seconds.
- With a tank and a safe place, it does not run away at 20 percent health; not after the enemy has left it either (C).

## The tank companion

- A companion with the role Tank and a taunt on its bar with autocast on uses it on an enemy that attacks a healer companion, when the taunt is
  ready. It walks up to that enemy when it is within 20 yards, and then goes back to the enemy of the group (C).
- Righteous Defense counts as a taunt; it is cast on the healer.
- It no longer taunts an enemy that already attacks itself: the taunt would not be ready when it is needed. While an enemy
  is after a healer, it saves the taunt for that one (C).

## Orders come first

Stay: Fade and heals, no step; a tank on Stay taunts only within range. Passive: nothing of this. An attack or a spell that the player ordered is carried
out first.

## Found on the way

Fade did nothing for a companion: the aura only counted for players. It now lowers the threat of the companion for ten seconds, as for a player.
And for players and companions the threat did not come back when Fade ended; in CMaNGOS it does (`HandleModTotalThreat`).

## Tests

TP-SL34-1176 to 1185, client tests 6.494 and 6.495.
