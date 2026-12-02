# Class spell scripts

Plugin scripts under `Spells/Scripts/Scripting/ClassScripts/` (9 classes + `ScalingAuras.cpp`). Each row: script key → C++ struct → hooks. Algorithms, not C++ copies. Bind via `spell_script_target` / `RegisterSpellScript` name matching `spell_template` script name or hardcoded Register.

Battleground flag-click scripts live in `battlegrounds.cpp` (WSG 23383/23384 pickup) — see [battleground.md](../03-protocol/packets/battleground.md).

## Druid

Source: `ClassScripts/Druid.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 8936 | `spell_regrowth` | `Regrowth` | OnPeriodicTick |
| 1178 | `spell_druid_form_scaling_ap_auras` | `FormScalingAttackPowerAuras` | see cpp |
| 33831 | `spell_force_of_nature_summon` | `ForceOfNatureSummon` | see cpp |
| 41929 | `spell_guardian_aggro_spell` | `GuardianAggroSpell` | OnEffectExecute |
| 33876, 33878 | `spell_mangle_druid_tbc` | `MangleDruidTBC` | OnAuraInit, OnApply |
| 37327 | `spell_starfire_bonus` | `StarfireBonus` | OnApply |

## Hunter

Source: `ClassScripts/Hunter.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 1130 | `spell_hunters_mark` | `HuntersMark` | see cpp |
| 1515 | `spell_tame_beast` | `TameBeast` | OnApply |
| 34026 | `spell_kill_command` | `KillCommand` | OnHit, OnEffectExecute |
| 34477 | `spell_misdirection` | `Misdirection` | see cpp |
| 34501 | `spell_expose_weakness` | `ExposeWeakness` | see cpp |
| 34701 | `spell_random_aggro_snake_trap` | `RandomAggroSnakeTrap` | OnEffectExecute |
| 19572, 19573 | `spell_improved_mend_pet` | `ImprovedMendPet` | see cpp |
| 19678 | `spell_taming_pet_rod` | `TamingPetRodAura` | OnApply |

## Mage

Source: `ClassScripts/Mage.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 11170 | `spell_shatter_mage` | `ShatterMage` | OnApply |
| 543 | `spell_fire_ward_mage` | `FireWardMage` | see cpp |
| 6143 | `spell_frost_ward_mage` | `FrostWardMage` | see cpp |
| 42208 | `spell_blizzard` | `Blizzard` | OnCast |
| 31679 | `spell_molten_fury` | `MoltenFury` | see cpp |
| 30455 | `spell_ice_lance` | `IceLance` | OnEffectExecute |

## Paladin

Source: `ClassScripts/Paladin.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 5373 | `spell_judgement_of_light_intermediate` | `JudgementOfLightIntermediate` | OnEffectExecute |
| 1826 | `spell_judgement_of_wisdom_intermediate` | `JudgementOfWisdomIntermediate` | OnEffectExecute |
| 19752 | `spell_divine_intervention` | `DivineIntervention` | see cpp |
| 20271 | `spell_judgement` | `spell_judgement` | OnEffectExecute |
| 31789 | `spell_righteous_defense` | `RighteousDefense` | OnCheckTarget, OnEffectExecute |
| 21082 | `spell_seal_of_the_crusader` | `SealOfTheCrusader` | OnApply |
| 31893 | `spell_seal_of_blood_self_damage` | `SealOfBloodSelfDamage` | see cpp |
| 31898 | `spell_judgement_of_blood_self_damage` | `JudgementOfBloodSelfDamage` | see cpp |
| 40470 | `spell_paladin_tier_6_trinket` | `PaladinTier6Trinket` | see cpp |
| 19977 | `spell_blessing_of_light` | `BlessingOfLight` | OnApply |
| 20467, 20963, 20964, 20965, 20966, 27171 | `spell_judgement_of_command` | `JudgementOfCommand` | OnEffectExecute |

## Priest

