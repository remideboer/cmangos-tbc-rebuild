# A companion shifts, trains and recovers like a player

Rémi, 2026-12-29: companions equal to players: druid forms so that a bear can tank, trained weapon skill, and mana regeneration. The principle
(2026-12-27) is that a group with companions works as an alternative to a party of people. Choices marked (C) are by Claude.

## Forms

| What | Before | Now |
|------|--------|-----|
| Bear, cat, travel, aquatic, tree and moonkin form of a companion | an icon, nothing else | the shape, the claws, the armor, the health, the rage or energy and the talents of the form, as for a player |
| Threat of a bear | counted already | stays |
| Stances of a warrior companion | only the threat | what the stance does to damage and critical strikes counts too, and a change of stance costs rage |

- A companion changes form only when its player clicks the form on its bar. It never does so by itself, whatever its role or autocast (C), as with
  Defensive Stance.
- A second click on the same form ends it (C). A player does that with the same button.
- In a form it uses only the spells of that form. Maul needs a bear, and a bear does not heal.
- An ordered spell that does not fit an animal ends the form first, as the client does for a player. It stays out of the form until the next click.
- A spell that needs a form it is not in is refused with the message a player gets.
- The form stays through a dismissal and a login, like every other aura. Death ends it.
- A companion in an animal form does not sit on a mount; it runs along. That was so already.
- A warrior keeps using every ability in every stance (C): a companion does not choose its stance by itself, so Whirlwind would never be used.
- Frenzied Regeneration turns rage into health, for a companion and for a player. It did nothing before.
- A Hero as a companion keeps mana, rage and energy in every form, as a played Hero does.

## Trained skills

| What | Before | Now |
|------|--------|-----|
| Weapon skill and defense in every roll | always the maximum of the level | the skill of the character |
| Learning | only with a bow or gun | every blow given or taken can teach, with the chance of a player |

- A weapon counts at most 25 points below the maximum of the level (C), the same limit as for a weapon that nobody taught, and defense at most 10,
  because from 15 on a normal enemy lands crushing blows. A character that gained its levels as a companion has never trained, and would otherwise
  be useless from one day to the next.
- Ratings of gear still come on top. An animal fights with the maximum of its level.

## Regeneration

- The mana and health that spirit and intellect give follow the stats of now: with gear, talents and buffs. This was wrong **for players too**: they
  regenerated as if they were naked and without buffs. Players get the same repair, because 2.4.3 works that way.
- For a companion the stats of the buffs on its body count, and buffs that work on the regeneration itself, such as Mage Armor and Innervate.

- In a fight spirit gives mana too, once five seconds have passed without spending any, as in 2.4.3. Rémi chose this on 2026-12-29; since commit
  `9f527a5dd` a fight stopped it. Health from spirit still waits for the end of the fight.

## What stays as it was

- Enemies, own pets and totems.
- Which target and which spell of its bar a companion chooses.

## How

The aura of the form is on the body. `CompanionSheet` sees every tick whether the form of the body is another one than that of the character, and
`Forms.follow` changes the character while the sheet watches: what changes there goes to the body. `CompanionAppearance` shows the animal without the
flag that makes the client draw a copy of a player, and without weapons.

Tests: `CompanionFormsTest`, `CompanionSkillTest`, `SpiritRegenTest`. Client tests 6.484 to 6.488.
