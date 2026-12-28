# A companion under blows

Follows from the principle of Rémi (2026-12-27): a group with companions has to work as an alternative to a party of people. What helps
a companion counts since [companion-gear.md](companion-gear.md); this is what hinders a player and did not hinder a companion.

Rémi chose this on 2026-12-28 ("Ja, net als bij spelers"), knowing that fights get harder, and without a setting to turn it off.

## Goal

| What | Before | Now |
|------|--------|-----|
| A blow while it casts | its cast bar ran on | the bar goes back a second, then 0.2 s less each time, never past its start |
| A blow while it channels | nothing | the channel gets shorter by the same times |
| A spell that ends at the first blow | was cast all the same | ends |
| Crushing blows of an enemy three levels higher or more | only on players | on companions and own pets too: 150 percent damage |
| Glancing blows on an enemy above level 10 | only by players | by companions and own pets too |

Concentration Aura on the companion and talents such as Burning Soul of the character behind it help it to keep its time, as they do for a
player. Damage over time delays nothing.

## What stays as it was

- Players, except for one thing: skill above the maximum of the level no longer takes away glancing blows. That is the rule of CMaNGOS
  (`Unit::CalculateEffectiveGlanceChance`) and was in our spec already.
- Enemies, and the casts of own pets such as the Firebolt of an imp: only players are pushed back in CMaNGOS.
- What a companion chooses to cast, and that a tank does not choose Defensive Stance by itself.

## Consequence

A caster that is being beaten heals and strikes less often, so a tank matters more. A companion that tanks a boss of a dungeon takes
crushing blows from three levels of difference on.

## Code

`entity/CastClock`, `spell/Pushback`, `spell/Channels`, `combat/MeleeTable`. Tests: `CompanionUnderBlowsTest`, `MeleeTableTest`;
client tests 6.468 and 6.469.
