# Combat and threat

## Purpose

Melee auto-attack, hit-table math, threat tables, evade, death, tagging for loot.

Actors: players and creatures; A-SYSTEM for corpse decay.

## Invariants

- A unit in combat has a threat list **or** a player victim; leaving combat clears it (except forced flags).
- Creatures evade if leashed / timed out (`creature_template` Leash, Pursuit). CMaNGOS `CombatManager`: pursuit (default 15 s, reset on direct damage) then `LeashRadius` 30 yd from last refresh, but not in dungeons and raids; template Leash is from combat-start. Outdoor template Leash **0** still hard-leashes at **90** yd from combat-start (CMaNGOS comment “drop combat”; a hitting chase cannot cross the map). Unreachable chase (`SelectHostileTarget`) starts a 10 s evade timer — incoming melee is `MELEE_HIT_EVADE` — then `EnterEvadeMode`. Evading creatures do not `MoveInLineOfSight` re-aggro until they finish home.
- Aggro, evade, and death can fire EventAI ([scripting-plugin-contract.md](scripting-plugin-contract.md)).
- Only the tagging player/group may loot (except FFA rules, skinning).
- Players do not “evade”; they leave combat when no hostiles and no recent damage.
- Melee auto-attack uses **one sequential roll** (`urand(1, 10000)`), not independent rolls per outcome.

## Domain types and state

| Type | Role |
|------|------|
| `CalcDamageInfo` | one swing: attack type, schools, `totalDamage`, `hitOutCome` |
| `MeleeHitOutcome` | miss / dodge / parry / block / glance / crit / crush / normal / evade |
| `ThreatManager` | per-creature float threat per attacker |

Skill cap: `GetSkillMaxForLevel = level × 5`. Creatures use `GetUnitMeleeSkill = level × 5` for both weapon and defense. Players use `GetSkillValue` vs NPCs; vs players they take `max(skill, skillMax)` plus ratings.

## Auto-attack

When auto-attack is on and victim is in melee range (with leeway if moving) **and** the attacker `HasInArc` the victim (`2π/3`, CMaNGOS `UpdateMeleeAttackingState`): on each mainhand/offhand timer, roll the hit table, apply damage, add threat, send `SMSG_ATTACKERSTATEUPDATE`. Bad facing: `SMSG_ATTACKSWING_BADFACING`, swingError retry **100 ms**, no damage. Height counts for the reach of a player and of whatever a player controls, as in the client. For a creature it does not in CMaNGOS (`Unit::CanReachWithMeleeAttack`), which lets it strike through a floor. Here, on purpose (D-101), nobody but the player strikes at a victim more than 3 yards plus both combat reaches higher or lower (`CREATURE_Z_ATTACK_RANGE_MELEE`), nor, from 3 yards on, through a floor (`MotionMaster.onLevelWith`). Creatures out of melee **chase** (`ChaseMovementGenerator`) and do not swing; `UpdateMeleeAttackingState` swingError retries in **100 ms** (not a full `BASEATTACKTIME`). They do not `AttackStop` merely for range — combat continues until evade / empty hostiles.

When the server ends the attack of a player by itself (`Unit::AttackStop`, for instance in `TakeCharmOf`), the own client gets `SMSG_CANCEL_COMBAT` and everybody near `SMSG_ATTACKSTOP` (`combat/AttackEnd`). Without the second one the 8606 client thinks that it still attacks, and `/startattack` does nothing. Fear, Polymorph and stuns do not end the attack.

Range: `ATTACK_DISTANCE` 5 yd + combat reach + `MELEE_LEEWAY` when moving. Damage: `frand(UNIT_FIELD_MINDAMAGE, UNIT_FIELD_MAXDAMAGE)` (offhand/ranged fields for those attacks).

Armor (`Player::UpdateArmor`) counts two for each point of agility, buffs and curses included.

Attack power (`Player::UpdateAttackPowerAndDamage`, here `SheetAttackPower`): per class from level, strength and agility, per form for druids; every 14 points add 1 damage per second of weapon speed to `UNIT_FIELD_MINDAMAGE`/`MAXDAMAGE`. The off hand deals half (`UNIT_MOD_DAMAGE_OFFHAND` starts at 0.5). Shots use the ranged attack power with the bow's speed. Class 6 (Hero, custom) has no rule and gets none.

