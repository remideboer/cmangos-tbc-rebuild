# The talents and racial traits of a companion count

Follows from the principle of Rémi (2026-12-27): a group with companions has to work as an alternative to a party of people. Comes on
top of [companion-gear.md](companion-gear.md).

## Goal

| What | Before | Now |
|------|--------|-----|
| Passive talents and racial traits: more health, stats, armor, crit, hit, damage, less damage taken | did nothing | count as for a player, from the moment it is summoned |
| Talents that change spells: shorter casts, lower costs, more damage | did nothing | count for the spells it casts |
| A weapon specialization | did nothing | counts for that weapon only |
| Passive "Equip:" lines of its gear that work like a talent | did nothing | count |
| Strength and agility of a buff | no attack power | attack power, damage and armor as for its class |
| Blessing of Kings and other buffs in percent | only of what other buffs gave | of its own stats too |
| Buffs of attack power in percent, and of ranged attack power | no damage | damage |
| Health and mana that buffs give | it did not recover them, and lost the mana again | it rests until they are full |
| Attack power of its gear in abilities that depend on it (Rupture, Bloodthirst) | not counted | counted |

A companion therefore has more health and hits harder than before, as far as its talents go.

## What stays as it was

- Players, enemies, own pets and totems.
- Talents that answer something (procs) and those that change threat: they worked already.
- Its running speed: it keeps up with its owner.
- The forms of a druid: a companion keeps its own shape, so talents that ask for a form do nothing.
- Its choices: which spell it casts, and that a tank does not choose Defensive Stance by itself.

## How

`CompanionSheet` keeps the sheet of the character behind the companion as that of a player: worn items, `Passives`, `SheetChances`,
`SheetAttackPower`. What changes on that sheet (health, mana, armor, resistances, weapon damage, haste) goes to the body. The other
modifiers stay on the character; `Creature` adds them to its own where the fight asks for them. The physical part of a damage bonus is in
the weapon damage, so it is not counted a second time.