Source: `ClassScripts/Priest.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 32676 | `spell_consume_magic` | `ConsumeMagic` | OnEffectExecute |
| 10060 | `spell_power_infusion` | `PowerInfusion` | see cpp |
| 32379 | `spell_shadow_word_death` | `ShadowWordDeath` | OnHit |
| 27827 | `spell_spirit_of_redemption_heal` | `SpiritOfRedemptionHeal` | OnEffectExecute |
| 15268 | `spell_blackout` | `Blackout` | see cpp |
| 28376 | `spell_shadowguard` | `Shadowguard` | OnEffectExecute |
| 33076 | `spell_prayer_of_mending` | `PrayerOfMending` | OnEffectExecute |
| 33206 | `spell_pain_suppression` | `PainSuppression` | OnApply |
| 34433 | `spell_shadowfiend` | `Shadowfiend` | see cpp |
| 17 | `spell_power_word_shield_priest` | `PowerWordShieldPriest` | OnAbsorb |
| 527, 988 | `spell_dispel_magic_priest` | `DispelMagicPriest` | see cpp |

## Rogue

Source: `ClassScripts/Rogue.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 14185 | `spell_preparation` | `Preparation` | OnEffectExecute |
| 1784 | `spell_stealth` | `Stealth` | see cpp |
| 1856 | `spell_vanish` | `VanishRogue` | OnCast |
| 6770 | `spell_sap` | `SapRogue` | OnHit |
| 13983 | `spell_setup_rogue` | `SetupRogue` | see cpp |
| 14082 | `spell_dirty_deeds` | `DirtyDeeds` | OnApply |
| 31228 | `spell_cheat_death_rogue` | `CheatDeathRogue` | OnAbsorb |
| 45182 | `spell_cheating_death` | `CheatingDeath` | OnAuraInit, OnApply |
| 16511 | `spell_hemorrhage` | `Hemorrhage` | see cpp |

## ScalingAuras

Source: `ClassScripts/ScalingAuras.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| — | `spell_hunter_pet_scaling_1` | `HunterPetScaling1` | see cpp |
| — | `spell_hunter_pet_scaling_2` | `HunterPetScaling2` | see cpp |
| — | `spell_hunter_pet_scaling_3` | `HunterPetScaling3` | see cpp |
| — | `spell_warlock_pet_scaling_1` | `WarlockPetScaling1` | see cpp |
| — | `spell_warlock_pet_scaling_2` | `WarlockPetScaling2` | see cpp |
| — | `spell_warlock_pet_scaling_3` | `WarlockPetScaling3` | see cpp |
| — | `spell_warlock_pet_scaling_4` | `WarlockPetScaling4` | see cpp |
| — | `spell_mage_pet_scaling_1` | `MagePetScaling1` | see cpp |
| — | `spell_mage_pet_scaling_2` | `MagePetScaling2` | see cpp |
| — | `spell_mage_pet_scaling_3` | `MagePetScaling3` | see cpp |
| — | `spell_mage_pet_scaling_4` | `MagePetScaling4` | see cpp |
| — | `spell_priest_pet_scaling_1` | `PriestPetScaling1` | see cpp |
| — | `spell_priest_pet_scaling_2` | `PriestPetScaling2` | see cpp |
| — | `spell_priest_pet_scaling_3` | `PriestPetScaling3` | see cpp |
| — | `spell_priest_pet_scaling_4` | `PriestPetScaling4` | see cpp |
| — | `spell_elemental_pet_scaling_1` | `ElementalPetScaling1` | see cpp |
| — | `spell_elemental_pet_scaling_2` | `ElementalPetScaling2` | see cpp |
| — | `spell_elemental_pet_scaling_3` | `ElementalPetScaling3` | see cpp |
| — | `spell_elemental_pet_scaling_4` | `ElementalPetScaling4` | see cpp |
| — | `spell_druid_pet_scaling_1` | `DruidPetScaling1` | see cpp |
| — | `spell_druid_pet_scaling_2` | `DruidPetScaling2` | see cpp |
| — | `spell_druid_pet_scaling_3` | `DruidPetScaling3` | see cpp |
| — | `spell_druid_pet_scaling_4` | `DruidPetScaling4` | see cpp |
| — | `spell_enhancement_pet_scaling_1` | `EnhancementPetScaling1` | see cpp |
| — | `spell_enhancement_pet_scaling_2` | `EnhancementPetScaling2` | see cpp |
| — | `spell_enhancement_pet_scaling_3` | `EnhancementPetScaling3` | see cpp |
| — | `spell_infernal_pet_scaling_1` | `InfernalPetScaling1` | see cpp |
| — | `spell_infernal_pet_scaling_2` | `InfernalPetScaling2` | see cpp |
| — | `spell_infernal_pet_scaling_3` | `InfernalPetScaling3` | see cpp |
| — | `spell_infernal_pet_scaling_4` | `InfernalPetScaling4` | see cpp |

## Shaman

Source: `ClassScripts/Shaman.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 6495 | `spell_sentry_totem` | `SentryTotem` | OnApply |
| 974 | `spell_earth_shield` | `EarthShield` | see cpp |
| 29203 | `spell_healing_way` | `HealingWay` | OnApply |
| 8516 | `spell_windfury_totem_aura` | `WindfuryTotemAura` | see cpp |
| 8017 | `spell_rockbiter_weapon_selector` | `RockbiterWeaponSelector` | OnEffectExecute |

