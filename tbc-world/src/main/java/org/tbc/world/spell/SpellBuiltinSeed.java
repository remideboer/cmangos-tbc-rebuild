package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.script.ClassScripts;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.training.TravelDonkey;

import java.util.List;
import java.util.Map;

import static org.tbc.world.spell.SpellEngine.*;

/**
 * The spells that the server knows without a database: a small set for the tests, for the spells of a new character
 * and for our own additions.
 *
 * <p>Changes when: a test or an own feature needs a spell that is not in {@code spell_template}. Rows from the
 * database take their place.
 * <p>Works with: {@link SpellEngine} (fills its catalog with them), {@code HeroClassUnlock}, {@link TravelDonkey} and
 * {@code CasterArmorPolicy} (own features with a spell).
 */
final class SpellBuiltinSeed {
    private SpellBuiltinSeed() {}

    static void catalog(Map<Integer, SpellInfo> spells, Map<Integer, Integer> auraInterruptFlags,
                        Map<Integer, Integer> requiresSpellFocus, SpellReagents reagents,
                        ComboPoints combo, Map<Integer, List<SpellInfo>> extraEffects) {
        spells.put(HEROIC_STRIKE, new SpellInfo(HEROIC_STRIKE, EFFECT_WEAPON_DAMAGE, 0, 0, 150, 1, 3, 5f)
                .withPowerType(Player.POWER_RAGE));
        // Spell.dbc StartRecoveryTime 1500 / StartRecoveryCategory 133; on-next-swing Heroic Strike has none.
        spells.put(FIREBALL, new SpellInfo(FIREBALL, EFFECT_SCHOOL_DAMAGE, 0, 4, 30, 8, 12, 30f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(FROST_NOVA, new SpellInfo(FROST_NOVA, EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 4, 55, 0, 0, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withRecovery(FROST_NOVA_RECOVERY_MS));
        // Spell.dbc 339 Entangling Roots — MOD_ROOT (stacking with Frost Nova).
        spells.put(ENTANGLING_ROOTS, new SpellInfo(ENTANGLING_ROOTS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ROOT, 0, 0, 0, 0, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(HAMMER_OF_JUSTICE, new SpellInfo(HAMMER_OF_JUSTICE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STUN, 2, 0, 0, 0, 0f));
        // Spell.dbc 1833 Cheap Shot — MOD_STUN (stacking with Hammer of Justice).
        spells.put(CHEAP_SHOT, new SpellInfo(CHEAP_SHOT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, 0f));
        spells.put(COUNTERSPELL, new SpellInfo(COUNTERSPELL, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SILENCE, 6, 0, 0, 0, 0f));
        spells.put(SPELL_PACIFY, new SpellInfo(SPELL_PACIFY, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_PACIFY, 0, 0, 0, 0, 0f));
        spells.put(FROSTBOLT, new SpellInfo(FROSTBOLT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, 4, 25, -40, -40, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(SPRINT, new SpellInfo(SPRINT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, 0, 0, 50, 50, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(PET_HARDINESS, new SpellInfo(PET_HARDINESS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH, 0, 0, 20, 20, 0f));
        spells.put(VIGOR, new SpellInfo(VIGOR, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_ENERGY, 0, 0, 10, 10, 0f, 3));
        spells.put(THE_BLACK_SLEEP, new SpellInfo(THE_BLACK_SLEEP, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_PACIFY_SILENCE, 0, 0, 0, 0, 0f));
        spells.put(SPELL_FEAR, new SpellInfo(SPELL_FEAR, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_FEAR, 5, 0, 0, 0, 0f));
        spells.put(SPELL_POLYMORPH, new SpellInfo(SPELL_POLYMORPH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_CONFUSE, 0, 0, 0, 0, 0f));
        spells.put(SPELL_DISARM, new SpellInfo(SPELL_DISARM, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DISARM, 0, 0, 0, 0, 0f));
        spells.put(SPELL_STEALTH, new SpellInfo(SPELL_STEALTH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STEALTH, 0, 0, 0, 0, 0f, 30));
        auraInterruptFlags.put(SPELL_STEALTH, STEALTH_AURA_INTERRUPT_FLAGS);
        // Hero Battlecaster passives — learn-only (no combat effect).
        spells.put(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_LEATHER,
                new SpellInfo(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_LEATHER,
                        EFFECT_DUMMY, 0, 0, 0, 0, 0, 0f));
        spells.put(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_MAIL,
                new SpellInfo(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_MAIL,
                        EFFECT_DUMMY, 0, 0, 0, 0, 0, 0f));
        spells.put(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_PLATE,
                new SpellInfo(org.tbc.world.classless.CasterArmorPolicy.SPELL_BATTLECASTER_PLATE,
                        EFFECT_DUMMY, 0, 0, 0, 0, 0, 0f));
        spells.put(SPELL_INVISIBILITY, new SpellInfo(SPELL_INVISIBILITY, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 0, 0, 199, 199, 0f));
        spells.put(SPIRIT_OF_RUNN_TUM, new SpellInfo(SPIRIT_OF_RUNN_TUM, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SCALE, 0, 0, 300, 300, 0f));
        spells.put(WATER_WALKING, new SpellInfo(WATER_WALKING, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_WATER_WALK, 0, 0, 0, 0, 0f));
        spells.put(SLOW_FALL, new SpellInfo(SLOW_FALL, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_FEATHER_FALL, 0, 0, 0, 0, 0f));
        spells.put(SPELL_HOVER, new SpellInfo(SPELL_HOVER, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_HOVER, 0, 0, 0, 0, 0f));
        spells.put(SWIM_SPEED, new SpellInfo(SWIM_SPEED, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_SWIM_SPEED, 0, 0, 100, 100, 0f));
        spells.put(FIND_MINERALS, new SpellInfo(FIND_MINERALS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_TRACK_RESOURCES, 0, 0, 0, 0, 0f, 3));
        spells.put(TRACK_BEASTS, new SpellInfo(TRACK_BEASTS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_TRACK_CREATURES, 0, 0, 0, 0, 0f, 1));
        spells.put(ICY_VEINS, new SpellInfo(ICY_VEINS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK, 0, 0, 20, 20, 0f));
        spells.put(UNENDING_BREATH, new SpellInfo(UNENDING_BREATH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_WATER_BREATHING, 0, 50, 0, 0, 0f));
        spells.put(BLADE_FLURRY, new SpellInfo(BLADE_FLURRY, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_MELEE_HASTE, 0, 0, 20, 20, 0f));
        spells.put(RAPID_FIRE, new SpellInfo(RAPID_FIRE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_RANGED_HASTE, 0, 0, 40, 40, 0f));
        spells.put(BATTLE_SHOUT, new SpellInfo(BATTLE_SHOUT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 0, 305, 305, 0f)
                .withPowerType(Player.POWER_RAGE));
        // Rank 1 Battle Shout 6673 — ManaCost 10, powerType RAGE (trainer / classless).
        spells.put(org.tbc.world.content.Content.SPELL_BATTLE_SHOUT, new SpellInfo(
                org.tbc.world.content.Content.SPELL_BATTLE_SHOUT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 10, 15, 15, 0f)
                .withPowerType(Player.POWER_RAGE).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Charge Rank 1 / Rend Rank 1 — Hero warrior follow-up quest rewards.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_CHARGE, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_CHARGE, EFFECT_CHARGE, 0, 0, 0, 0, 0, 0f)
                .withPowerType(Player.POWER_RAGE).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_REND, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_REND, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 0, 0, 15, 15, 0f)
                .withPowerType(Player.POWER_RAGE).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(ATTACK_POWER_RANGED_60, new SpellInfo(ATTACK_POWER_RANGED_60, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER, 0, 0, 60, 60, 0f));
        spells.put(SPELL_GHOST, new SpellInfo(SPELL_GHOST, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_GHOST, 0, 0, 0, 0, 0f));
        spells.put(SAFE_FALL, new SpellInfo(SAFE_FALL, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_SAFE_FALL, 0, 0, 17, 17, 0f));
        spells.put(FEIGN_DEATH, new SpellInfo(FEIGN_DEATH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_FEIGN_DEATH, 0, 0, 0, 0, 0f));
        spells.put(PERMANENT_FEIGN_DEATH, new SpellInfo(PERMANENT_FEIGN_DEATH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_FEIGN_DEATH, 0, 0, 0, 0, 0f));
        spells.put(SAYGES_STRENGTH, new SpellInfo(SAYGES_STRENGTH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_PERCENT_STAT, 0, 0, 10, 10, 0f, 0));
        spells.put(RECKLESSNESS, new SpellInfo(RECKLESSNESS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_CRIT_PERCENT, 0, 0, 100, 100, 0f));
        spells.put(EVASION, new SpellInfo(EVASION, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, 0, 0, 50, 50, 0f));
        spells.put(NIMBLE_REFLEXES, new SpellInfo(NIMBLE_REFLEXES, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_PARRY_PERCENT, 0, 0, 50, 50, 0f));
        spells.put(SHIELD_BLOCK, new SpellInfo(SHIELD_BLOCK, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_BLOCK_PERCENT, 0, 0, 75, 75, 0f));
        spells.put(HEROIC_PRESENCE, new SpellInfo(HEROIC_PRESENCE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_HIT_CHANCE, 0, 0, 1, 1, 0f));
        spells.put(INSPIRING_PRESENCE, new SpellInfo(INSPIRING_PRESENCE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SPELL_HIT_CHANCE, 0, 0, 1, 1, 0f));
        spells.put(MOONKIN_AURA, new SpellInfo(MOONKIN_AURA, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SPELL_CRIT_CHANCE, 0, 0, 5, 5, 0f));
        spells.put(HUNTERS_MARK, new SpellInfo(HUNTERS_MARK, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STALKED, 0, 0, 0, 0, 0f));
        spells.put(HOLY_POWER, new SpellInfo(HOLY_POWER, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL, 0, 0, 1, 1, 0f, 2));
        spells.put(DEATH_WISH, new SpellInfo(DEATH_WISH, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, 0, 0, 20, 20, 0f, 1));
        spells.put(FROST_FOCUS, new SpellInfo(FROST_FOCUS, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_POWER_COST_SCHOOL, 0, 0, -1, -1, 0f, 16));
        // Spell.dbc 30422 effect1: −1% power cost (mask simplified to frost for TP-SL26-168).
        spells.put(NETHER_PORTAL_SERENITY, new SpellInfo(NETHER_PORTAL_SERENITY, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT, 0, 0, -1, -1, 0f, 16));
        // Spell.dbc: +30 armor (EffectBasePoints+1), EffectMiscValue = SPELL_SCHOOL_NORMAL mask bit 0.
        spells.put(FROST_ARMOR, new SpellInfo(FROST_ARMOR, EFFECT_APPLY_AURA, SPELL_AURA_MOD_RESISTANCE, 16, 60, 30, 30, 0f, 1)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        // ACID 1527402 Mana Wyrm — Spell.dbc 25602: MOD_RESISTANCE (22) −8 armor (school mask normal).
        spells.put(25602, new SpellInfo(25602, EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
                0, 0, -8, -8, 30f, 1).withDuration(40_000));
        // Spell.dbc 1243: +3 stamina (EffectBasePoints+1), EffectMiscValue = STAT_STAMINA (2), 30 min.
        spells.put(POWER_WORD_FORTITUDE, new SpellInfo(POWER_WORD_FORTITUDE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STAT, 2, 60, 3, 3, 30f, 2)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        // Arcane Intellect Rank 1 — Spell.dbc 1459; +2 intellect (STAT_INTELLECT 3), 30 min.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_ARCANE_INTELLECT, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_ARCANE_INTELLECT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STAT, 6, 60, 2, 2, 30f, 3)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        // Spell.dbc 465: +55 armor (EffectBasePoints+1), school mask bit 0, DurationIndex permanent (−1).
        spells.put(DEVOTION_AURA, new SpellInfo(DEVOTION_AURA, EFFECT_APPLY_AREA_AURA_PARTY, SPELL_AURA_MOD_RESISTANCE,
                0, 0, 55, 55, 0f, 1).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Blessing of Might Rank 1 — Spell.dbc 19740; Hero paladin follow-up reward.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_BLESSING_OF_MIGHT, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_BLESSING_OF_MIGHT, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 20, 20, 20, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        spells.put(2050, new SpellInfo(2050, EFFECT_HEAL, 0, 1, 20, 10, 14, 0f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(ClassScripts.SPELL_EXECUTE, new SpellInfo(ClassScripts.SPELL_EXECUTE, EFFECT_DUMMY, 0, 1, 150, 125, 125, 5f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withPowerType(org.tbc.world.entity.Player.POWER_RAGE));
        spells.put(30108, new SpellInfo(30108, EFFECT_APPLY_AURA, 3, 5, 0, 0, 0, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withAmplitude(UA_AMPLITUDE_MS));
        spells.put(DRAIN_LIFE, new SpellInfo(DRAIN_LIFE, EFFECT_APPLY_AURA, 53, 32, 55, 0, 0, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(DRAIN_LIFE_DURATION_MS));
        spells.put(HEARTHSTONE, new SpellInfo(HEARTHSTONE, EFFECT_TELEPORT_UNITS, 0, 0, 0, 0, 0, 0f)
                .withCastTime(HEARTHSTONE_CAST_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Food 433: EffectBasePoints 16 → +17 HP per 5 s for 18 s (client: 3.4 HP/sec).
        spells.put(SPELL_FOOD, new SpellInfo(SPELL_FOOD, EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_REGEN,
                0, 0, 17, 17, 0f).withDuration(FOOD_DURATION_MS).withAmplitude(FOOD_AMPLITUDE_MS));
        auraInterruptFlags.put(SPELL_FOOD, AURA_INTERRUPT_FLAG_STANDING_CANCELS);
        // Drink 430: effect1 PERIODIC_DUMMY BasePoints 41 → +42 mana / tick (Drink script → MOD_POWER_REGEN).
        spells.put(SPELL_DRINK, new SpellInfo(SPELL_DRINK, EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_POWER_REGEN,
                0, 0, 42, 42, 0f).withDuration(FOOD_DURATION_MS).withAmplitude(DRINK_AMPLITUDE_MS));
        auraInterruptFlags.put(SPELL_DRINK, AURA_INTERRUPT_FLAG_STANDING_CANCELS);
        spells.put(36300, new SpellInfo(36300, EFFECT_APPLY_AURA, 0, 0, 0, 0, 0, 0f));
        spells.put(LOGINEFFECT, new SpellInfo(LOGINEFFECT, EFFECT_DUMMY, 0, 0, 0, 0, 0, 0f));
        // Beg — Spell.dbc 7267; DuelHandler forfeit CastSpell TRIGGERED.
        spells.put(SPELL_BEG, new SpellInfo(SPELL_BEG, EFFECT_DUMMY, 0, 0, 0, 0, 0, 0f));
        spells.put(SPELL_BATTLE_STANCE, new SpellInfo(SPELL_BATTLE_STANCE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_SHAPESHIFT, 0, 0, 0, 0, 0f, Unit.FORM_BATTLESTANCE));
        spells.put(HOLY_LIGHT, new SpellInfo(HOLY_LIGHT, EFFECT_HEAL, 0, 2, 35, 42, 51, 40f)
                .withCastTime(2500).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(SEAL_OF_RIGHTEOUSNESS, new SpellInfo(SEAL_OF_RIGHTEOUSNESS, EFFECT_APPLY_AURA,
                SPELL_AURA_DUMMY, 2, 20, 108, 108, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        spells.put(585, new SpellInfo(585, EFFECT_SCHOOL_DAMAGE, 0, 2, 20, 13, 17, 30f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Shadow Word: Pain Rank 1 — Hero priest follow-up reward.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_SHADOW_WORD_PAIN, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_SHADOW_WORD_PAIN, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 5, 25, 10, 10, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(18_000).withAmplitude(3_000));
        spells.put(1752, new SpellInfo(1752, EFFECT_WEAPON_DAMAGE, 0, 0, 45, 3, 3, 5f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Eviscerate rank 1 — Spell.dbc base 1..5. Per-combo and the AP script live on ComboPoints.
        spells.put(2098, new SpellInfo(2098, EFFECT_SCHOOL_DAMAGE, 0, 0, 35, 1, 5, 5f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Slice and Dice rank 1 — DurationIndex 185 is 6000..21000. One point is 9000.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_SLICE_AND_DICE, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_SLICE_AND_DICE, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_MELEE_HASTE, 0, 0, 30, 30, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(6_000));
        spells.put(2764, new SpellInfo(2764, EFFECT_SCHOOL_DAMAGE, 0, 0, 0, 1, 3, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(686, new SpellInfo(686, EFFECT_SCHOOL_DAMAGE, 0, 5, 25, 12, 16, 30f)
                .withCastTime(1700).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Corruption / Immolate / Summon Imp — Hero warlock unlock + follow-up rewards.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_CORRUPTION, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_CORRUPTION, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 5, 25, 10, 10, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(12_000).withAmplitude(3_000));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_IMMOLATE, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_IMMOLATE, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 4, 25, 10, 10, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(15_000).withAmplitude(3_000));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_SUMMON_IMP, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_SUMMON_IMP, EFFECT_SUMMON_PET,
                0, 0, 0, 0, 0, 0f, org.tbc.world.classless.HeroClassUnlock.CREATURE_IMP)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Demon Armor rank 1 — +40 armor (school mask physical).
        spells.put(687, new SpellInfo(687, EFFECT_APPLY_AURA, SPELL_AURA_MOD_RESISTANCE, 5, 50, 40, 40, 0f, 1)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        spells.put(2973, new SpellInfo(2973, EFFECT_WEAPON_DAMAGE, 0, 0, 15, 5, 5, 5f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(75, new SpellInfo(75, EFFECT_SCHOOL_DAMAGE, 0, 0, 0, 1, 1, 30f));
        // Serpent Sting / Arcane Shot Rank 1 — Hero hunter follow-up rewards.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_SERPENT_STING, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_SERPENT_STING, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 3, 15, 10, 10, 35f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(15_000).withAmplitude(3_000));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_ARCANE_SHOT, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_ARCANE_SHOT, EFFECT_SCHOOL_DAMAGE,
                0, 6, 25, 15, 15, 35f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(403, new SpellInfo(403, EFFECT_SCHOOL_DAMAGE, 0, 3, 15, 13, 15, 30f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(331, new SpellInfo(331, EFFECT_HEAL, 0, 3, 25, 34, 44, 40f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Earth Shock / Stoneskin Totem Rank 1 — Hero shaman follow-up rewards.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_EARTH_SHOCK, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_EARTH_SHOCK, EFFECT_SCHOOL_DAMAGE,
                0, 3, 30, 17, 19, 25f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_STONESKIN_TOTEM, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_STONESKIN_TOTEM, EFFECT_SUMMON,
                0, 0, 0, 0, 0, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(5176, new SpellInfo(5176, EFFECT_SCHOOL_DAMAGE, 0, 3, 20, 13, 16, 30f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(5185, new SpellInfo(5185, EFFECT_HEAL, 0, 3, 25, 37, 51, 40f)
                .withCastTime(CAST_TIME_INDEX_16_MS).withGcd(SpellCooldowns.GCD_NORMAL_MS));
        // Moonfire / Mark of the Wild Rank 1 — Hero druid follow-up rewards.
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_MOONFIRE, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_MOONFIRE, EFFECT_APPLY_AURA,
                SPELL_AURA_PERIODIC_DAMAGE, 3, 25, 9, 9, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(12_000).withAmplitude(3_000));
        spells.put(org.tbc.world.classless.HeroClassUnlock.SPELL_MARK_OF_THE_WILD, new SpellInfo(
                org.tbc.world.classless.HeroClassUnlock.SPELL_MARK_OF_THE_WILD, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_STAT, 3, 60, 2, 2, 30f, 2)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withDuration(FROST_ARMOR_DURATION_MS));
        spells.put(20580, new SpellInfo(20580, EFFECT_APPLY_AURA, SPELL_AURA_DUMMY, 0, 0, 0, 0, 0f)
                .withDuration(10_000).withRecovery(10_000));
        spells.put(20549, new SpellInfo(20549, EFFECT_APPLY_AURA, SPELL_AURA_DUMMY, 0, 0, 0, 0, 0f)
                .withCastTime(500).withDuration(2000).withRecovery(120_000));
        spells.put(28734, new SpellInfo(28734, EFFECT_POWER_DRAIN, 0, 6, 0, 50, 50, 30f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS));
        spells.put(28730, new SpellInfo(28730, EFFECT_ENERGIZE, 0, 6, 0, 10, 10, 0f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withRecovery(120_000));
        spells.put(25046, new SpellInfo(25046, EFFECT_ENERGIZE, 0, 0, 0, 15, 15, 0f, org.tbc.world.entity.Player.POWER_ENERGY)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withRecovery(120_000));
        spells.put(28880, new SpellInfo(28880, EFFECT_HEAL, 0, 2, 0, 50, 50, 40f)
                .withGcd(SpellCooldowns.GCD_NORMAL_MS).withRecovery(180_000));
        // Custom, so spell_template does not have it. Without a creature the amount of the mount is the model.
        spells.put(TravelDonkey.SPELL, new SpellInfo(TravelDonkey.SPELL, EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOUNTED,
                1, 0, TravelDonkey.MODEL, TravelDonkey.MODEL, 0f).withCastTime(TravelDonkey.CAST_MS));
        extraEffects.put(TravelDonkey.SPELL, List.of(new SpellInfo(TravelDonkey.SPELL, EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 1, 0, TravelDonkey.SPEED, TravelDonkey.SPEED, 0f)));
        SpellProfessionSeed.catalog(spells, requiresSpellFocus, reagents);
        combo.seed(extraEffects);
    }
}
