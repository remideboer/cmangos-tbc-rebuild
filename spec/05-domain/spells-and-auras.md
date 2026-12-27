# Spells and auras

## Purpose

Cast spells from DBC, apply effects and lasting auras, spend resources, start cooldowns.

Actors: caster unit; targets; A-SYSTEM for aura ticks.

## Invariants

- Spell id must exist in `Spell.dbc` / spell template.
- Players may only cast spells they know (or item spells from the item being used).
- GCD and cooldown start according to DBC (`StartRecoveryCategory/Time`, `RecoveryTime`).
- Aura stacks per `StackAmount` and CMaNGOS `SpellStacking.cpp` (exclusive groups).
- Effects are a **registry** keyed by `SpellEffects` id (0–153), not one class per spell. Class `Spells/Scripts` stay plugin (same rule as ScriptDevAI bosses).
- Failed checks: `SMSG_CAST_RESULT` (`0x130`). There is no `SMSG_CAST_FAILED` on TBC.

## Domain types and state

| Type | Role |
|------|------|
| `Spell` | one cast: caster, `SpellEntry`, `SpellCastTargets`, state |
| `Aura` | lasting modifier; up to 56 visible (`MAX_AURAS`) |
| Effect registry | `SpellEffects` id → handler |
| Aura registry | `AuraType` id → apply/unapply/tick |

Ids: [spell-effects-catalog.md](spell-effects-catalog.md), [spell-auras-catalog.md](spell-auras-catalog.md). **Every** effect 0–153 and aura 0–261: [spell-algorithms.md](spell-algorithms.md).

## Cast pipeline

1. **Prepare** — resolve caster, spell info, targets (`SpellCastTargets`).
2. **Check** — range, LOS, facing, power, reagents, stance, silence, immunities, caster moving (if not instant), target hostile/friendly. Custom: Basic Campfire (818) needs no Simple Wood and no Flint and Tinder, though its row in `spell_template` asks for wood (`content/spells/basic-campfire.yaml`, `SpellReagents.load`).
   Form, stealth and side (`spell/CastPosture.java`, `Spell::CheckCast` and `GetErrorAtShapeshiftedCast`):

   | Asked by the spell | Refusal |
   |---|---|
   | a form of `Stances`, or none of `StancesNot` | `ONLY_SHAPESHIFT`, `NOT_SHAPESHIFT`; the stances, Stealth, Shadowform, Moonkin and Tree of Life count as no form (`SpellShapeshiftForm.dbc` flag 1) |
   | stealth (`Attributes` `0x20000`: Ambush, Sap) | `ONLY_STEALTHED` |
   | the back of the target (Backstab, Shred, Ravage; not Pounce) | `NOT_BEHIND` |
   | its face (Gouge) | `NOT_INFRONT` |
   | the target in front of the caster (`FacingCasterFlags` 1), at the start and at the end of the cast bar | `UNIT_NOT_INFRONT` |

   A Hero (custom) has no class forms to keep to, so only the sides count for it.
3. **Start** — `SMSG_SPELL_START`; consume reagents if required at start; lock facing.
4. **Cast time** — wait `CastingTime` modified by haste (`UNIT_MOD_CAST_SPEED`) unless instant (`cast_count` still sent).
5. **Go** — `SMSG_SPELL_GO`; spend power; run each effect slot 0..2 if `Effect[i] != NONE`.
6. **Auras** — apply `Aura` objects; periodic ticks; proc hooks (`UnitAuraProcHandler.cpp`).
7. **Finish** — cooldown, GCD, combo points (`spell/ComboPoints`: they count for the damage, each tick, the armor and the duration; a player loses them once the spell lands), channel (`Channeled` spells stay in channel until cancelled).

### Dead casters

A dead player, in the body or as a released spirit, is refused with `SPELL_FAILED_CASTER_DEAD` (0x15) after the
cooldown check and before any target, price or cast bar, so nothing is paid. An item answers with inventory error 38
(you are dead). Allowed are passive spells and spells with `SPELL_ATTR_ALLOW_CAST_WHILE_DEAD` (Attributes
0x00800000). The attribute decides; among what a player can start these are:

| Spell | Ids |
|---|---|
| Use Soulstone | 3026, 20758 to 20761, 27240 |
| Reincarnation | 21169, 27740 |
| Stuck | 7355 |

A Heroic Strike that waited for the next swing ends at death.

## Auras and channels of creatures

An aura with `PERIODIC_TRIGGER_SPELL` on or from a creature casts its second spell at every tick (`world/CreaturePulses.java`, `Aura::TriggerSpell`), so the client gets `SMSG_SPELL_GO` and the damage each time.

| `EffectImplicitTargetA1` of the second spell | Who casts | At |
|---|---|---|
| 6, 25, 74 (Arcane Missiles, Fireball Barrage) | who cast the aura | the target of its channel, else its victim |
| 77 (Electrified Net) | who cast the aura | the target of its channel |
| 76 (Blizzard, Rain of Fire) | who cast the aura | the patch on the ground |
| 1, 21 | who wears it | itself |
| others (Whirlwind, Hellfire, cones) | who wears it | what the area spell finds. A hostile creature that does not fight yet also hurts players and companions who come too close, which starts the fight; a trigger that nobody can attack, such as a Toxic Tunnel, only does the damage. A patch on the ground (Poison Cloud) is laid as soon as a player can see it |

A channel of a creature ends when its time is up (after the last tick), when its target dies or leaves, or with an interrupt. Its aura on the target (Drain Life, Mind Flay) and its patch end with it.

## Auras that answer a blow

`spell/Procs.java` follows `Unit::ProcDamageAndSpell` for players, companions and, since `TP-SL34-602`, for the auras of enemies.

| Aura | What answers | Notes |
|---|---|---|
| `PROC_TRIGGER_SPELL` (42) of an enemy (Thrash 3417, Poison Proc 3616) | a cast of its own (`CreatureCasts.answer`) | dummy procs stay with players |
| `PROC_TRIGGER_DAMAGE` (43) of anybody (Holy Shield, Blessing of Sanctuary, shield spikes, Lightning Shield of enemies) | `spell/ProcDamage`: a damage log without a cast | `ProcFlags` and `spell_proc_event` say when: Holy Shield only at a block, never at its own swing |
| `MOD_BLOCK_PERCENT` (51), `MOD_PARRY_PERCENT` (47) of an enemy | its block or parry chance | a creature blocks half its level plus a twentieth of its strength |

An aura that answers less than every blow loses a charge only for a blow that it answered. The threat of the damage counts with the spell and its school, once.

## How long an aura of a creature lasts

An aura without a duration (`DurationIndex` 21) that a creature casts on itself or on another creature stays until that one dies or gives up the fight (`world/DeathAuras.java`, `RemoveAllAurasOnDeath`, `RemoveAllAurasOnEvade`). All other buffs and debuffs end then as well; passive auras and what it wears from its spawn stay. On a player such an aura still ends after 30 seconds.

## Spells that move somebody

| Effect | Who | What the client gets |
|---|---|---|
| Knock back (98), from a position (144), leap back (138), pull (124, 145) | a player; a creature stays where it is, as in CMaNGOS | `SMSG_MOVE_KNOCK_BACK`; the client flies by itself and reports where it is, which breaks its cast. Roots hold against 98 and 138 |
| Teleport (5) with target B 65 (Warp of Warp Stalkers) | a creature, behind the one it fights | `MSG_MOVE_TELEPORT` in the next world step |

Not done: teleports of a victim in front of or behind the caster (25371, 22994).

## Effect algorithms (v1)

Each `Effect[i]` has `EffectBasePoints[i] + 1` as the typical die roll base (`damage` in CMaNGOS). Three indexes max.

**2 `SCHOOL_DAMAGE`:** `SpellDamageBonusDone` then taken mods; combat log `SMSG_SPELLNONMELEEDAMAGELOG`. Hit/resist uses magic miss table (`CalculateSpellMissChance`, base **4%**), not the melee die.

**10 `HEAL` / 136 `HEAL_PCT`:** `SpellHealingBonusDone`; log heal packet. Crit on heals uses spell crit (1.5× default).

**6 `APPLY_AURA` / 35, 119, 128, 129, 143 area auras:** create `Aura` of `EffectApplyAuraName[i]`; duration from DBC. Periodic auras set `m_isPeriodic` and tick on `Amplitude`.