Helpless: a player, companion or pet that is stunned, confused, feared or pacified deals no blow, and a player loses the swing that was due (`AttackerStateUpdate`, `UNIT_STAT_CAN_NOT_REACT`). `Unit::CastStop` at the start of such a state also ends Auto Shot and Shoot.

Absorb: a swing passes the victim's school-absorb auras before health (`CalculateDamageAbsorbAndResist`); the packet carries `HITINFO_ABSORB` **0x20** and the amount. A shield without anything left ends.

Resistance (`combat/Resistance`, `spell/SpellResists`): percent = `resistance / max(5 × attacker level, 100) × 75`, at most 75, less spell penetration; a creature above the attacker adds 0.4 per missing point of skill, for damage only. Before shields, one roll takes 0 to 4 fifths of magic damage (table in `Unit.cpp`); above 54 % a direct hit always loses one. A spell whose damage and other effects share a target ("binary", such as Frostbolt) lands whole or not at all. The hit roll of a spell of `DmgClass` 1: 4 % base, 1 % per level for two levels, then 11 % (against players and pets 7 %), less spell hit, at least 1 %, plus resistance and the auras against its dispel type or mechanic; every failure is `RESIST`. White swings of a creature with a `DamageSchool` ignore armor, use that school for shields, immunity and resistance, and carry `HITINFO_RESIST` **0x40**.

## Hit table (one roll)

`RollMeleeOutcomeAgainst` (`Unit.cpp`). Evade mode → `MELEE_HIT_EVADE`. Else build a `Die` whose sides are percents stored as `round(chance × 100)` (so 5.00% = 500 of 10000).

Walk sides in this order; first side whose cumulative chance covers the roll wins; leftover is **hit**:

1. miss
2. dodge (if victim can react and dodge)
3. parry (if can parry; **never** on ranged)
4. block (if can block this school)
5. glance (player/pet vs NPC whose **level > 10**)
6. crit
7. crush (NPC vs player/pet only)
8. hit (default)

**Rage from damage taken** (`Player::RewardRage`, `spell/DamageRage`): a warrior, a bear, a Hero and a companion of that kind get `damage / conversion * 2.5` rage from every blow, spell and tick of somebody else, with `conversion = 0.0091 * level² + 3.2256 * level + 4.2653`; 1.3 times as much with Berserker Rage. What a shield absorbs gives nothing, what it blocks does. CMaNGOS leaves the extra damage of a critical or crushing blow out; here all health lost counts, as in `rewardRageFromHit`.

**Abilities** (`Unit::MeleeSpellHitResult`, `combat/AbilityTable`, `spell/MeleeAbility.stopped`): every melee ability or shot that harms its target rolls once for miss, resist, dodge, parry and full block, also one without damage of its own: Sunder Armor, Rend, Rupture, Kidney Shot, Stormstrike, Mutilate before its two strikes, stings, and the same spells of enemies and of weapons (the Rend of a Bloodrazor). Resist is only what the victim has against the mechanic (stun) or the kind (poison). A shot can only miss or be resisted. No roll with `SPELL_ATTR_EX3_NO_AVOIDANCE`, no miss with `ALWAYS_HIT`, no dodge, parry or block with `SPELL_ATTR_NO_ACTIVE_DEFENSE`. An avoided ability starts the fight, gives 80 percent of the rage or energy back where the spell says so, and a finishing move keeps its combo points.

Sitting player who can be crit: miss still rolls; crit chance is forced to 100% of the remaining table (die crit slot = 10000).

If the stacked percents exceed 100%, later outcomes are squeezed off the table.

```mermaid
flowchart TB
  swing[weapon timer]
  die[urand 1 to 10000]
  miss[miss]
  dodge[dodge]
  parry[parry]
  block[block]
  glance[glance]
  crit[crit]
  crush[crush]
  hit[hit]
  swing --> die
  die --> miss
  miss --> dodge
  dodge --> parry
  parry --> block
  block --> glance
  glance --> crit
  crit --> crush
  crush --> hit
```

## Formulas (percent, clamped 0–100 unless noted)

`difference` signs: dodge/parry/block/miss use **defense − attacker weapon skill**. Crit uses **attacker skill − defense**.

