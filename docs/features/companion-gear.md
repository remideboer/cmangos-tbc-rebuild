# A companion is worth its gear and its stats

Rémi, 2026-12-27: crit and hit from gear must count for a companion; a group with companions has to work as an alternative to a party
of people.

## Goal

A companion is one of the player's own characters. In a fight its gear and its stats count as they do when the player plays it.

| What | Before | Now |
|------|--------|-----|
| Critical strikes, shots and spells | always 5 percent | from agility, intellect and ratings, as on the character sheet |
| Hit with weapons and spells, expertise | gear did nothing | the ratings count |
| Spell damage and healing | gear did nothing | the bonus of the gear counts |
| Armor and spell penetration | gear did nothing | counts |
| Haste | gear did nothing | the ratings speed up swings and casts |
| Dodge, parry and block | always 5 percent each | from agility, ratings, defense and shield; no parry or block for who cannot |
| Defense and resilience | gear did nothing | the ratings count |

Buffs on the companion count on top: Mark of the Wild gives crit through agility, and a trinket gives its rating.

## What stays as it was

- Players, enemies, and the own pets and totems of players follow the CMaNGOS rules.
- The weapon skill and defense of a companion are those of its character, within limits: [companion-parity.md](companion-parity.md).
- The behavior of a companion. Glancing and crushing blows and being pushed back while casting came later: see
  [companion-under-blows.md](companion-under-blows.md).

## How

The body of a companion is a creature; `Unit.holder()` gives the character behind it. `SheetChances` keeps the sheet of that
character up to date every tick, with the agility and intellect of the buffs on the body. `MeleeTable`, `MeleeAbility`, `SpellTraits`,
`Resistance`, `Armor` and `CritRules` read that sheet and add the auras of the body.