**58 `WEAPON_DAMAGE` / 31 `WEAPON_PERCENT_DAMAGE` / 17 `WEAPON_DAMAGE_NOSCHOOL` / 121 `NORMALIZED_WEAPON_DMG`:** weapon damage lines × percent/normalized; melee miss table if `DmgClass` melee/ranged.

**30 `ENERGIZE` / 137 `ENERGIZE_PCT`:** add power type from `EffectMiscValue`; log energize.

**36 `LEARN_SPELL`:** add `EffectTriggerSpell` / misc spell to the player’s spell book (`character_spell`).

**24 `CREATE_ITEM`:** add item id from effect; `SMSG_ITEM_PUSH_RESULT`.

**33 `OPEN_LOCK` / 59 `OPEN_LOCK_ITEM`:** skill check vs lock DBC; loot or open GO.

**64 `TRIGGER_SPELL` / 142 `TRIGGER_SPELL_WITH_VALUE` / 32 `TRIGGER_MISSILE`:** nested `Spell` with triggered flags (no GCD).

**3 `DUMMY` / 77 `SCRIPT_EFFECT`:** plugin (`Spell/Scripts` or dummy map). Empty handler: log, no crash.

**Coeffs:** `SpellBonusWithCoeffs` uses `effectBonusCoefficient` and `effectBonusCoefficientFromAP` on the spell template (DBC/SQL). Creatures skip player coeffs (`coeff = 1`). Level penalty: [combat-and-threat.md](combat-and-threat.md) is melee; spell uses `CalculateLevelPenalty` (below-20 penalty 3.75% per missing level). Historical table `spell_bonus_data` was merged into template columns (`s2475`); runtime follows the template.

Remaining effects (summon types, knockback, charge, skinning, taxi, RAF, …): [spell-algorithms.md](spell-algorithms.md).

## Auras (v1)

**Auras:** Apply → modify stats/speed/school; unapply reverses. Every type 0–261: [spell-algorithms.md](spell-algorithms.md). Tick: `PERIODIC_DAMAGE` (3), `PERIODIC_HEAL` (8), `PERIODIC_TRIGGER_SPELL` (23), `PERIODIC_ENERGIZE` (24), `PERIODIC_LEECH` (53). Control: stun (12), root (26), silence (27), fear (7). `MOD_STAT` (29), `MOUNTED` (78), `PROC_TRIGGER_SPELL` (42).

**Procs:** on hit/crit/cast, `spell_proc_event` row (or DBC family flags) + `IsSpellProcEventCanTriggeredBy`; chance and cooldown from that row. Then cast the trigger spell as triggered.

## Persistence

`character_spell`, `character_spell_cooldown`, `character_aura` (reapply on login if the spell is persistable).

SQL overrides: `spell_proc_event`, `spell_chain` (rank), `spell_affect`, `spell_target_position`, `spell_area`. Coeffs: spell template bonus columns (not a separate live `spell_bonus_data` after s2475).

## 8606 mapping

[packets/spell.md](../03-protocol/packets/spell.md). Combat-log after a hit: [packets/combat-log.md](../03-protocol/packets/combat-log.md). Spell visual ids are DBC; server sends spell id and the client plays animation.

## Acceptance

US-031. Interrupt on damage for pushback; dispel removes matching auras.

Human warrior **Heroic Strike** (or class starter damage spell): `SCHOOL_DAMAGE` or `WEAPON_DAMAGE` path; mana/rage spent; `SMSG_SPELLNONMELEEDAMAGELOG` (or melee `ATTACKERSTATEUPDATE` if it is a next-swing spell) matches health delta. A dummy-only spell with no plugin logs and does not crash.

## Source

`Spell.cpp`, `SpellAuras.cpp`, `SpellEffects.cpp`, `SpellMgr.cpp`, `Unit.cpp` (`SpellDamageBonusDone`, `SpellBonusWithCoeffs`), `UnitAuraProcHandler.cpp`, `DBCStores` Spell.dbc, [spell-effects-catalog.md](spell-effects-catalog.md), [spell-auras-catalog.md](spell-auras-catalog.md).