Base victim avoid (creatures): dodge/parry/block each start at **5%** (`GetDodgeChance` / parry / block). Players use rating/stat fields (`m_modDodgeChance`, …) with **no** extra +5. If that base is `< 0.005`, that outcome is 0 (incapable).

**Miss** (`CalculateEffectiveMissChance`): victim base **5%** melee (totems 0). Dual-wield white swing: **+19** (skipped if a next-melee-swing spell is queued). Skill: vs player/pet, `× 0.04` per point of (defense − skill). Vs NPC, if difference `> 0`: first 10 points at 0.1 each, then extra `0.2` per remaining point plus `factor 0.4` on the leftover difference (pre-WotLK yellow-mob miss). Subtract attacker hit %. Floor **0** unless magic-class ability or `difference > 10` (floor **1**).

**Dodge** (`CalculateEffectiveDodgeChance`): base + `(defense − skill) × factor`. Factor **0.04**; NPC victim with positive difference: **0.1**. Minus attacker expertise. Aura `SPELL_AURA_MOD_ENEMY_DODGE`.

**Parry:** same as dodge, but if NPC and difference `> 10`: factor **0.6**, else if `> 0`: **0.1**. Ranged: 0. "NPC" is a creature that no player controls; pets and companions count as players here. A totem is never missed and does not dodge, parry or block (`Totem.cpp`); extra flags 0x4 and 0x10 switch off parry and block.

**Block:** same skill term with factor **0.04**; NPC **does not** gain bonus from positive difference (`factor = 0`). Partial block subtracts `GetShieldBlockValue`; full block if that ≥ damage.

**Glance** (player, companion or pet vs NPC level **> 10**): `10 + (defense − cappedWeaponSkill)`, or caster-wand-users below 30: `level + (defense − skill)`. Damage: multiplier rolled between lowEnd and highEnd. Non-caster bases 1.2 / 1.3; casters 0.9 / 0.6; then `−0.03 × difference` / `−0.05 × difference`; highEnd in `[0.20, 0.99]`, lowEnd in `[0.01, min(maxLowEnd, highEnd)]`.

**Crit** (`CalculateEffectiveCritChance`): attacker crit % (creatures **+5** base; players from `m_modCritChance`). Vs NPC, weapon skill **does not** raise crit (`GetSkillMaxForLevel` instead of weapon skill); factor **0.2** per (skill − defense) — **−1% crit per NPC level above**. Vs player: factor **0.04**. Melee crit damage: **2×** (`GetCritMultiplier` without a spell), then victim resilience taken-multiplier. Cannot go below the non-crit amount.

**Crush** (NPC that no player controls vs player, companion or pet): if `weaponSkill − min(defense, victimSkillCap) ≥ 15`: chance `(2 × deficit) − 15`. Damage **150%**.

**Daze** (NPC that no player controls vs player or companion): a white swing in the back that does damage may cast Dazed (1604): half speed for 4 s, and effect 108 takes the mount away. Chance `20` from victim level 30, else `0.65 × level + 0.5`, plus `(weaponSkill − defense) × 0.16`, between 0 and 40. In the back: the attacker is outside the front half circle of the victim and has the victim in its own (`Unit::CalculateEffectiveDazeChance`, `WorldObject::IsFacingTargetsBack`). CMaNGOS dazes only players; our companions count as players.

Auras/ratings (hit taken, expertise, resilience) stack on top; do not invent extra terms.

## Threat

Only units that `CanHaveThreatList` (creatures) keep a list. `HandleDamageDealt`: `threat = damage × GetSpellThreatMultiplier(spell)` (white melee: multiplier 1). `AddThreat` → `ThreatCalcHelper::CalcThreat` (mods, crit-threat auras, school modifier).

Damage (`spell/DamageThreat.java`, `spell/SpellThreats.java`): damage × `spell_threat.multiplier`, nothing for `SPELL_ATTR_EX_NO_THREAT` or `EX4_NO_HARMFUL_THREAT`. A spell that lands adds its flat `Threat` (Sunder Armor, Heroic Strike, Growl), also without damage; that starts the fight. For a helpful spell (Battle Shout) the enemies that hate the target share it. The row of rank 1 counts for ranks without a row. Damage ticks, seals, damage shields and pet spells raise threat too; a tick starts no fight.

