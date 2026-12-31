# Feature: everyone can wear everything, training makes it work

**Status:** built on 2026-12-26 on the branch `feat/free-equipment`, green in `mvn test`, not yet tested in the client.
Wish of Rémi, who approved the proposals, marked (P), the same day. Rules in short: `spec/05-domain/combat-and-threat.md`.
**Code:** `training/FreeEquipment` holds the rules and numbers. **Tests:** `TP-SL34-783` to `790`, client 6.358 to 6.363,
6.368 and 6.369, account `tester17`; the scripts are in `tools/client-e2e`.

## Setting

- `FreeEquipment.Enable` in `mangosd.conf`, with a checkbox on the Settings tab of the launcher. Read when the world starts.
- Off (P, default): the 2.4.3 rules of `content/EquipRules`, as in main today. Rémi's own conf gets it on.
- The numbers below are `FreeEquipment.*` keys in `mangosd.conf.dist`, so that the setup with characters up to level 10 can use other levels.

## Who can wear what

- Class, race, level and weapon or armor skill no longer refuse an item. This was the old behaviour that Rémi confirmed.
- Still asked: a free or fitting slot, unique, not in combat, profession, and the reputation rank. A weapon in the off hand
  still needs Dual Wield (P).
- Players and the characters behind companions follow the same rules. Creatures do not.
- A Hero keeps the present rules, including Battlecaster at 8, 17 and 35 (P).

## Weapons

A kind of weapon is *trained* when its spell is in the spellbook. The kinds a class starts with are trained.

| | Untrained | Trained |
|---|---|---|
| Skill cap | 5 | level x 5 |
| Chance of a skill point | one fifth of normal | normal |
| Critical hits, also of abilities with that weapon | never | normal |
| Bonus stats and "Equip:" lines of the weapon | half (P) | full |
| Damage range | full | full |

- Every weapon master teaches every kind of weapon to every class from level 1 (Rémi, 2026-12-27: "weapon master should be able
  to teach all weapons"). In 2.4.3 each master has a few kinds, so Woo Ping has no maces and nobody has wands.
- The list also gets Shield (9116). Each costs 1000 copper, and polearms ten times that, the prices of 2.4.3; what a master
  already has keeps its own price.
- That every master has every kind is a setting of its own, `WeaponMasters.TeachAll` ([deviation settings](deviation-settings.md)).
- The skill appears in the skill window the first time the weapon is held. A bow, gun, crossbow, thrown weapon or wand gives its
  Shoot or Throw button with it.
- Glancing blows do not increase.
- **Problem:** with the normal tables, skill 5 stops working while levelling. Against an enemy of the same level that can dodge and
  parry, seen from the front, nothing lands from level 15 on. At level 20 the miss chance alone is 57 percent.
  **Solution (P):** the sheet shows 5, but the tables count at most 25 points short. That gives 15 percent miss, 7.5 dodge and
  20 parry, against 5, 5 and 5 when trained: 42 percent of the blows fail instead of 15, at every level from 6.

## Shields

- The armor always counts in full, and so does the block value.
- Untrained: one fifth of the block chance (P). Training at a weapon master from level 1 (P) gives the normal chance.
- Mage, priest, warlock and druid cannot cast the magic of their class with a shield. Items, professions, a Hearthstone and
  the physical attacks of a druid still work. The client shows "You cannot cast with a shield before you learn War Caster." Rogue and hunter have only the lower block chance (P).
- **War Caster**, a feat at the class trainer from level 40, lets these four cast with a shield, with the hit penalty of armor
  one step too heavy (P), added to that of the armor itself. It costs 1 gold. The name is that of the D&D feat that does this; "Battlecaster" already belongs to the Hero.

## Armor

Cloth 1, leather 2, mail 3, plate 4. The standard of a character is the heaviest kind in its spellbook, so mail becomes
standard for hunter and shaman at 40, and plate for warrior and paladin. The heaviest piece worn decides (P), not counting shields.
Steps above the standard have the factors **2, 3 and 5**.

The penalty covers hit and crit, melee, ranged and spells, and the effect of spells (damage and healing, also over time).
Rémi chose the penalty times the factor. Example: 95 percent hit, 10 percent crit.

| | 1 step | 2 steps | 3 steps |
|---|---|---|---|
| Points of hit lost: 5 x factor | 10 | 15 | 25 |
| Crit divided by the factor | 5 | 3.3 | 2 |
| Effect of spells left | 90 percent | 85 percent | 75 percent |
| Hit in the example | 85 | 80 | 70 |

The other readings, dividing the hit chance itself by the factor, left 50 to 10 percent of the damage: nobody would wear it.

Training heavier armor than the class standard is not part of the first version (P).

## The client

- Install the client patch again (`content/install-client-patch.bat`). It gives War Caster (60001) a name, and shows the weapon
  skills to every class: without it the client leaves them out of the list of the trainer and the skill window.
- War Caster stands under the header Shield (D-91). A class trainer shows a spell only when `SkillLineAbility.dbc` of the client
  has a row for it, for the class and race of the player, with a skill line that `SkillRaceClassInfo.dbc` opens for them. The
  patch has that row for priest, mage, warlock and druid. A new spell for a class trainer needs `client.SkillLineAbility` too.
- The server tells the client that every kind of weapon and armor is fine, so nothing is red for its kind.
- That goes for the kinds without a skill too (D-111). The client looks up the kind before it lets anybody *use* an item
  (Wow.exe `005e49b0`), and trinkets, rings, necklaces and what is held in the off hand are kind 0 of armor. Relics are 7 to
  9, a torch is 14 of the weapons and a fishing pole 20. Without that bit it says "You do not have the required proficiency
  for that item." and sends nothing. A character of 2.4.3 has kind 0 and 14 from two spells named "Generic"; a Hero has not, so
  it hears of these kinds as well, whether the setting is on or off.
- The same function also refuses the use of an item for another class or race or a higher level, and no packet changes that. Such
  a trinket can be worn for its stats, but its "Use:" does not work. Read in the code, not seen in the game.
- Not known: whether the client refuses an item for level or class before it asks the server. Before `db5d8afb` the server
  asked nothing and everyone could wear everything, which suggests that it does not. TC-6.358 decides.

## Tests

Player-visible, with the setting on and off: a mage swings a sword from level 1, stops at 5/5, never crits, visits the weapon
master and then does; a mage with a shield is refused a Fireball, and casts it with War Caster; hit and crit on the character
sheet follow the armor; a companion follows the same rules.