## Warlock

Source: `ClassScripts/Warlock.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 30108 | `spell_unstable_affliction` | `UnstableAffliction` | see cpp |
| 980 | `spell_curse_of_agony` | `CurseOfAgony` | OnApply |
| 1122 | `spell_inferno_warlock_summon` | `InfernoWarlockSummon` | see cpp |
| 1454 | `spell_life_tap` | `LifeTap` | OnEffectExecute |
| 5699 | `spell_create_health_stone_warlock` | `CreateHealthStoneWarlock` | OnEffectExecute |
| 35696 | `spell_demonic_knowledge` | `DemonicKnowledge` | see cpp |
| 25228 | `spell_soul_link` | `SoulLink` | OnAuraInit |
| 27243 | `spell_seed_of_corruption` | `SeedOfCorruption` | OnApply |
| 172 | `spell_corruption` | `Corruption` | OnApply |
| 18265 | `spell_siphon_life` | `SiphonLife` | OnApply |
| 30293 | `spell_soul_leech` | `SoulLeech` | see cpp |
| 126 | `spell_eye_of_kilrogg` | `EyeOfKilrogg` | see cpp |
| 19505 | `spell_devour_magic` | `DevourMagic` | see cpp |
| 27285 | `spell_seed_of_corruption_damage` | `SeedOfCorruptionDamage` | OnCheckTarget |
| 603 | `spell_curse_of_doom` | `CurseOfDoom` | OnApply |
| 18662 | `spell_curse_of_doom_effect` | `CurseOfDoomEffect` | see cpp |
| 18788 | `spell_demonic_sacrifice` | `DemonicSacrifice` | OnEffectExecute |
| — | `spell_curse_diminishing_duration` | `CurseDiminishingDuration` | see cpp |
| 17804 | `spell_soul_siphon` | `SoulSiphon` | OnApply |
| 37384 | `spell_improved_corruption_and_immolate` | `ImprovedCorruptionAndImmolate` | see cpp |
| 37401, 37402 | `spell_increased_spell_damage_taken_dummy` | `IncreasedSpellDamageTakenWarlock` | OnApply |

## Warrior

Source: `ClassScripts/Warrior.cpp`.

| Spell id(s) | Script key | Struct | Hooks (file) |
|-------------|------------|--------|----------------|
| 5246 | `spell_intimidating_shout` | `IntimidatingShout` | OnCheckTarget |
| 5308 | `spell_warrior_execute` | `WarriorExecute` | OnCast |
| 20647 | `spell_warrior_execute_damage` | `WarriorExecuteDamage` | OnHit |
| 34428 | `spell_warrior_victory_rush` | `VictoryRush` | OnCast, OnEffectExecute |
| 20243 | `spell_devastate` | `Devastate` | OnEffectExecute |
| 20230 | `spell_retaliation_warrior` | `RetaliationWarrior` | see cpp |
| 29707 | `spell_heroic_strike` | `HeroicStrike` | OnEffectExecute |

## Behavior notes

- Warrior Execute (5308) casts 20647 with rage-scaled BP then zeros rage on hit.
- Warlock Unstable Affliction dispel → 31117 silence on dispeller.
- Paladin / Priest / Mage / Hunter / Rogue / Druid / Shaman: same Register table; implement hook bodies from the named struct (one function each).
- ScalingAuras: coeff/AP scaling auras used by several classes.

## Source

`mangos-tbc/src/game/Spells/Scripts/Scripting/ClassScripts/`

