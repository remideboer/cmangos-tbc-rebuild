# Feature: a setting for each deliberate deviation from 2.4.3

**Status:** built on 2026-12-27, green in `mvn test`, not yet tested in the client. Wish of Rémi of the same day: deviations
from the standard under a checkbox on the Settings tab of the launcher, on by default; every weapon master teaches all weapons;
no limit on primary professions.
**Code:** `Deviation` (the settings), `training/PrimaryProfessions`, `training/FreeEquipment.offers`, `WorldSwitch.DEVIATIONS`
in the launcher. **Tests:** `TP-SL34-1013` to `1027` and `1036` to `1041`, client 6.445 to 6.450 and 6.456 to 6.463, account `tester31`.

Choices marked (C) are Claude's, because the wish left them open.

## Settings

All are read when the world starts. A key that is not in the file is on, so nothing in the game changes until a box is cleared.
`world.log` says `Setting: <key> is on` or `off` for each at every start.

| Key in `mangosd.conf` | On (default) | Off, as in 2.4.3 |
|---|---|---|
| `WeaponMasters.TeachAll` | every weapon master teaches every kind of weapon | each master teaches its own few kinds |
| `UnlimitedProfessions.Enable` | any number of primary professions | two |
| `StartingProfessions.Enable` | a new character knows Cooking, First Aid, Fishing and Riding (75), a hunter also Skinning | it learns them from a trainer |
| `CoinFromOre.Enable` | a smith turns ore and coal into copper at a forge | using ore does nothing |
| `QuestsWithoutLevel.Enable` | no quest asks for a level | `MinLevel` counts; up to seven levels ahead the giver has a grey mark |
| `LastingSeals.Enable` | a seal stays after Judgement | Judgement takes it, also from a companion |
| `CompanionLoot.Enable` | with a companion out, corpses within 15 yards are looted without a click, for the player first ([feature](companion-looting.md)) | the player loots by hand |
| `CompanionConsumables.Enable` | a companion drinks potions in need, and takes elixirs, scrolls and food that suit its role ([feature](companion-consumables-and-upgrades.md)) | it only eats and drinks when it is hurt or out of mana |
| `CompanionUpgrades.Enable` | a companion puts on better gear that it gets, and gear that binds on pickup goes to whom it helps most ([feature](companion-consumables-and-upgrades.md)) | gear stays in its bags; loot goes by turns |
| `CompanionSellJunk.Enable` | companions sell their gray items when the player opens a vendor ([feature](companion-consumables-and-upgrades.md)) | they keep them |
| `AllFlightPaths.Enable` | every flight master of the own side or a neutral one flies everywhere ([feature](all-flight-paths.md)) | only paths that the character has found |
| `CalmPace.Enable` | on foot a character runs at `CalmPace.Speed`, by default the 7 yards per second of 2.4.3 ([feature](calm-pace.md)) | 7 yards per second |
| `RunInCombat.Enable` | a character in walk mode runs as long as it is in combat ([feature](run-in-combat.md)) | it goes on walking |

The walking speed is a number, not a checkbox: `CalmPace.WalkSpeed`, by default the 2.5 of 2.4.3 ([feature](calm-pace.md)).

The launcher also has boxes for two older settings that stay off by default: `Hero.TrainerXp.Enable` and `WorldSim.Enable`.
`CrossFactionNeutral`, `HunterBeastControlSpells`, `FreeEquipment.Enable`, `TravelDonkey.Enable` and `Holidays.Enable` already
had one.

## Weapon masters

- Price 1000 copper, polearms ten times that, as in 2.4.3; a master keeps its own price for what is on its own list.
- With `FreeEquipment.Enable` the list is for every class from level 1, and has Shield.
- Without it the class still decides (C): a mage sees staves, swords, daggers and wands, and polearms ask for level 20.
  Teaching a mage maces would give it a skill for a weapon that it cannot hold.
- It has a setting of its own and not that of the free equipment, because it is useful without it.

## Primary professions

- The client disables Train when a row of the trainer list costs more places than `PLAYER_CHARACTER_POINTS2` has. The server
  never filled that field, so Train stayed grey for Apprentice Blacksmith (2020) at the armorsmiths and weaponsmiths (D-69).
- On: every row costs nothing (C). The client would otherwise ask for a confirmation with a text of its own, "You may only know
  two professions at any one time".
- Off: Apprentice in a primary profession costs one place. The third one is red and is refused. Unlearning gives the place back.
- A character that knows more than two when the setting is turned off keeps them all (C).

## No setting, and why (C)

| Deviation | Reason |
|---|---|
| 1000 XP per level, XP by color of the enemy or quest, 25 XP per discovery, XP not divided in a group | one whole: with the XP of 2.4.3 a level of 1000 XP takes a few enemies. Going back also needs the table `player_xp_for_level` |
| No level and no raid group for dungeons and raids (FR-INS-003) | the server has no check to turn on yet; it belongs with keys and attunement |
| Blessings and seals of 30 minutes, free Basic Campfire | in the client patch as well: with only the server changed the tooltip would be wrong |
| Extra starting spells of some races | only in the world database, and Rémi chose to keep them |
| One formula for Seal of Righteousness, Judgement 20271 at the trainer | too small, and a repair of what the client shows |
| A killed enemy stays away 12 times as long: kobolds in Northshire 36 minutes, not 3 | not code but data: `spawntimesecs` in the lab database. Rémi chose to keep it on 2027-01-01 (D-122) |
| The Hero class, companions | a character or a click decides, not the server |