Modifiers (`spell/ThreatModifiers.java`, also for heals): first the `SPELLMOD_THREAT` (2) talents and set bonuses whose family mask covers the spell, added up; then every `MOD_THREAT` (10) for the lowest school in the mask, multiplied. Battle and Berserker Stance ×0.8, Defensive Stance and bear ×1.3, cat and every rogue ×0.71; Righteous Fury ×1.6 for holy only. Defiance and Tactical Mastery count in Defensive Stance only. The server does not apply stance passives and learned talents as auras, so their threat part is read from the form and the known spells; the other effects of those passives (10% less damage in Defensive Stance) are still missing. Not done: `MOD_CRITICAL_THREAT` (one Naxxramas set) and Misdirection.

**Companions (custom):** the body uses the stance, buffs and talents its character logged out with. A companion does not choose a stance or Righteous Fury by itself, also not as a tank. A warrior without a stance counts as in Battle Stance. The same holds for a druid and its forms, which a click on its bar puts on and takes off; weapon skill and defense are those of the character, at most 25 and 10 below the maximum of the level ([companion-parity.md](../../docs/features/companion-parity.md)).

Healing threat (`spell/HealThreat.java`, `world/HealAssist.java`; CMaNGOS `HostileRefManager::threatAssist`): 0.5 × the health really gained × the `spell_threat` multiplier (rank 1 counts for its chain; paladin heals 0.5) × the modifiers above, divided over every enemy in combat that hates the healed unit, is not stunned, confused or fleeing, and can attack the healer. Heal-over-time ticks count only while the healer is in combat. `SPELL_ATTR_EX_NO_THREAT`, `EX2_NO_INITIAL_THREAT` and `EX4_NO_HELPFUL_THREAT` raise nothing. **Companions (custom):** the companion body gets the threat of its own heals, like the threat of its damage, and can draw the enemy; `Companion.HealThreat = 0` turns only that off. **Taunt** retargets via `ThreatManager::TauntUpdate` (highest-threat unless taunt/fixate). The current victim keeps the creature until another unit has 110% of its threat, or 130% out of melee reach (`ThreatManager.nextVictim`); on a switch the creature chases the new victim and clients get `SMSG_ATTACKSTART` plus `UNIT_FIELD_TARGET` (`VictimFollow`). Reset on evade. Players generate no threat list.

## Judgement leaves the seal (custom, `LastingSeals.Enable`, default on)

In 2.4.3 (CMaNGOS `spell_judgement`) a Judgement spends the seal. On this server the seal stays until it runs out or another seal takes its place, for a paladin, a Hero and a companion alike. This is a choice of the owner of the server (2026-12-26), not a gap. With `LastingSeals.Enable = 0` the seal goes with the Judgement ([settings](../../docs/features/deviation-settings.md)). Covered by `JudgementTest` and `DeviationSettingsTest`.

## Free equipment with proficiency (custom, `FreeEquipment.Enable`, default off)

A deliberate deviation of 2.4.3; [the feature](../../docs/features/free-equipment-and-proficiency.md) has the reasons.
It holds for a player and for the character behind a companion, not for a Hero.

| Subject | Rule |
|---|---|
| Wearing | class, race, level and weapon or armor skill refuse nothing that can be worn; profession, reputation, unique, combat and Dual Wield do |
| Untrained weapon | skill at most 5, a fifth of the chance to learn, no crits, half of its stats and "Equip:" lines, full damage; the tables count at most 25 points short, and glancing blows do not increase |
| Untrained shield | a fifth of the block chance; armor and block value in full |
| Shield of a mage, priest, warlock or druid | no magic of the class until War Caster (60001, class trainer, level 40), which costs 10 points of hit |
| Armor one, two or three kinds above the class | factor 2, 3 or 5 by the heaviest piece: 5 points of hit times the factor, crit divided by it, spells lose 5 percent times the factor |
| Training | every weapon master teaches everyone from level 1 Shield and all fifteen kinds of weapon, also those that are not on its list in 2.4.3 (`WeaponMasters.TeachAll`; without the free equipment only what the class can use) |

## Companions answer blows (custom)

