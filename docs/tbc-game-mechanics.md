# TBC 2.4.3 game mechanics reference

This document collects the most relevant formulas and mechanics for original The Burning Crusade (TBC, patch 2.4.3), with a focus on the rules that matter for character progression and combat simulation.

> Scope note: this is a practical reference derived from the project’s own TBC implementation and the WoWpedia "Formulas and game mechanics" category. It is intended for TBC-era rules, not later expansions.

## 1) Exact health formula used in this project

The implementation in the server matches the classic TBC rule: health is the class base health at the level plus a stamina bonus.

From `tbc-server/tbc-world/src/main/java/org/tbc/world/entity/Player.java`:

```java
/** CMaNGOS Unit::GetHealthBonusFromStamina: first 20 stamina 1 hp each, then 10 hp per point. */
static int healthBonusFromStamina(int stamina) {
    int base = Math.min(stamina, 20);
    return base + (stamina - base) * 10;
}
```

And the max health is computed as:

```java
setInt(UpdateFields.UNIT_FIELD_MAXHEALTH,
        createHealth + healthBonusFromStamina(createStats[2]));
```

So the effective formula is:

```text
max_health = base_health_at_level + healthBonusFromStamina(stamina)

healthBonusFromStamina(stamina) = min(stamina, 20) + (stamina - min(stamina, 20)) * 10
```

That means:

- the first 20 stamina gives +1 HP each
- every stamina beyond 20 gives +10 HP each

Example:

```text
base health = 29
stamina = 23
bonus = 20 + 3 * 10 = 50
max health = 29 + 50 = 79
```

This matches the test expectation in the project and is the exact TBC formula used by the rebuild.

The base-health table is in `tbc-server/tbc-world/src/main/java/org/tbc/world/content/LevelStats.java` using the class/level rows from `player_classlevelstats`.

---

## 2) Related stat formulas

### Mana from intellect

The project also includes the equivalent mana formula:

```java
/** CMaNGOS Unit::GetManaBonusFromIntellect: first 20 intellect 1 mana each, then 15 per point. */
static int manaBonusFromIntellect(int intellect) {
    int base = Math.min(intellect, 20);
    return base + (intellect - base) * 15;
}
```

So:

```text
max_mana = base_mana_at_level + manaBonusFromIntellect(intellect)
```

- first 20 intellect gives +1 mana each
- each intellect past 20 gives +15 mana each

---

## 3) TBC-era formulas and mechanics from the WoWpedia category

The WoWpedia "Formulas and game mechanics" category is a good reference set for original TBC-era rules. The entries relevant to this project and to general TBC combat math include:

### Health regeneration

- Out of combat: health regenerates over time as a percentage of maximum health.
- During combat: no health regeneration normally occurs, except for specific exceptions such as Troll racial regeneration.
- Items or effects that grant "Health Regeneration" can restore health even in combat.

Source pages:
- `https://wowpedia.fandom.com/wiki/Health_regeneration`

### Mana regeneration

- Mana regeneration is made of two parts: combat regen and spirit regen.
- In combat, characters normally regenerate only combat mana regen.
- Out of combat, the full regen value applies.
- For healers, spirit-based mana regen is especially important.
- The article notes that in TBC-era mechanics, spirit and intellect contributed to mana regeneration, and healer specs could keep a portion of spirit regen in combat via Meditation.

Source pages:
- `https://wowpedia.fandom.com/wiki/Mana_regeneration`

### Attack power

Attack power increases the damage from auto-attacks and many abilities via a coefficient.

The classic formula for auto-attacks is described as:

```text
Weapon Damage = (Weapon DPS + AP/14) * Weapon Speed
```

For off-hand attacks:

```text
Offhand Damage = [(Weapon DPS + AP/14) * Weapon Speed] / 2
```

This is the practical TBC-era rule reflected in the page on attack power.

Source pages:
- `https://wowpedia.fandom.com/wiki/Attack_power`

### Dodge

Dodge is a form of melee avoidance. It is affected by:

- class base dodge
- Agility
- dodge rating
- diminishing returns

General structure:

```text
Dodge percent = b + t + Ab + d
```

Where:

- `b` = base dodge
- `t` = dodge from talents
- `Ab` = dodge from base agility
- `d` = diminished dodge from gear/rating

Source pages:
- `https://wowpedia.fandom.com/wiki/Dodge`

### Spell critical strike

Spell crit chance is driven by:

- Intellect
- class-specific constant
- critical strike rating
- talents and buffs

The general TBC-era style is:

```text
crit chance % = (intellect / constant) + class constant + (crit rating / rating conversion)
```

The page also notes that a spell crit typically deals 200% damage for most classes, with class-specific exceptions and elemental-heavy specs having different multipliers.

Source pages:
- `https://wowpedia.fandom.com/wiki/Spell_critical_strike`

### Defense and mitigation

The category also includes broader combat and defensive formulas such as:

- Armor
- Block
- Avoidance
- Parry
- Miss / hit
- Spell hit
- Threat
- Aggro

These are all part of the original TBC combat system, and they were commonly modeled with separate rating-to-percent conversions and class-specific caps.

Source pages:
- `https://wowpedia.fandom.com/wiki/Defense`
- `https://wowpedia.fandom.com/wiki/Armor`
- `https://wowpedia.fandom.com/wiki/Block`
- `https://wowpedia.fandom.com/wiki/Parry`
- `https://wowpedia.fandom.com/wiki/Threat`

---

### Armor, crit and avoidance in this server

- Every physical hit loses armor: `armor / (armor + 400 + 85 x level)`, or `467.5 x level - 22167.5` instead of
  `400 + 85 x level` for attackers of level 60 and up, at most 75%.
- Creature armor is `creature_template_classlevelstats.BaseArmor` for its level and class times `ArmorMultiplier`,
  or the `Armor` column where that row is missing. `Rate.Creature.Armor` (default 1, 0 turns it off) scales it;
  put it in `conf/local-mangosd.conf`.
- A player's crit is `gtChanceToMeleeCritBase` plus agility times `gtChanceToMeleeCrit` of class and level; dodge
  follows from the same ratio. Parry and block are 5% once learned, block only with a shield. Item ratings are not
  counted, and the Hero uses the class that `LevelStats` maps it to.
- Reactive buttons (Revenge, Overpower, Kill Command) stay lit for 4 seconds, Victory Rush for 20. A Hero gets
  all of them, because it can learn all of these abilities.

## 4) Notes for implementation

For this server rebuild, the most important formulas are the exact ones that map to the project’s logic:

- health: `base_health + stamina bonus`
- mana: `base_mana + intellect bonus`
- both are computed with the classic TBC scaling and capped for the first 20 points before the higher conversion rate kicks in

That is the part that is grounded in the actual code and tests, and it is the reliable source for a TBC 2.4.3-era character model.

---

## 5) Reference list

- `https://wowpedia.fandom.com/wiki/Category:Formulas_and_game_mechanics`
- `https://wowpedia.fandom.com/wiki/Health_regeneration`
- `https://wowpedia.fandom.com/wiki/Mana_regeneration`
- `https://wowpedia.fandom.com/wiki/Attack_power`
- `https://wowpedia.fandom.com/wiki/Dodge`
- `https://wowpedia.fandom.com/wiki/Spell_critical_strike`
- `https://wowpedia.fandom.com/wiki/Defense`
- `https://wowpedia.fandom.com/wiki/Armor`
- `https://wowpedia.fandom.com/wiki/Block`
- `https://wowpedia.fandom.com/wiki/Threat`

This set is enough to ground a TBC-era combat logic doc without mixing in later expansions.