**Why:** a companion is one of the player's own characters, so it should be worth what that character is worth. **What stays as it was:** players, enemies and the own pets of hunters and warlocks follow the CMaNGOS rules without exception; without a companion out nothing of this section applies. **What the player notices:** a companion does more damage and healing than before, and its heals feed the Spiritual Attunement of the player. A companion still chooses no stance, no Righteous Fury and no target by itself.

A companion is a character, so its blows follow the rules of a player, and its body is the one who acts.

| What | Rule |
|------|------|
| Talents, worn items, weapon enchants, seals | those of the represented character answer the swings, shots, spells and heals of the body |
| Shields and Judgements | work for the body as for a player; the gifts of Judgement of Light and Wisdom go to the body |
| Gear and stats | crit, hit, expertise, haste, spell power, healing, penetration, dodge, parry, block, defense and resilience are those of the character, with the buffs of the body on top; see `docs/features/companion-gear.md` |
| Passive talents, racial traits and the stats of buffs | count as for a player, on the sheet of the character (`CompanionSheet`); see `docs/features/companion-talents.md` |
| Two weapons | the second one strikes at its own speed, at least 0.2 seconds after the first, with its own damage, enchant and poison and half the rage; both miss 19 percent more often, as for a player. Not in a druid form |
| Extra attacks | come at once, as for a player |
| Threat and the kill | threat goes to the body; the kill, XP and loot belong to the owner |
| Gifts to a party | Vampiric Embrace of a companion heals the owner too |
| Buffs of its own accord | only spells meant for a friend; a curse or Vampiric Embrace is never put on itself or on the owner |

As a player, a companion is pushed back while casting (`docs/features/companion-under-blows.md`).

### Whom a companion fights (custom)

| What | Rule |
|------|------|
| First | an order of the player, then the enemy that the player fights, then whoever attacks the party |
| Dead, or gone home | does not count any more: the next attacker is its enemy at once, also when the companion made the kill itself (D-118) |
| No way to it | passed over while another enemy attacks; the companion looks for a way again every three seconds, and finishes the fight it is in first. Without another enemy it keeps trying |
| No way to it for three seconds, and no other enemy | it is put beside the player, as when it gets stuck in peace, if there is a way to the enemy from there. Not on Stay (D-125) |
| Shoots or casts from up to 45 yards | is its enemy too, after those within 20 yards; an enemy still on its way is awaited. Not on Stay (D-125) |
| Stay, Passive | go first: on Stay it only answers attackers, passive it fights nobody |

## What a companion casts (custom)

| What | Rule |
|------|------|
| Damage over time | not again while its own still runs, unless it can stack higher; a spell that also hits at once (Immolate) comes last meanwhile |
| Armed hunter | shoots its spells between the automatic shots, and not from closer than the minimum range |
| A click on its bar | cast at once or right after the global cooldown and the cast under way, also with autocast off |
| Target of a click | harmful: the selected enemy, else the one being fought; helpful: the selected friend, else the player; self-only: the companion |
| Refused (`SMSG_PET_CAST_FAILED`) | on cooldown, no power, no fitting target, target dead; the order does not come back later |
| Spells with more effects | every effect lands, such as the healing over time of Regrowth and the stats of Mark of the Wild |
| Shadow Word: Death | unless the target dies, it takes the same damage a second later (32409), as a player; by itself only from half of its health up and with more than three times the damage of the spell |
| Mounts | never used as a buff |
| What counts as an attack | every effect: Frostbolt and Moonfire put on an aura first and hit second; weapon abilities such as Mortal Strike too |
| Held back until ordered | a kick on an enemy that casts nothing (rage or energy), a blast around itself from more than 5 yards, a missing reagent, Execute above 20 percent |
| Channels (Arcane Missiles, Mind Flay, Drain Life) | it stands still and does nothing else until the end; a heal goes before, and another target, an enemy beyond one and a half times the range or a retreat ends it. Never by itself: Drain Soul |
| Kicks and silence | an enemy interrupts its cast or channel and locks the school; silenced, it uses weapon abilities only, and a click answers `SILENCED` |
| Finishing moves | a companion earns combo points; by itself it finishes at five, a warrior uses Overpower after a dodge |

A companion uses Backstab only from behind and does something else in front. It cannot hide, so Ambush is always refused. Its stance is not checked, because it cannot change that.

### Scripts, interrupts and weak enemies (custom)

Goal: a companion does what the spells on its bar promise, and stops a cast when it can. The player's own spells do not change.

| What | Rule |
|------|------|
| Spells that only run a script | work as for a player, with the talents, rage and mana of the companion's character and the health of its body: Execute, Holy Shock, Life Tap, Last Stand, Shiv, Cold Snap, Readiness, Preparation, Soulshatter, Righteous Defense, Cannibalize |
| Cannibalize | a channel of ten seconds, as for a player: the companion stands still for it, and a blow, a new order or a fight that begins ends it |
| By itself | Execute, and Holy Shock on an enemy; the others only on order, because they cost health or a long cooldown |
| An enemy at or below 20 percent | the damage role uses Execute or Hammer of Wrath before anything else; the other roles keep their order |
| An enemy that casts | every role first uses a ready interrupt or silence (Kick, Counterspell, Earth Shock, Silence), else a stun (Hammer of Justice, War Stomp). Only within range, only when the cast can be interrupted, and not when the enemy is immune |
| Without such a cast | an interrupt or a silence that does no damage, and a stun that does no damage, are only used on order; so are fears |
| Wrong kind of enemy | Exorcism and Holy Wrath on undead and demons only, Banish on demons and elementals, as for a player (`TargetCreatureType`); a click answers `BAD_TARGETS` |
| A companion that flees (at or below 20 percent health) | still obeys an order for an instant spell on itself or a friend, such as Last Stand |
| Refused | Life Tap that would kill, Righteous Defense for somebody nobody attacks, Cannibalize without a corpse |

Not done: a companion does not keep Holy Shock back for a heal; it may have spent it on the enemy.

### Whom a companion heals by itself (custom)

Goal: a companion with the healer role keeps the player alive first and does not waste mana.

| What | Rule |
|------|------|
| Order | itself when it is at 40% health or less; then the weakest friend at 40% or less; then itself; then the player; then the weakest other |
| To change the order | `CompanionHealPolicy.FRIEND_IN_DANGER_PCT`; 0 makes the companion heal itself first, always, as it did before |
| Heals of others | what the player, the party and their companions are casting counts as healed already; see `docs/features/companion-heals-underway.md` |
| Group heal | when it helps two friends or more, unless the next one to heal is at 40% or less; for one friend only without another usable heal |
| Reach of a heal without a range | its radius (Prayer of Healing: 30 yards) |
| Holy Shock | heals a friend in a fight; not outside one, because it costs much mana |

Players, enemies and the tank and DPS roles keep their rules; those two only heal themselves, at 40% or less, and may use Holy Shock for that.

### The spell slots of a companion (custom)

Goal: a companion follows the action bar of its character, and an arrangement made on the pet bar is not lost.

| When | The four spell slots show |
|------|---------------------------|
| First summoning | the first four spells on the action bar of the character that a companion can use, with autocast on |
| Again, action bar unchanged in those four | what the player arranged on the pet bar, autocast included |
| Again, action bar changed in those four | the new four; a spell that was on the pet bar already keeps its autocast on or off |
| After a restart of the server | as for a first summoning: the arrangement is not saved |

Command and reaction buttons start at their defaults every time. Pets of a hunter or warlock keep their own rules.

### Area spells (custom)

Goal: an area spell of a companion reaches whom it would reach when a player casts it, and does not start fights that nobody asked for.

| What | Rule |
|------|------|
| Reach | as for a player (`AreaTargets`): a blast, a cone, a chain, a patch of ground, the group; each enemy hates the companion for its own damage, each kill belongs to the player |
| Channels at a place (Blizzard, Rain of Fire, Volley, Hurricane) | every tick falls on the patch, also when the target walks away |
| Cleave | also strikes the enemy beside the target |
| Group heals and shouts without a range | the target does not matter: they work around the companion |
| By itself, never | when it would hit an enemy that is not in a fight, or one held by something that damage ends (Polymorph, Sap, Freezing Trap) |
| By itself, a blast or a patch | only for two enemies or more; a tank uses it on one as well |
| On order | always |

Group heals by itself: see "Whom a companion heals by itself".

### Totems, traps and weapon enchants (custom)

Goal: a shaman or a hunter as companion can use what it puts down. The player's own totems and their buttons do not change, and both can have four totems at once.

| What | Rule |
|------|------|
| A click | no target needed: a totem or trap comes where the companion stands, an enchant goes on its weapon |
| Totem by itself | with autocast on, once it stands in the fight: one of an element, again when it is gone or more than 20 yards away |
| Trap by itself | with autocast on and an enemy within 5 yards; armed after two seconds in a fight, as for a player |
| Weapon enchant by itself | with autocast on, also outside a fight: first the main hand, then the off hand, then only when one wears off. A click renews the one that ends first |
| Only on order | whatever has a cooldown of a minute or more, such as Fire Elemental Totem and Mana Tide Totem; Totemic Call |
| Threat and the kill | a trap: threat for the companion; a totem: as for the totem of a player. The kill belongs to the player |
| A Windfury or Flametongue Totem | also reaches the main hand of the companions in the group |
| Refused | an enchant without a weapon (`EQUIPPED_ITEM_CLASS`); a demon or a beast (`ALREADY_HAVE_SUMMON`), because the companion itself takes the place of a pet |

## Death

- Creature: generate loot if tagged, start corpse decay (`CorpseDecay` / type), grant XP/rep/kill credit, `dbscripts_on_creature_death` / EventAI death.
- Player: `KillPlayer` (6 min release timer on continents) → `CMSG_REPOP_REQUEST` → ghost + corpse → graveyard. Reclaim at corpse (50% HP, 39 yd) or spirit healer (50% HP, 25% durability all bags, sickness **15007**). Packets: [packets/death.md](../03-protocol/packets/death.md).

A kill does not take the killer out of combat (`Unit::Kill` only stops the victim and those who attack it). `CombatManager` does, once no hostile is left; until then there is no regeneration as out of combat.

The dead creature loses its threat list (`Unit::Kill` ends with `CombatStop`), so a respawned one holds nobody in combat. Everyone who was swinging at it gets `SMSG_ATTACKSTOP`, whatever did the killing.

The corpse lies where the creature fell; when it is gone the creature counts as at its spawn, and comes back there after its respawn time. This does not depend on a player near the corpse, only on one on the map: CMaNGOS brings the dead home when it unloads their grid (`ObjectGridRespawnMover`), this server has no grids to unload and goes on with every creature that died away from its spawn (D-123).

## Persistence

Creature respawn timestamps. Player health/power on save. No threat persistence.

## 8606 mapping

[packets/combat-log.md](../03-protocol/packets/combat-log.md): selection, swing, `SMSG_ATTACKERSTATEUPDATE`, spell damage/periodic/miss. Loot window: [packets/loot.md](../03-protocol/packets/loot.md). Cast: [packets/spell.md](../03-protocol/packets/spell.md). Death/ghost/corpse: [packets/death.md](../03-protocol/packets/death.md). HitInfo / VictimState bits stay in the combat-log file.

## Acceptance

US-030. Creature returns to spawn and resets health after evade.

Slice 17: die in Elwynn, release spirit, reclaim at corpse after 30 s or resurrect at a spirit healer (sickness at level ≥ 11).

Level-1 warrior, one-hand, **no offhand**, vs **Kobold Vermin** (`creature_id` **6**, Northshire, same-level skill 5 vs 5): miss **5.00%**, creature dodge/parry/block **5%** each if capable, **no glance** (victim level ≤ 10), **no crush** (player attacker). Roll `urand(1,10000)` against those stacked sides; leftover is hit. Crit % is the player’s melee crit (agi/weapon), not +5 creature base. Combat log `hitInfo` / `targetState` must match the side that won.

## Source

`Entities/Unit.cpp` (`RollMeleeOutcomeAgainst`, `SelectHostileTarget`, `EvadeTimerExpired`), `Combat/CombatManager.cpp` (pursuit / `LeashRadius` / 10 s unreachable timer), `Entities/Unit.h` (`GetSkillMaxForLevel`, `GetUnitMeleeSkill`), `Entities/StatSystem.cpp` (player dodge/parry/crit from rating), `Combat/ThreatManager.cpp`, `Entities/Player.cpp` (`KillPlayer`, `BuildPlayerRepop`, `ResurrectPlayer`), `Entities/Corpse.cpp`.
