package org.tbc.world.spell;

import org.tbc.world.combat.Factions;
import org.tbc.world.entity.Concealment;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.IntUnaryOperator;

/**
 * What each kind of aura does to a unit, by the number that the client and the database use (SPELL_AURA_*, 0 to 261):
 * one entry per kind, with what comes on and what goes off again. CMaNGOS Aura::ApplyModifier and its AuraHandler
 * table; spell-algorithms.md
 *
 * <p>Changes when: an aura kind is built or corrected. When an aura comes, stacks or ends is not decided here.
 * <p>Works with: {@link AuraModifiers} (calls it for each effect), {@link SpellModifiers} (auras that change spells),
 * {@link CreatureCharm} (auras that take control), {@link Unit} (carries the results).
 */
public final class AuraEngine {
    public static final int SPELL_AURA_BIND_SIGHT = 1;
    /** HandleModPossess — TakePossessOf / Uncharm (Mind Control). */
    public static final int SPELL_AURA_MOD_POSSESS = 2;
    /** HandleModCharm — TakeCharmOf / Uncharm (Enslave Demon). */
    public static final int SPELL_AURA_MOD_CHARM = 6;
    /** HandleModPossessPet — TakePossessOf when target IsPet (Eyes of the Beast). */
    public static final int SPELL_AURA_MOD_POSSESS_PET = 128;
    public static final int SPELL_AURA_PERIODIC_HEAL = 8;
    /** First Aid / percent max-HP HoT — PeriodicTick: maxHealth * amount / 100. */
    public static final int SPELL_AURA_OBS_MOD_HEALTH = 20;
    /** Percent max-mana energize — PeriodicTick: maxMana * amount / 100. */
    public static final int SPELL_AURA_OBS_MOD_MANA = 21;
    /** Periodic cast of EffectTriggerSpell — PeriodicTick → TriggerSpell. */
    public static final int SPELL_AURA_PERIODIC_TRIGGER_SPELL = 23;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_224 = 224;
    /** Cold Stare — apply HandleNULL; proc HandleRaidProcFromChargeAuraProc. */
    public static final int SPELL_AURA_RAID_PROC_FROM_CHARGE = 223;
    /** HandlePrayerOfMending — proc HandleRaidProcFromChargeWithValueAuraProc. */
    public static final int SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE = 225;

    /** DBC procCharges for raid-proc-from-charge holders (PoM / Cold Stare ≈ 5); else 1. */
    public static int initialStacks(int auraType) {
        return auraType == SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE
                || auraType == SPELL_AURA_RAID_PROC_FROM_CHARGE ? 5 : 1;
    }
    /** HandlePeriodicTriggerSpellWithValue — tick casts trigger with aura amount as bp. */
    public static final int SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE = 227;
    /** HandleNoImmediateEffect — Shadow Sight; isVisibleForOrDetect skips stealth distance. */
    public static final int SPELL_AURA_DETECT_STEALTH = 228;
    /** HandleNoImmediateEffect; proc uses aura amount as CastCustomSpell bp. */
    public static final int SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE = 231;
    /** HandleNoImmediateEffect — CalculateAuraDuration stacking % by mechanic. */
    public static final int SPELL_AURA_MECHANIC_DURATION_MOD = 232;
    /** HandleNULL — creature-model misc comment; apply body empty. */
    public static final int SPELL_AURA_NULL_233 = 233;
    /** HandleNoImmediateEffect — CalculateAuraDuration max-negative not-stack. */
    public static final int SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK = 234;
    /** HandleAuraModDispelResist — ProcessDispelList miss_chance on buff caster. */
    public static final int SPELL_AURA_MOD_DISPEL_RESIST = 235;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_236 = 236;
    public static final int SPELL_AURA_PERIODIC_ENERGIZE = 24;
    public static final int SPELL_AURA_MOD_THREAT = 10;
    public static final int SPELL_AURA_MOD_TAUNT = 11;
    public static final int SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED = 32;
    public static final int SPELL_AURA_MOD_STEALTH_DETECT = 17;
    public static final int SPELL_AURA_MOD_INVISIBILITY_DETECTION = 19;
    public static final int SPELL_AURA_FAR_SIGHT = 76;
    public static final int SPELL_AURA_MOD_ATTACKSPEED = 9;
    public static final int SPELL_AURA_MOD_STUN = 12;
    public static final int SPELL_AURA_MOD_CONFUSE = 5;
    public static final int SPELL_AURA_MOD_FEAR = 7;
    public static final int SPELL_AURA_MOD_RESISTANCE = 22;
    /** @deprecated wrong id — aura 15 is {@link #SPELL_AURA_DAMAGE_SHIELD}; armor is {@link #SPELL_AURA_MOD_RESISTANCE}. */
    @Deprecated
    public static final int SPELL_AURA_MOD_DECREASE_ARMOR = SPELL_AURA_MOD_RESISTANCE;
    public static final int SPELL_AURA_MOD_BASE_RESISTANCE = 83;
    public static final int SPELL_AURA_MOD_RESISTANCE_PCT = 101;
    public static final int SPELL_AURA_MOD_BASE_RESISTANCE_PCT = 142;
    public static final int SPELL_AURA_MOD_PACIFY = 25;
    public static final int SPELL_AURA_MOD_ROOT = 26;
    public static final int SPELL_AURA_MOD_SILENCE = 27;
    public static final int SPELL_AURA_MOD_STAT = 29;
    public static final int SPELL_AURA_MOD_SKILL = 30;
    public static final int SPELL_AURA_MOD_SKILL_TALENT = 98;
    public static final int SPELL_AURA_MOD_STEALTH = 16;
    public static final int SPELL_AURA_MOD_INVISIBILITY = 18;
    public static final int SPELL_AURA_TRACK_CREATURES = 44;
    public static final int SPELL_AURA_TRACK_RESOURCES = 45;
    public static final int SPELL_AURA_MOD_INCREASE_SPEED = 31;
    public static final int SPELL_AURA_MOD_DECREASE_SPEED = 33;
    public static final int SPELL_AURA_MOD_SPEED_ALWAYS = 129;
    public static final int SPELL_AURA_MOD_SPEED_NOT_STACK = 171;
    public static final int SPELL_AURA_MOD_INCREASE_SWIM_SPEED = 58;
    public static final int SPELL_AURA_MOD_INCREASE_HEALTH = 34;
    public static final int SPELL_AURA_MOD_INCREASE_ENERGY = 35;
    public static final int SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT = 132;
    public static final int SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT = 133;
    public static final int SPELL_AURA_MOD_SHAPESHIFT = 36;
    public static final int SPELL_AURA_MOD_PACIFY_SILENCE = 60;
    public static final int SPELL_AURA_MOD_CRIT_PERCENT = 52;
    public static final int SPELL_AURA_MOD_DODGE_PERCENT = 49;
    public static final int SPELL_AURA_MOD_PARRY_PERCENT = 47;
    public static final int SPELL_AURA_MOD_BLOCK_PERCENT = 51;
    public static final int SPELL_AURA_MOD_HIT_CHANCE = 54;
    public static final int SPELL_AURA_MOD_SPELL_HIT_CHANCE = 55;
    public static final int SPELL_AURA_MOD_SPELL_CRIT_CHANCE = 57;
    public static final int SPELL_AURA_MOD_STALKED = 68;
    public static final int SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL = 71;
    public static final int SPELL_AURA_MOD_DAMAGE_DONE = 13;
    public static final int SPELL_AURA_MOD_DAMAGE_TAKEN = 14;
    public static final int SPELL_AURA_DAMAGE_SHIELD = 15;
    /** HandleNoImmediateEffect — GetReflectChance in Unit::SpellHitResult. */
    public static final int SPELL_AURA_REFLECT_SPELLS = 28;
    /** HandleAuraModEffectImmunity → ApplySpellImmune(IMMUNITY_EFFECT, miscvalue). */
    public static final int SPELL_AURA_EFFECT_IMMUNITY = 37;
    /** HandleAuraModStateImmunity → ApplySpellImmune(IMMUNITY_STATE, miscvalue). */
    public static final int SPELL_AURA_STATE_IMMUNITY = 38;
    /** HandleAuraModSchoolImmunity → ApplySpellImmune(IMMUNITY_SCHOOL) + UNIT_FLAG_IMMUNE. */
    public static final int SPELL_AURA_SCHOOL_IMMUNITY = 39;
    /** HandleAuraModDmgImmunity → ApplySpellImmune(IMMUNITY_DAMAGE, miscvalue). */
    public static final int SPELL_AURA_DAMAGE_IMMUNITY = 40;
    /** HandleAuraModDispelImmunity → ApplySpellDispelImmunity(DispelType). */
    public static final int SPELL_AURA_DISPEL_IMMUNITY = 41;
    /**
     * HandleAuraProcTriggerSpell — no immediate modifier; procs via {@code SpellEngine.procMelee}
     * (PROC_FLAG_DEAL_MELEE_SWING + EffectTriggerSpell).
     */
    public static final int SPELL_AURA_PROC_TRIGGER_SPELL = 42;
    /** HandleNoImmediateEffect — HandleProcTriggerDamageAuraProc deals aura amount. */
    public static final int SPELL_AURA_PROC_TRIGGER_DAMAGE = 43;
    /** HandlePeriodicLeech — PeriodicTick damages target and heals caster. */
    public static final int SPELL_AURA_PERIODIC_LEECH = 53;
    /** HandleAuraTransform — SetDisplayId(amount); unapply RestoreDisplayId. */
    public static final int SPELL_AURA_TRANSFORM = 56;
    /** HandleNoImmediateEffect — GetTotalAuraModifierByMiscMask in DamageBonusDone. */
    public static final int SPELL_AURA_MOD_DAMAGE_DONE_CREATURE = 59;
    /** HandlePeriodicManaLeech — PeriodicTick drains power and gives to caster. */
    public static final int SPELL_AURA_PERIODIC_MANA_LEECH = 64;
    /** HandlePeriodicHealthFunnel — PeriodicTick damages caster, heals aura target. */
    public static final int SPELL_AURA_PERIODIC_HEALTH_FUNNEL = 62;
    /** HandleSchoolAbsorb — no immediate; CalculateAbsorbAndResist depletes amount. */
    public static final int SPELL_AURA_SCHOOL_ABSORB = 69;
    /** HandleNoImmediateEffect — GetTotalAuraModifierByMiscMask in GetReflectChance. */
    public static final int SPELL_AURA_REFLECT_SPELLS_SCHOOL = 74;
    /** HandleNoImmediateEffect — HandleMessagechatOpcode overwrites chat lang with misc. */
    public static final int SPELL_AURA_MOD_LANGUAGE = 75;
    /** HandleModMechanicImmunity → ApplySpellImmune(IMMUNITY_MECHANIC, miscvalue). */
    public static final int SPELL_AURA_MECHANIC_IMMUNITY = 77;
    /** HandleAuraMounted — Mount(displayId) / Unmount; amount is resolved model. */
    public static final int SPELL_AURA_MOUNTED = 78;
    public static final int SPELL_AURA_MOD_DAMAGE_PERCENT_DONE = 79;
    /** HandleNoImmediateEffect — CalculateAbsorbAndResist splits % to aura caster. */
    public static final int SPELL_AURA_SPLIT_DAMAGE_PCT = 81;
    /** HandleChannelDeathItem — create EffectItemType for caster on death remove. */
    public static final int SPELL_AURA_CHANNEL_DEATH_ITEM = 86;
    /** HandleNoImmediateEffect — GetTotalAuraMultiplierByMiscMask in DamageBonusTaken. */
    public static final int SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN = 87;
    /** HandleNoImmediateEffect — Player::RegenerateHealth OOC multiplier. */
    public static final int SPELL_AURA_MOD_HEALTH_REGEN_PERCENT = 88;
    /** HandlePeriodicDamagePCT — PeriodicTick damages maxHealth * amount / 100. */
    public static final int SPELL_AURA_PERIODIC_DAMAGE_PERCENT = 89;
    /** HandleNoImmediateEffect — GetTotalAuraModifier in Unit::GetAttackDistance. */
    public static final int SPELL_AURA_MOD_DETECT_RANGE = 91;
    /** HandleNoImmediateEffect — Player::RegenerateAll skips OOC rage decay. */
    public static final int SPELL_AURA_INTERRUPT_REGEN = 94;
    /** HandleNoImmediateEffect — Unit::SelectMagnetTarget redirects magic to caster. */
    public static final int SPELL_AURA_SPELL_MAGNET = 96;
    /** HandleManaShield — CalculateAbsorbAndResist burns mana × EffectMultipleValue. */
    public static final int SPELL_AURA_MANA_SHIELD = 97;
    /** TBC Mana Shield EffectMultipleValue default. */
    public static final float MANA_SHIELD_DEFAULT_MULTIPLIER = 2.0f;
    /** HandleNoImmediateEffect — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone. */
    public static final int SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS = 102;
    /** HandleAuraModTotalThreat → HostileRefManager::threatTemporaryFade. */
    public static final int SPELL_AURA_MOD_TOTAL_THREAT = 103;
    /** HandleAddModifier → Player::AddSpellMod (flat). */
    public static final int SPELL_AURA_ADD_FLAT_MODIFIER = 107;
    /** HandleAddModifier → Player::AddSpellMod (percent). */
    public static final int SPELL_AURA_ADD_PCT_MODIFIER = 108;
    /** HandleNoImmediateEffect — Spell::ProcSpellAuraTriggers on hit. */
    public static final int SPELL_AURA_ADD_TARGET_TRIGGER = 109;
    /** HandleModPowerRegenPCT → UpdateManaRegen / energy / rage percent. */
    public static final int SPELL_AURA_MOD_POWER_REGEN_PERCENT = 110;
    /** HandleNoImmediateEffect — SelectMagnetTarget melee/ranged path. */
    public static final int SPELL_AURA_ADD_CASTER_HIT_TRIGGER = 111;
    /** HandleOverrideClassScript → RegisterOverrideScriptAura(misc). */
    public static final int SPELL_AURA_OVERRIDE_CLASS_SCRIPTS = 112;
    /** HandleNoImmediateEffect — GetTotalAuraModifier in MeleeDamageBonusTaken (ranged). */
    public static final int SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN = 113;
    /** HandleNoImmediateEffect — GetTotalAuraMultiplier in MeleeDamageBonusTaken (ranged). */
    public static final int SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT = 114;
    /** HandleNoImmediateEffect — SpellBaseHealingBonusTaken by school mask. */
    public static final int SPELL_AURA_MOD_HEALING = 115;
    /** HandleNoImmediateEffect — Player::RegenerateAll / RegenerateHealth in combat. */
    public static final int SPELL_AURA_MOD_REGEN_DURING_COMBAT = 116;
    /** HandleNoImmediateEffect — MagicSpellHitResult GetTotalAuraModifierByMiscValue. */
    public static final int SPELL_AURA_MOD_MECHANIC_RESISTANCE = 117;
    /** HandleModHealingPCT — SpellHealingBonusTaken max+/- GetMax*AuraModifier. */
    public static final int SPELL_AURA_MOD_HEALING_PCT = 118;
    /** HandleForceReaction → ReputationMgr::ApplyForceReaction. */
    public static final int SPELL_AURA_FORCE_REACTION = 139;
    /** HandleNoImmediateEffect — GetTotalAuraModifier in MeleeDamageBonusTaken (melee). */
    public static final int SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN = 125;
    /** HandleNoImmediateEffect — GetTotalAuraMultiplier in MeleeDamageBonusTaken (melee). */
    public static final int SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT = 126;
    /** HandleNoImmediateEffect — victim GetTotalAuraModifier in MeleeDamageBonusDone (RANGED). */
    public static final int SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS = 127;
    public static final int SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS = 165;
    /** HandleAuraModIncreaseMountedSpeed — GetTotalAuraMultiplier stack_bonus when mounted. */
    public static final int SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS = 130;
    /** HandleAuraModIncreaseMountedSpeed — UpdateSpeed non_stack_bonus when mounted. */
    public static final int SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK = 172;
    /** HandleNoImmediateEffect — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone (RANGED). */
    public static final int SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS = 131;
    /** HandleAuraModRegenInterrupt → Player::UpdateManaRegen interrupt field. */
    public static final int SPELL_AURA_MOD_MANA_REGEN_INTERRUPT = 134;
    public static final int SPELL_AURA_MOD_HEALING_DONE = 135;
    /** HandleNoImmediateEffect — product (100+amount)/100 in SpellHealingBonusDone. */
    public static final int SPELL_AURA_MOD_HEALING_DONE_PERCENT = 136;
    public static final int SPELL_AURA_MOD_POWER_COST_SCHOOL = 73;
    public static final int SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT = 72;
    public static final int SPELL_AURA_MOD_SCALE = 61;
    public static final int SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK = 65;
    public static final int SPELL_AURA_FEIGN_DEATH = 66;
    public static final int SPELL_AURA_MOD_DISARM = 67;
    public static final int SPELL_AURA_MOD_PERCENT_STAT = 80;
    public static final int SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE = 137;
    public static final int SPELL_AURA_MOD_REGEN = 84;
    /** Drink effect1 (Spell.dbc 430) — amount copied onto MOD_POWER_REGEN (spell_scripts Drink). */
    public static final int SPELL_AURA_PERIODIC_DUMMY = 226;
    public static final int SPELL_AURA_MOD_POWER_REGEN = 85;
    public static final int SPELL_AURA_WATER_BREATHING = 82;
    public static final int SPELL_AURA_PREVENTS_FLEEING = 92;
    public static final int SPELL_AURA_MOD_UNATTACKABLE = 93;
    public static final int SPELL_AURA_GHOST = 95;
    public static final int SPELL_AURA_MOD_ATTACK_POWER = 99;
    public static final int SPELL_AURA_MOD_ATTACK_POWER_PCT = 166;
    public static final int SPELL_AURA_WATER_WALK = 104;
    public static final int SPELL_AURA_FEATHER_FALL = 105;
    public static final int SPELL_AURA_HOVER = 106;
    public static final int SPELL_AURA_UNTRACKABLE = 120;
    public static final int SPELL_AURA_EMPATHY = 121;
    public static final int SPELL_AURA_TRACK_STEALTHED = 151;
    public static final int SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT = 122;
    public static final int SPELL_AURA_MOD_TARGET_RESISTANCE = 123;
    public static final int SPELL_AURA_MOD_RANGED_ATTACK_POWER = 124;
    public static final int SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT = 167;
    /** SharedDefines.h SPELL_SCHOOL_MASK_SPELL — fire|nature|frost|shadow|arcane (no normal/holy). */
    public static final int SPELL_SCHOOL_MASK_SPELL = 124;
    public static final int SPELL_AURA_MOD_MELEE_HASTE = 138;
    public static final int SPELL_AURA_MOD_RANGED_HASTE = 140;
    /** HandleRangedAmmoHaste — highest ammo mod → ApplyAttackTimePercentMod(RANGED). */
    public static final int SPELL_AURA_MOD_RANGED_AMMO_HASTE = 141;
    /** HandleAuraModResistanceExclusive — max+/- per school bit. */
    public static final int SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE = 143;
    public static final int SPELL_AURA_SAFE_FALL = 144;
    /** HandleModMechanicImmunityMask — IsImmuneToSpell misc bitmask. */
    public static final int SPELL_AURA_MECHANIC_IMMUNITY_MASK = 147;
    /** HandleAuraRetainComboPoints — subtract amount only on AURA_REMOVE_BY_EXPIRE. */
    public static final int SPELL_AURA_RETAIN_COMBO_POINTS = 148;
    /** HandleNoImmediateEffect — Spell::Delayed GetTotalAuraModifier. */
    public static final int SPELL_AURA_RESIST_PUSHBACK = 149;
    public static final int SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT = 150;
    /** HandleNoImmediateEffect — target GetTotalAuraModifier in GetAttackDistance. */
    public static final int SPELL_AURA_MOD_DETECTED_RANGE = 152;
    /** HandleNoImmediateEffect — CalculateAbsorbAndResist flat split to aura caster. */
    public static final int SPELL_AURA_SPLIT_DAMAGE_FLAT = 153;
    /** HandleModStealthLevel → VisibilityData::AddStealthStrength(misc, ±amount). */
    public static final int SPELL_AURA_MOD_STEALTH_LEVEL = 154;
    /** HandleModWaterBreathing → GetTotalAuraMultiplier → interval multiplier. */
    public static final int SPELL_AURA_MOD_WATER_BREATHING = 155;
    /** HandleNoImmediateEffect — Player::CalculateReputationGain GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_REPUTATION_GAIN = 156;
    public static final int SPELL_AURA_MOD_SHIELD_BLOCKVALUE = 158;
    /** HandleNoImmediateEffect — Player::RewardHonor HasAuraType. */
    public static final int SPELL_AURA_NO_PVP_CREDIT = 159;
    /** HandleNoImmediateEffect — MagicSpellHitResult GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_AOE_AVOIDANCE = 160;
    /** HandleNoImmediateEffect — RegenerateHealth flat while in combat. */
    public static final int SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT = 161;
    /** HandleAuraPowerBurn — PeriodicTick burns matching power. */
    public static final int SPELL_AURA_POWER_BURN_MANA = 162;
    /** HandleNoImmediateEffect — crit damage bonus GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_CRIT_DAMAGE_BONUS = 163;
    /** HandleNoImmediateEffect — damage done versus creature type mask. */
    public static final int SPELL_AURA_MOD_DAMAGE_DONE_VERSUS = 168;
    /** HandleNoImmediateEffect — crit % versus creature type mask. */
    public static final int SPELL_AURA_MOD_CRIT_PERCENT_VERSUS = 169;
    /** HandleDetectAmore → PLAYER_FIELD_BYTES2 byte 1 flag from misc. */
    public static final int SPELL_AURA_DETECT_AMORE = 170;
    /** HandleModSpellDamagePercentFromStat → SpellBaseDamageBonusDone. */
    public static final int SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT = 174;
    /** HandleModSpellHealingPercentFromStat → SpellBaseHealingBonusDone. */
    public static final int SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT = 175;
    /** HandleSpiritOfRedemption — damage immune; die at aura end. */
    public static final int SPELL_AURA_SPIRIT_OF_REDEMPTION = 176;
    /** HandleAoECharm — TakeCharmOf / Uncharm; not self. */
    public static final int SPELL_AURA_AOE_CHARM = 177;
    /** HandleNoImmediateEffect — GetTotalAuraModifierByMiscValue in MagicSpellHitResult. */
    public static final int SPELL_AURA_MOD_DEBUFF_RESISTANCE = 178;
    /** HandleNoImmediateEffect — SpellCriticalBonus GetTotalAuraModifierByMiscMask. */
    public static final int SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE = 179;
    /** HandleNoImmediateEffect — SpellDamageBonusDone GetTotalAuraModifierByMiscMask. */
    public static final int SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS = 180;
    /** HandleAuraModResistenceOfStatPercent → UpdateArmor (NORMAL school only). */
    public static final int SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT = 182;
    /** HandleNoImmediateEffect — ThreatCalcHelper GetTotalAuraMultiplierByMiscMask. */
    public static final int SPELL_AURA_MOD_CRITICAL_THREAT = 183;
    /** HandleNoImmediateEffect — CalculateEffectiveMissChance GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE = 184;
    /** HandleNoImmediateEffect — CalculateEffectiveMissChance ranged GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE = 185;
    /** HandleNoImmediateEffect — MagicSpellHitResult GetTotalAuraModifierByMiscMask. */
    public static final int SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE = 186;
    /** HandleNoImmediateEffect — CalculateEffectiveCritChance GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE = 187;
    /** HandleNoImmediateEffect — CalculateEffectiveCritChance ranged GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE = 188;
    /** HandleModRating → ApplyRatingMod for each bit in misc mask. */
    public static final int SPELL_AURA_MOD_RATING = 189;
    /** HandleNoImmediateEffect — CalculateReputationGain GetTotalAuraModifierByMiscValue. */
    public static final int SPELL_AURA_MOD_FACTION_REPUTATION_GAIN = 190;
    /** HandleAuraModUseNormalSpeed → UpdateSpeed clamp by max positive amount. */
    public static final int SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED = 191;
    /** HandleModMeleeRangedSpeedPct → ApplyAttackTimePercentMod BASE+OFF+RANGED. */
    public static final int SPELL_AURA_MOD_MELEE_RANGED_HASTE = 192;
    /** HandleModCombatSpeedPct → cast + BASE+OFF+RANGED attack time %. */
    public static final int SPELL_AURA_HASTE_ALL = 193;
    /** HandleNoImmediateEffect — CalculateEffectiveCritChance GetTotalAuraModifier (spell+weapon). */
    public static final int SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE = 197;
    /** HandleNoImmediateEffect — GetHitChance GetTotalAuraModifierByMiscMask. */
    public static final int SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT = 199;
    /** HandleNoImmediateEffect — Player::GiveXP GetAurasByType product. */
    public static final int SPELL_AURA_MOD_XP_PCT = 200;
    /** HandleAuraAllowFlight → SetCanFly. */
    public static final int SPELL_AURA_FLY = 201;
    /** HandleNoImmediateEffect — CanDodge/Parry/BlockAbility misc = MeleeHitOutcome. */
    public static final int SPELL_AURA_IGNORE_COMBAT_RESULT = 202;
    /** HandleNoImmediateEffect — GetCritTakenMultiplier melee GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE = 203;
    /** HandleNoImmediateEffect — GetCritTakenMultiplier ranged GetTotalAuraModifier. */
    public static final int SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE = 204;
    /** HandleNoImmediateEffect — GetCritTakenMultiplier spell GetTotalAuraModifierByMiscMask. */
    public static final int SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE = 205;
    /** HandleAuraModIncreaseFlightSpeed → UpdateSpeed(MOVE_FLIGHT) unmounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED = 206;
    /** HandleAuraModIncreaseFlightSpeed → SetCanFly + UpdateSpeed when mounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED = 207;
    /** HandleAuraModIncreaseFlightSpeed → UpdateSpeed stack_bonus unmounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED_STACKING = 208;
    /** HandleAuraModIncreaseFlightSpeed → UpdateSpeed stack_bonus when mounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING = 209;
    /** HandleAuraModIncreaseFlightSpeed → UpdateSpeed non_stack_bonus unmounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING = 210;
    /** HandleAuraModIncreaseFlightSpeed → UpdateSpeed non_stack_bonus when mounted. */
    public static final int SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING = 211;
    /** HandleAuraModRangedAttackPowerOfStatPercent → UpdateAttackPowerAndDamage(true). */
    public static final int SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT = 212;
    /** HandleNoImmediateEffect — Player::RewardRage GetTotalAuraModifier when attacker. */
    public static final int SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT = 213;
    /** HandleArenaPreparation → UNIT_FLAG_PREPARATION + max HP/mana/energy. */
    public static final int SPELL_AURA_ARENA_PREPARATION = 215;
    /** HandleModCastingSpeed → ApplyCastTimePercentMod (same as 65). */
    public static final int SPELL_AURA_HASTE_SPELLS = 216;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_217 = 217;
    /** HandleAuraModRangedHaste → ApplyAttackTimePercentMod(RANGED). */
    public static final int SPELL_AURA_HASTE_RANGED = 218;
    /** HandleModManaRegen → UpdateManaRegen: GetStat(misc) * amount / 500. */
    public static final int SPELL_AURA_MOD_MANA_REGEN_FROM_STAT = 219;
    /** HandleAuraDetaunt → caster TauntUpdate STATE_DETAUNTED. */
    /** HandleUnused — MOD_RATING_FROM_STAT unused in TBC. */
    public static final int SPELL_AURA_UNUSED_220 = 220;
    public static final int SPELL_AURA_DETAUNT = 221;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_222 = 222;
    /** HandleNoImmediateEffect — SpellDamageBonusTaken GetTotalAuraMultiplier for AoE. */
    public static final int SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE = 229;
    /** HandleAuraModIncreaseMaxHealth → TOTAL_VALUE + preserve health %. */
    public static final int SPELL_AURA_MOD_INCREASE_MAX_HEALTH = 230;
    /** HandleModSpellDamagePercentFromAttackPower → SpellBaseDamageBonusDone. */
    public static final int SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER = 237;
    /** HandleModSpellHealingPercentFromAttackPower → SpellBaseHealingBonusDone. */
    public static final int SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER = 238;
    /** HandleAuraModScale — stacks with MOD_SCALE (61) as second factor. */
    public static final int SPELL_AURA_MOD_SCALE_2 = 239;
    /** HandleAuraModExpertise → Player::UpdateExpertise BASE + OFF. */
    public static final int SPELL_AURA_MOD_EXPERTISE = 240;
    /** HandleForceMoveForward → UNIT_FLAG2_FORCE_MOVE. */
    public static final int SPELL_AURA_FORCE_MOVE_FORWARD = 241;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_242 = 242;
    /** HandleFactionOverride → setFaction(misc) / RestoreOriginalFaction. */
    public static final int SPELL_AURA_FACTION_OVERRIDE = 243;
    /** HandleComprehendLanguage → UNIT_FLAG2_COMPREHEND_LANG. */
    public static final int SPELL_AURA_COMPREHEND_LANGUAGE = 244;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_245 = 245;
    /** HandleUnused — no modifiers. */
    public static final int SPELL_AURA_UNUSED_246 = 246;
    /** HandleAuraMirrorImage → clone caster appearance onto creature. */
    public static final int SPELL_AURA_MIRROR_IMAGE = 247;
    /** HandleNoImmediateEffect — CalculateEffectiveDodge/Parry/BlockChance. */
    public static final int SPELL_AURA_MOD_COMBAT_RESULT_CHANCE = 248;
    /** HandleNULL — apply body empty. */
    public static final int SPELL_AURA_NULL_249 = 249;
    /** HandleAuraModIncreaseHealth — same TOTAL_VALUE path as aura 34. */
    public static final int SPELL_AURA_MOD_INCREASE_HEALTH_2 = 250;
    /** HandleNULL — GetTotalAuraModifier in CalculateEffectiveDodgeChance. */
    public static final int SPELL_AURA_MOD_ENEMY_DODGE = 251;
    /** HandleUnused — no modifiers (252–260). */
    public static final int SPELL_AURA_UNUSED_252 = 252;
    public static final int SPELL_AURA_UNUSED_253 = 253;
    public static final int SPELL_AURA_UNUSED_254 = 254;
    public static final int SPELL_AURA_UNUSED_255 = 255;
    public static final int SPELL_AURA_UNUSED_256 = 256;
    public static final int SPELL_AURA_UNUSED_257 = 257;
    public static final int SPELL_AURA_UNUSED_258 = 258;
    public static final int SPELL_AURA_UNUSED_259 = 259;
    public static final int SPELL_AURA_UNUSED_260 = 260;
    /** HandleAuraPhase → SetPhaseMask(misc) / restore 1. */
    public static final int SPELL_AURA_PHASE = 261;
    /** Unit.h MAX_COMBAT_RATING. */
    public static final int MAX_COMBAT_RATING = 24;
    /** SpellSchools.h MAX_SPELL_SCHOOL — normal through arcane. */
    public static final int MAX_SPELL_SCHOOL = 7;
    /** SharedDefines.h MAX_STATS — strength through spirit. */
    public static final int MAX_STATS = 5;
    /** SharedDefines.h MAX_POWERS — mana through runic (TBC: 5). */
    public static final int MAX_POWERS = 5;

    private static final Set<Integer> KNOWN_AURAS = Set.of(
            SPELL_AURA_BIND_SIGHT, SPELL_AURA_MOD_POSSESS, SPELL_AURA_MOD_CHARM,
            SPELL_AURA_MOD_POSSESS_PET,
            SPELL_AURA_PERIODIC_HEAL, SPELL_AURA_OBS_MOD_HEALTH,
            SPELL_AURA_OBS_MOD_MANA, SPELL_AURA_PERIODIC_TRIGGER_SPELL,
            SPELL_AURA_RAID_PROC_FROM_CHARGE, SPELL_AURA_UNUSED_224,
            SPELL_AURA_RAID_PROC_FROM_CHARGE_WITH_VALUE,
            SPELL_AURA_PERIODIC_DUMMY,
            SPELL_AURA_PERIODIC_TRIGGER_SPELL_WITH_VALUE, SPELL_AURA_DETECT_STEALTH,
            SPELL_AURA_PERIODIC_ENERGIZE,
            SPELL_AURA_MOD_THREAT, SPELL_AURA_MOD_TAUNT,
            SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, SPELL_AURA_MOD_STEALTH_DETECT,
            SPELL_AURA_MOD_INVISIBILITY_DETECTION, SPELL_AURA_FAR_SIGHT,
            SPELL_AURA_MOD_CONFUSE, SPELL_AURA_MOD_FEAR, SPELL_AURA_MOD_ATTACKSPEED,
            SPELL_AURA_MOD_STUN,
            SPELL_AURA_MOD_RESISTANCE, SPELL_AURA_MOD_BASE_RESISTANCE, SPELL_AURA_MOD_RESISTANCE_PCT,
            SPELL_AURA_MOD_BASE_RESISTANCE_PCT,
            SPELL_AURA_MOD_PACIFY, SPELL_AURA_MOD_ROOT, SPELL_AURA_MOD_SILENCE, SPELL_AURA_MOD_STAT,
            SPELL_AURA_MOD_SKILL, SPELL_AURA_MOD_SKILL_TALENT,
            SPELL_AURA_MOD_STEALTH, SPELL_AURA_MOD_INVISIBILITY,
            SPELL_AURA_TRACK_CREATURES, SPELL_AURA_TRACK_RESOURCES,
            SPELL_AURA_MOD_CRIT_PERCENT, SPELL_AURA_MOD_DODGE_PERCENT, SPELL_AURA_MOD_PARRY_PERCENT,
            SPELL_AURA_MOD_BLOCK_PERCENT, SPELL_AURA_MOD_HIT_CHANCE, SPELL_AURA_MOD_SPELL_HIT_CHANCE,
            SPELL_AURA_MOD_SPELL_CRIT_CHANCE, SPELL_AURA_MOD_STALKED,
            SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL, SPELL_AURA_MOD_DAMAGE_DONE,
            SPELL_AURA_MOD_DAMAGE_TAKEN, SPELL_AURA_DAMAGE_SHIELD, SPELL_AURA_REFLECT_SPELLS,
            SPELL_AURA_EFFECT_IMMUNITY, SPELL_AURA_STATE_IMMUNITY, SPELL_AURA_SCHOOL_IMMUNITY,
            SPELL_AURA_DAMAGE_IMMUNITY, SPELL_AURA_DISPEL_IMMUNITY, SPELL_AURA_PROC_TRIGGER_SPELL,
            SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE, SPELL_AURA_MECHANIC_DURATION_MOD,
            SPELL_AURA_NULL_233,
            SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK, SPELL_AURA_MOD_DISPEL_RESIST,
            SPELL_AURA_UNUSED_236,
            SPELL_AURA_PROC_TRIGGER_DAMAGE, SPELL_AURA_PERIODIC_LEECH, SPELL_AURA_TRANSFORM,
            SPELL_AURA_MOD_DAMAGE_DONE_CREATURE, SPELL_AURA_PERIODIC_MANA_LEECH,
            SPELL_AURA_PERIODIC_HEALTH_FUNNEL, SPELL_AURA_SCHOOL_ABSORB,
            SPELL_AURA_REFLECT_SPELLS_SCHOOL, SPELL_AURA_MOD_LANGUAGE,
            SPELL_AURA_MECHANIC_IMMUNITY, SPELL_AURA_MOUNTED,
            SPELL_AURA_MOD_DAMAGE_PERCENT_DONE, SPELL_AURA_SPLIT_DAMAGE_PCT,
            SPELL_AURA_CHANNEL_DEATH_ITEM, SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN,
            SPELL_AURA_MOD_HEALTH_REGEN_PERCENT, SPELL_AURA_PERIODIC_DAMAGE_PERCENT,
            SPELL_AURA_MOD_DETECT_RANGE, SPELL_AURA_INTERRUPT_REGEN,
            SPELL_AURA_SPELL_MAGNET, SPELL_AURA_MANA_SHIELD,
            SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS, SPELL_AURA_MOD_TOTAL_THREAT,
            SPELL_AURA_ADD_FLAT_MODIFIER, SPELL_AURA_ADD_PCT_MODIFIER,
            SPELL_AURA_ADD_TARGET_TRIGGER,
            SPELL_AURA_MOD_POWER_REGEN_PERCENT, SPELL_AURA_ADD_CASTER_HIT_TRIGGER,
            SPELL_AURA_OVERRIDE_CLASS_SCRIPTS,
            SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN, SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT,
            SPELL_AURA_MOD_HEALING, SPELL_AURA_MOD_REGEN_DURING_COMBAT,
            SPELL_AURA_MOD_MECHANIC_RESISTANCE, SPELL_AURA_MOD_HEALING_PCT,
            SPELL_AURA_FORCE_REACTION,
            SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN, SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT,
            SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS, SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS,
            SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK,
            SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS, SPELL_AURA_MOD_MANA_REGEN_INTERRUPT,
            SPELL_AURA_MOD_HEALING_DONE, SPELL_AURA_MOD_HEALING_DONE_PERCENT,
            SPELL_AURA_MOD_POWER_COST_SCHOOL, SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT,
            SPELL_AURA_MOD_INCREASE_SPEED, SPELL_AURA_MOD_SPEED_ALWAYS, SPELL_AURA_MOD_SPEED_NOT_STACK,
            SPELL_AURA_MOD_DECREASE_SPEED, SPELL_AURA_MOD_INCREASE_SWIM_SPEED,
            SPELL_AURA_MOD_INCREASE_HEALTH, SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT,
            SPELL_AURA_MOD_INCREASE_ENERGY, SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT,
            SPELL_AURA_MOD_SHAPESHIFT, SPELL_AURA_MOD_PACIFY_SILENCE, SPELL_AURA_MOD_SCALE,
            SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK, SPELL_AURA_FEIGN_DEATH, SPELL_AURA_MOD_DISARM,
            SPELL_AURA_MOD_PERCENT_STAT, SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE,
            SPELL_AURA_MOD_REGEN, SPELL_AURA_MOD_POWER_REGEN,
            SPELL_AURA_WATER_BREATHING, SPELL_AURA_PREVENTS_FLEEING, SPELL_AURA_MOD_UNATTACKABLE,
            SPELL_AURA_GHOST, SPELL_AURA_MOD_ATTACK_POWER, SPELL_AURA_MOD_ATTACK_POWER_PCT,
            SPELL_AURA_UNTRACKABLE, SPELL_AURA_EMPATHY, SPELL_AURA_TRACK_STEALTHED,
            SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT, SPELL_AURA_MOD_TARGET_RESISTANCE,
            SPELL_AURA_MOD_RANGED_ATTACK_POWER, SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT,
            SPELL_AURA_WATER_WALK, SPELL_AURA_FEATHER_FALL, SPELL_AURA_HOVER,
            SPELL_AURA_MOD_MELEE_HASTE, SPELL_AURA_MOD_RANGED_HASTE, SPELL_AURA_MOD_RANGED_AMMO_HASTE,
            SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE, SPELL_AURA_SAFE_FALL,
            SPELL_AURA_MECHANIC_IMMUNITY_MASK, SPELL_AURA_RETAIN_COMBO_POINTS,
            SPELL_AURA_RESIST_PUSHBACK, SPELL_AURA_MOD_DETECTED_RANGE,
            SPELL_AURA_SPLIT_DAMAGE_FLAT, SPELL_AURA_MOD_STEALTH_LEVEL,
            SPELL_AURA_MOD_WATER_BREATHING, SPELL_AURA_MOD_REPUTATION_GAIN,
            SPELL_AURA_NO_PVP_CREDIT, SPELL_AURA_MOD_AOE_AVOIDANCE,
            SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT, SPELL_AURA_POWER_BURN_MANA,
            SPELL_AURA_MOD_CRIT_DAMAGE_BONUS, SPELL_AURA_MOD_DAMAGE_DONE_VERSUS,
            SPELL_AURA_MOD_CRIT_PERCENT_VERSUS, SPELL_AURA_DETECT_AMORE,
            SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT, SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT,
            SPELL_AURA_SPIRIT_OF_REDEMPTION, SPELL_AURA_AOE_CHARM, SPELL_AURA_MOD_DEBUFF_RESISTANCE,
            SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE, SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS,
            SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT, SPELL_AURA_MOD_CRITICAL_THREAT,
            SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE, SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE,
            SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE, SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE,
            SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE, SPELL_AURA_MOD_RATING,
            SPELL_AURA_MOD_FACTION_REPUTATION_GAIN, SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED,
            SPELL_AURA_MOD_MELEE_RANGED_HASTE, SPELL_AURA_HASTE_ALL,
            SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE,
            SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT, SPELL_AURA_MOD_XP_PCT,
            SPELL_AURA_FLY, SPELL_AURA_IGNORE_COMBAT_RESULT,
            SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE, SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE,
            SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE, SPELL_AURA_MOD_FLIGHT_SPEED,
            SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, SPELL_AURA_MOD_FLIGHT_SPEED_STACKING,
            SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING, SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING,
            SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING,
            SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT,
            SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT, SPELL_AURA_ARENA_PREPARATION,
            SPELL_AURA_HASTE_SPELLS, SPELL_AURA_UNUSED_217, SPELL_AURA_HASTE_RANGED,
            SPELL_AURA_MOD_MANA_REGEN_FROM_STAT, SPELL_AURA_UNUSED_220, SPELL_AURA_DETAUNT,
            SPELL_AURA_UNUSED_222,
            SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE, SPELL_AURA_MOD_INCREASE_MAX_HEALTH,
            SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER,
            SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER, SPELL_AURA_MOD_SCALE_2,
            SPELL_AURA_MOD_EXPERTISE, SPELL_AURA_FORCE_MOVE_FORWARD, SPELL_AURA_UNUSED_242,
            SPELL_AURA_FACTION_OVERRIDE,
            SPELL_AURA_COMPREHEND_LANGUAGE, SPELL_AURA_UNUSED_245, SPELL_AURA_UNUSED_246,
            SPELL_AURA_MIRROR_IMAGE,
            SPELL_AURA_MOD_COMBAT_RESULT_CHANCE, SPELL_AURA_NULL_249,
            SPELL_AURA_MOD_INCREASE_HEALTH_2,
            SPELL_AURA_MOD_ENEMY_DODGE,
            SPELL_AURA_UNUSED_252, SPELL_AURA_UNUSED_253, SPELL_AURA_UNUSED_254,
            SPELL_AURA_UNUSED_255, SPELL_AURA_UNUSED_256, SPELL_AURA_UNUSED_257,
            SPELL_AURA_UNUSED_258, SPELL_AURA_UNUSED_259, SPELL_AURA_UNUSED_260,
            SPELL_AURA_PHASE,
            SPELL_AURA_MOD_SHIELD_BLOCKVALUE, SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT);

    /** FactionTemplate store for FACTION_OVERRIDE LookupEntry; World wires DataDir instance. */
    private Factions factions = Factions.seeded();

    public void setFactions(Factions factions) {
        this.factions = factions != null ? factions : Factions.seeded();
    }

    /** creature_template entry to its model, for auras that name a creature; 0 = unknown. */
    private IntUnaryOperator displayOfEntry = entry -> 0;

    public void displays(IntUnaryOperator ofEntry) {
        displayOfEntry = ofEntry;
    }

    public boolean knownAura(int aura) {
        return KNOWN_AURAS.contains(aura);
    }

    /**
     * CMaNGOS HandleAuraRetainComboPoints on AURA_REMOVE_BY_EXPIRE —
     * subtract amount from combo points when a combo target is set.
     */
    public void expireRetainComboPoints(Unit target, SpellInfo sp) {
        if (!(target instanceof Player player) || !player.alive() || sp == null) {
            return;
        }
        if (sp.aura() != SPELL_AURA_RETAIN_COMBO_POINTS) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.combo.expireRetainComboPoints(amount);
    }

    /** Apply the modifier named by {@code sp.aura} to {@code target}. Unknown auras mutate nothing. */
    public void apply(Unit target, SpellInfo sp) {
        apply(null, target, sp);
    }

    /**
     * Apply with caster (CMaNGOS GetCaster). BIND_SIGHT mutates the player caster's camera.
     */
    public void apply(Unit caster, Unit target, SpellInfo sp) {
        if (target == null || sp == null) {
            return;
        }
        if (sp.aura() == SPELL_AURA_BIND_SIGHT || sp.aura() == SPELL_AURA_FAR_SIGHT) {
            bindSight(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_POSSESS) {
            modPossess(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CHARM) {
            modCharm(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_POSSESS_PET) {
            modPossessPet(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_THREAT) {
            modThreat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_TAUNT) {
            modTaunt(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_AOE_CHARM) {
            modAoeCharm(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DEBUFF_RESISTANCE) {
            modDebuffResistance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE) {
            modAttackerSpellCritChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS) {
            modFlatSpellDamageVersus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT) {
            modResistanceOfStatPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRITICAL_THREAT) {
            modCriticalThreat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE) {
            modAttackerMeleeHitChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE) {
            modAttackerRangedHitChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE) {
            modAttackerSpellHitChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE) {
            modAttackerMeleeCritChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE) {
            modAttackerRangedCritChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RATING) {
            modRating(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FACTION_REPUTATION_GAIN) {
            modFactionReputationGain(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED) {
            modUseNormalMovementSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_RANGED_HASTE) {
            modMeleeRangedHaste(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_HASTE_ALL) {
            modHasteAll(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE) {
            modAttackerSpellAndWeaponCritChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT) {
            modIncreasesSpellPctToHit(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_XP_PCT) {
            modXpPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_FLY) {
            target.sendCanFly(true);
        }
        if (sp.aura() == SPELL_AURA_IGNORE_COMBAT_RESULT) {
            modIgnoreCombatResult(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE) {
            modAttackerMeleeCritDamage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE) {
            modAttackerRangedCritDamage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE) {
            modAttackerSpellCritDamage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED) {
            modFlightSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED) {
            modFlightSpeedMounted(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_STACKING) {
            modFlightSpeedStacking(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING) {
            modFlightSpeedMountedStacking(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING) {
            modFlightSpeedNotStacking(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING) {
            modFlightSpeedMountedNotStacking(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT) {
            modRangedAttackPowerOfStatPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT) {
            modRageFromDamageDealt(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_ARENA_PREPARATION) {
            modArenaPreparation(target, true);
        }
        if (sp.aura() == SPELL_AURA_HASTE_SPELLS) {
            modCastingSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_HASTE_RANGED) {
            modRangedHaste(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MANA_REGEN_FROM_STAT) {
            modManaRegenFromStat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_DETAUNT) {
            modDetaunt(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_TOTAL_THREAT) {
            modTotalThreat(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_REGEN_PERCENT) {
            modPowerRegenPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_ADD_FLAT_MODIFIER) {
            addSpellModifier(target, sp, SpellModifiers.SPELLMOD_FLAT, true);
        }
        if (sp.aura() == SPELL_AURA_ADD_PCT_MODIFIER) {
            addSpellModifier(target, sp, SpellModifiers.SPELLMOD_PCT, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_STUN) {
            modStun(target);
        }
        if (sp.aura() == SPELL_AURA_MOD_FEAR) {
            // HandleModFear(true) → SetFleeing(true).
            if (target.control.addFearAura()) {
                target.control.setFleeing(true);
            }
        }
        if (sp.aura() == SPELL_AURA_PREVENTS_FLEEING) {
            modPreventFleeing(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CONFUSE) {
            // HandleModConfuse(true) → SetConfused(true).
            target.control.setConfused(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DISARM) {
            target.control.setDisarmed(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_UNATTACKABLE) {
            modUnattackable(target, true);
        }
        if (sp.aura() == SPELL_AURA_UNTRACKABLE) {
            modUntrackable(target, true);
        }
        if (sp.aura() == SPELL_AURA_EMPATHY) {
            modEmpathy(target, true);
        }
        if (sp.aura() == SPELL_AURA_TRACK_STEALTHED) {
            modTrackStealthed(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_STALKED) {
            modStalked(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH) {
            modStealth(target, true);
            target.concealment.addStealthStrength(sp.misc(), (sp.minDmg() + sp.maxDmg()) / 2);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH_DETECT) {
            modStealthDetect(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_DETECT_STEALTH) {
            detectStealth(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH_LEVEL) {
            modStealthLevel(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INVISIBILITY_DETECTION) {
            modInvisibilityDetect(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INVISIBILITY) {
            modInvisibility(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_TRACK_RESOURCES) {
            modTrackResources(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_TRACK_CREATURES) {
            modTrackCreatures(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SCALE) {
            modScale(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SCALE_2) {
            modScale2(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_EXPERTISE) {
            modExpertise(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_FORCE_MOVE_FORWARD) {
            forceMoveForward(target, true);
        }
        if (sp.aura() == SPELL_AURA_FACTION_OVERRIDE) {
            factionOverride(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_COMPREHEND_LANGUAGE) {
            comprehendLanguage(target, true);
        }
        if (sp.aura() == SPELL_AURA_MIRROR_IMAGE) {
            mirrorImage(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_COMBAT_RESULT_CHANCE) {
            modCombatResultChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ENEMY_DODGE) {
            modEnemyDodge(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_PHASE) {
            auraPhase(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK) {
            modCastingSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_FEIGN_DEATH) {
            modFeignDeath(target, true);
        }
        if (sp.aura() == SPELL_AURA_WATER_BREATHING) {
            modWaterBreathing(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_WATER_BREATHING) {
            modWaterBreathingPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_REPUTATION_GAIN) {
            modReputationGain(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_NO_PVP_CREDIT) {
            modNoPvpCredit(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_AOE_AVOIDANCE) {
            modAoeAvoidance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE) {
            modAoeDamageAvoidance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT) {
            modHealthRegenInCombat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_POWER_BURN_MANA) {
            modPowerBurnMana(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_DAMAGE_BONUS) {
            modCritDamageBonus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE_VERSUS) {
            modDamageDoneVersus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_PERCENT_VERSUS) {
            modCritPercentVersus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_DETECT_AMORE) {
            modDetectAmore(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT) {
            modSpellDamageOfStatPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER) {
            modSpellDamageOfAttackPower(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT) {
            modSpellHealingOfStatPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER) {
            modSpellHealingOfAttackPower(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SPIRIT_OF_REDEMPTION) {
            modSpiritOfRedemption(target, true);
        }
        if (sp.aura() == SPELL_AURA_GHOST) {
            modGhost(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACK_POWER) {
            modAttackPower(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACK_POWER_PCT) {
            modAttackPowerPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT) {
            modOffhandDamagePct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_TARGET_RESISTANCE) {
            modTargetResistance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER) {
            modRangedAttackPower(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT) {
            modRangedAttackPowerPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKSPEED) {
            modAttackSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_HASTE) {
            modMeleeHaste(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_HASTE) {
            modRangedHaste(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_AMMO_HASTE) {
            modRangedAmmoHaste(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE) {
            modResistanceExclusive(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SAFE_FALL) {
            modSafeFall(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHIELD_BLOCKVALUE) {
            modShieldBlockValue(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT) {
            modShieldBlockValuePct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_WATER_WALK) {
            target.sendWaterWalk(true);
        }
        if (sp.aura() == SPELL_AURA_FEATHER_FALL) {
            target.sendFeatherFall(true);
        }
        if (sp.aura() == SPELL_AURA_HOVER) {
            target.sendHover(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_ROOT) {
            modRoot(target, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SILENCE) {
            target.control.setSilenced(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_PACIFY) {
            target.control.setPacified(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_PACIFY_SILENCE) {
            // HandleAuraModPacifyAndSilence → pacify + silence.
            target.control.setPacified(true);
            target.control.setSilenced(true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DECREASE_SPEED) {
            modDecreaseSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_SPEED
                || sp.aura() == SPELL_AURA_MOD_SPEED_ALWAYS
                || sp.aura() == SPELL_AURA_MOD_SPEED_NOT_STACK) {
            modIncreaseSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED) {
            modIncreaseMountedSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS) {
            modMountedSpeedAlways(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK) {
            modMountedSpeedNotStack(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_SWIM_SPEED) {
            modIncreaseSwimSpeed(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHAPESHIFT) {
            modShapeshift(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE) {
            modResistance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_BASE_RESISTANCE) {
            modBaseResistance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_BASE_RESISTANCE_PCT) {
            modBaseResistancePct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_PCT) {
            modResistancePct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_STAT) {
            modStat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SKILL) {
            modSkill(target, sp, true, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SKILL_TALENT) {
            modSkill(target, sp, true, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_PERCENT_STAT) {
            modPercentStat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE) {
            modTotalStatPercentage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_PERCENT) {
            modCritPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DODGE_PERCENT) {
            modDodgePercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_PARRY_PERCENT) {
            modParryPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_BLOCK_PERCENT) {
            modBlockPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HIT_CHANCE) {
            modHitChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HIT_CHANCE) {
            modSpellHitChance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_CRIT_CHANCE) {
            modSpellCritChanceAura(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL) {
            modSpellCritChanceSchool(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE) {
            modDamageDone(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_TAKEN) {
            modDamageTaken(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN) {
            modRangedDamageTaken(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT) {
            modRangedDamageTakenPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING) {
            modHealing(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_REGEN_DURING_COMBAT) {
            modRegenDuringCombat(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MECHANIC_RESISTANCE) {
            modMechanicResistance(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_DURATION_MOD) {
            mechanicDurationMod(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK) {
            mechanicDurationModNotStack(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DISPEL_RESIST) {
            modDispelResist(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_PCT) {
            modHealingPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_FORCE_REACTION) {
            modForceReaction(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN) {
            modMeleeDamageTaken(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT) {
            modMeleeDamageTakenPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS) {
            modRangedAttackPowerAttackerBonus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS && target.alive()) {
            target.damageTaken.applyMeleeAttackPowerAttackerBonus((sp.minDmg() + sp.maxDmg()) / 2, true);
        }
        if (sp.aura() == SPELL_AURA_DAMAGE_SHIELD) {
            modDamageShield(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SCHOOL_ABSORB) {
            modSchoolAbsorb(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MANA_SHIELD) {
            modManaShield(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_REFLECT_SPELLS) {
            modReflectSpells(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_REFLECT_SPELLS_SCHOOL) {
            modReflectSpellsSchool(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_LANGUAGE) {
            modLanguage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_IMMUNITY) {
            modMechanicImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_IMMUNITY_MASK) {
            modMechanicImmunityMask(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_RESIST_PUSHBACK) {
            modResistPushback(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOUNTED) {
            modMounted(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SPLIT_DAMAGE_PCT) {
            modSplitDamagePct(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SPLIT_DAMAGE_FLAT) {
            modSplitDamageFlat(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_CHANNEL_DEATH_ITEM) {
            modChannelDeathItem(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN) {
            modDamagePercentTaken(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALTH_REGEN_PERCENT) {
            modHealthRegenPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DETECT_RANGE) {
            modDetectRange(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DETECTED_RANGE) {
            modDetectedRange(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_INTERRUPT_REGEN) {
            modInterruptRegen(target, true);
        }
        if (sp.aura() == SPELL_AURA_SPELL_MAGNET) {
            modSpellMagnet(caster, target, true);
        }
        if (sp.aura() == SPELL_AURA_ADD_CASTER_HIT_TRIGGER) {
            modCasterHitTrigger(caster, target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_OVERRIDE_CLASS_SCRIPTS) {
            overrideClassScripts(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_EFFECT_IMMUNITY) {
            modEffectImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_STATE_IMMUNITY) {
            modStateImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_SCHOOL_IMMUNITY) {
            modSchoolImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_DAMAGE_IMMUNITY) {
            modDamageImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_DISPEL_IMMUNITY) {
            modDispelImmunity(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_PROC_TRIGGER_DAMAGE) {
            modProcTriggerDamage(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_TRANSFORM) {
            modTransform(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE_CREATURE) {
            modDamageDoneCreature(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS) {
            modMeleeAttackPowerVersus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS) {
            modRangedAttackPowerVersus(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_PERCENT_DONE) {
            modDamagePercentDone(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_MANA_REGEN_INTERRUPT) {
            modManaRegenInterrupt(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_DONE) {
            modHealingDone(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_DONE_PERCENT) {
            modHealingDonePercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_COST_SCHOOL) {
            modPowerCostSchool(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT) {
            modPowerCostSchoolPct(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH
                || sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH_2) {
            modIncreaseHealth(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT) {
            modIncreaseHealthPercent(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_MAX_HEALTH) {
            modIncreaseMaxHealth(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_ENERGY) {
            modIncreaseEnergy(target, sp, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT) {
            modIncreaseEnergyPercent(target, sp, true);
        }
    }

    /** Reverse {@link #apply} for auras that mutate stats (CMaNGOS Aura::ApplyModifier(false)). */
    public void unapply(Unit target, SpellInfo sp) {
        unapply(null, target, sp);
    }

    /** Unapply with caster (BIND_SIGHT resets the player caster camera). */
    public void unapply(Unit caster, Unit target, SpellInfo sp) {
        if (target == null || sp == null) {
            return;
        }
        if (sp.aura() == SPELL_AURA_BIND_SIGHT || sp.aura() == SPELL_AURA_FAR_SIGHT) {
            bindSight(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_POSSESS) {
            modPossess(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CHARM) {
            modCharm(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_POSSESS_PET) {
            modPossessPet(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_THREAT) {
            modThreat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_TAUNT) {
            modTaunt(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_AOE_CHARM) {
            modAoeCharm(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DEBUFF_RESISTANCE) {
            modDebuffResistance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE) {
            modAttackerSpellCritChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS) {
            modFlatSpellDamageVersus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT) {
            modResistanceOfStatPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRITICAL_THREAT) {
            modCriticalThreat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE) {
            modAttackerMeleeHitChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE) {
            modAttackerRangedHitChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE) {
            modAttackerSpellHitChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE) {
            modAttackerMeleeCritChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE) {
            modAttackerRangedCritChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RATING) {
            modRating(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FACTION_REPUTATION_GAIN) {
            modFactionReputationGain(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED) {
            modUseNormalMovementSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_RANGED_HASTE) {
            modMeleeRangedHaste(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_HASTE_ALL) {
            modHasteAll(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE) {
            modAttackerSpellAndWeaponCritChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT) {
            modIncreasesSpellPctToHit(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_XP_PCT) {
            modXpPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_FLY) {
            target.sendCanFly(false);
        }
        if (sp.aura() == SPELL_AURA_IGNORE_COMBAT_RESULT) {
            modIgnoreCombatResult(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE) {
            modAttackerMeleeCritDamage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE) {
            modAttackerRangedCritDamage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE) {
            modAttackerSpellCritDamage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED) {
            modFlightSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED) {
            modFlightSpeedMounted(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_STACKING) {
            modFlightSpeedStacking(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING) {
            modFlightSpeedMountedStacking(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING) {
            modFlightSpeedNotStacking(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING) {
            modFlightSpeedMountedNotStacking(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_OF_STAT_PERCENT) {
            modRangedAttackPowerOfStatPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT) {
            modRageFromDamageDealt(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_ARENA_PREPARATION) {
            modArenaPreparation(target, false);
        }
        if (sp.aura() == SPELL_AURA_HASTE_SPELLS) {
            modCastingSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_HASTE_RANGED) {
            modRangedHaste(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MANA_REGEN_FROM_STAT) {
            modManaRegenFromStat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_DETAUNT) {
            modDetaunt(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_TOTAL_THREAT) {
            modTotalThreat(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_REGEN_PERCENT) {
            modPowerRegenPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_ADD_FLAT_MODIFIER) {
            addSpellModifier(target, sp, SpellModifiers.SPELLMOD_FLAT, false);
        }
        if (sp.aura() == SPELL_AURA_ADD_PCT_MODIFIER) {
            addSpellModifier(target, sp, SpellModifiers.SPELLMOD_PCT, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE) {
            modResistance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_BASE_RESISTANCE) {
            modBaseResistance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_BASE_RESISTANCE_PCT) {
            modBaseResistancePct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_PCT) {
            modResistancePct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_STAT) {
            modStat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SKILL) {
            modSkill(target, sp, false, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SKILL_TALENT) {
            modSkill(target, sp, false, true);
        }
        if (sp.aura() == SPELL_AURA_MOD_PERCENT_STAT) {
            modPercentStat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_TOTAL_STAT_PERCENTAGE) {
            modTotalStatPercentage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_PERCENT) {
            modCritPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DODGE_PERCENT) {
            modDodgePercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_PARRY_PERCENT) {
            modParryPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_BLOCK_PERCENT) {
            modBlockPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HIT_CHANCE) {
            modHitChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HIT_CHANCE) {
            modSpellHitChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_CRIT_CHANCE) {
            modSpellCritChanceAura(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL) {
            modSpellCritChanceSchool(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE) {
            modDamageDone(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_TAKEN) {
            modDamageTaken(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN) {
            modRangedDamageTaken(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT) {
            modRangedDamageTakenPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING) {
            modHealing(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_REGEN_DURING_COMBAT) {
            modRegenDuringCombat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MECHANIC_RESISTANCE) {
            modMechanicResistance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_DURATION_MOD) {
            mechanicDurationMod(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK) {
            mechanicDurationModNotStack(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DISPEL_RESIST) {
            modDispelResist(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_PCT) {
            modHealingPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_FORCE_REACTION) {
            modForceReaction(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN) {
            modMeleeDamageTaken(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT) {
            modMeleeDamageTakenPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS) {
            modRangedAttackPowerAttackerBonus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS) {
            target.damageTaken.applyMeleeAttackPowerAttackerBonus((sp.minDmg() + sp.maxDmg()) / 2, false);
        }
        if (sp.aura() == SPELL_AURA_DAMAGE_SHIELD) {
            modDamageShield(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SCHOOL_ABSORB) {
            modSchoolAbsorb(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MANA_SHIELD) {
            modManaShield(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_REFLECT_SPELLS) {
            modReflectSpells(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_REFLECT_SPELLS_SCHOOL) {
            modReflectSpellsSchool(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_LANGUAGE) {
            modLanguage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_IMMUNITY) {
            modMechanicImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MECHANIC_IMMUNITY_MASK) {
            modMechanicImmunityMask(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_RESIST_PUSHBACK) {
            modResistPushback(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOUNTED) {
            modMounted(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SPLIT_DAMAGE_PCT) {
            modSplitDamagePct(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SPLIT_DAMAGE_FLAT) {
            modSplitDamageFlat(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_CHANNEL_DEATH_ITEM) {
            modChannelDeathItem(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN) {
            modDamagePercentTaken(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALTH_REGEN_PERCENT) {
            modHealthRegenPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DETECT_RANGE) {
            modDetectRange(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DETECTED_RANGE) {
            modDetectedRange(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_INTERRUPT_REGEN) {
            modInterruptRegen(target, false);
        }
        if (sp.aura() == SPELL_AURA_SPELL_MAGNET) {
            modSpellMagnet(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_ADD_CASTER_HIT_TRIGGER) {
            modCasterHitTrigger(caster, target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_OVERRIDE_CLASS_SCRIPTS) {
            overrideClassScripts(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_EFFECT_IMMUNITY) {
            modEffectImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_STATE_IMMUNITY) {
            modStateImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SCHOOL_IMMUNITY) {
            modSchoolImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_DAMAGE_IMMUNITY) {
            modDamageImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_DISPEL_IMMUNITY) {
            modDispelImmunity(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_PROC_TRIGGER_DAMAGE) {
            modProcTriggerDamage(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_TRANSFORM) {
            modTransform(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE_CREATURE) {
            modDamageDoneCreature(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS) {
            modMeleeAttackPowerVersus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS) {
            modRangedAttackPowerVersus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_PERCENT_DONE) {
            modDamagePercentDone(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MANA_REGEN_INTERRUPT) {
            modManaRegenInterrupt(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_DONE) {
            modHealingDone(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALING_DONE_PERCENT) {
            modHealingDonePercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_COST_SCHOOL) {
            modPowerCostSchool(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_POWER_COST_SCHOOL_PCT) {
            modPowerCostSchoolPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH
                || sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH_2) {
            modIncreaseHealth(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_HEALTH_PERCENT) {
            modIncreaseHealthPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_MAX_HEALTH) {
            modIncreaseMaxHealth(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_ENERGY) {
            modIncreaseEnergy(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_ENERGY_PERCENT) {
            modIncreaseEnergyPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_STUN) {
            // HandleAuraModStun(false) → SetStunned(false) only when no MOD_STUN remain.
            if (target.control.removeStunAura()) {
                target.control.setStunned(false);
                // SetImmobilizedState(false): keep rooted while MOD_ROOT still active.
                if (target.control.rootAuraCount() == 0) {
                    target.setRooted(false);
                    target.sendMoveRoot(false);
                }
            }
        }
        if (sp.aura() == SPELL_AURA_MOD_FEAR) {
            // HandleModFear(false) → SetFleeing(false) only when no MOD_FEAR remain.
            if (target.control.removeFearAura()) {
                target.control.setFleeing(false);
            }
        }
        if (sp.aura() == SPELL_AURA_PREVENTS_FLEEING) {
            modPreventFleeing(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CONFUSE) {
            // HandleModConfuse(false) → SetConfused(false) only when no MOD_CONFUSE remain.
            target.control.setConfused(target.applied.has(SPELL_AURA_MOD_CONFUSE));
        }
        if (sp.aura() == SPELL_AURA_MOD_DISARM) {
            // HandleAuraModDisarm(false): another disarm keeps the flag.
            target.control.setDisarmed(target.applied.has(SPELL_AURA_MOD_DISARM));
        }
        if (sp.aura() == SPELL_AURA_MOD_UNATTACKABLE) {
            modUnattackable(target, false);
        }
        if (sp.aura() == SPELL_AURA_UNTRACKABLE) {
            modUntrackable(target, false);
        }
        if (sp.aura() == SPELL_AURA_EMPATHY) {
            modEmpathy(target, false);
        }
        if (sp.aura() == SPELL_AURA_TRACK_STEALTHED) {
            modTrackStealthed(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_STALKED) {
            modStalked(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH) {
            modStealth(target, false);
            target.concealment.addStealthStrength(sp.misc(), -(sp.minDmg() + sp.maxDmg()) / 2);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH_DETECT) {
            modStealthDetect(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_DETECT_STEALTH) {
            detectStealth(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_STEALTH_LEVEL) {
            modStealthLevel(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INVISIBILITY_DETECTION) {
            modInvisibilityDetect(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INVISIBILITY) {
            modInvisibility(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_TRACK_RESOURCES) {
            modTrackResources(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_TRACK_CREATURES) {
            modTrackCreatures(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SCALE) {
            modScale(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SCALE_2) {
            modScale2(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_EXPERTISE) {
            modExpertise(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_FORCE_MOVE_FORWARD) {
            forceMoveForward(target, false);
        }
        if (sp.aura() == SPELL_AURA_FACTION_OVERRIDE) {
            factionOverride(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_COMPREHEND_LANGUAGE) {
            comprehendLanguage(target, false);
        }
        if (sp.aura() == SPELL_AURA_MIRROR_IMAGE) {
            mirrorImage(caster, target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_COMBAT_RESULT_CHANCE) {
            modCombatResultChance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ENEMY_DODGE) {
            modEnemyDodge(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_PHASE) {
            auraPhase(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CASTING_SPEED_NOT_STACK) {
            modCastingSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_FEIGN_DEATH) {
            modFeignDeath(target, false);
        }
        if (sp.aura() == SPELL_AURA_WATER_BREATHING) {
            modWaterBreathing(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_WATER_BREATHING) {
            modWaterBreathingPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_REPUTATION_GAIN) {
            modReputationGain(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_NO_PVP_CREDIT) {
            modNoPvpCredit(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_AOE_AVOIDANCE) {
            modAoeAvoidance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE) {
            modAoeDamageAvoidance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT) {
            modHealthRegenInCombat(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_POWER_BURN_MANA) {
            modPowerBurnMana(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_DAMAGE_BONUS) {
            modCritDamageBonus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_DAMAGE_DONE_VERSUS) {
            modDamageDoneVersus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_CRIT_PERCENT_VERSUS) {
            modCritPercentVersus(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_DETECT_AMORE) {
            modDetectAmore(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT) {
            modSpellDamageOfStatPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER) {
            modSpellDamageOfAttackPower(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT) {
            modSpellHealingOfStatPercent(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER) {
            modSpellHealingOfAttackPower(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SPIRIT_OF_REDEMPTION) {
            modSpiritOfRedemption(target, false);
        }
        if (sp.aura() == SPELL_AURA_GHOST) {
            modGhost(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACK_POWER) {
            modAttackPower(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACK_POWER_PCT) {
            modAttackPowerPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_OFFHAND_DAMAGE_PCT) {
            modOffhandDamagePct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_TARGET_RESISTANCE) {
            modTargetResistance(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER) {
            modRangedAttackPower(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_ATTACK_POWER_PCT) {
            modRangedAttackPowerPct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ATTACKSPEED) {
            modAttackSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MELEE_HASTE) {
            modMeleeHaste(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_HASTE) {
            modRangedHaste(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RANGED_AMMO_HASTE) {
            modRangedAmmoHaste(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE) {
            modResistanceExclusive(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_SAFE_FALL) {
            modSafeFall(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHIELD_BLOCKVALUE) {
            modShieldBlockValue(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHIELD_BLOCKVALUE_PCT) {
            modShieldBlockValuePct(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_WATER_WALK) {
            target.sendWaterWalk(false);
        }
        if (sp.aura() == SPELL_AURA_FEATHER_FALL) {
            target.sendFeatherFall(false);
        }
        if (sp.aura() == SPELL_AURA_HOVER) {
            target.sendHover(false);
        }
        if (sp.aura() == SPELL_AURA_MOD_ROOT) {
            // HandleAuraModRoot(false) → SetImmobilizedState(false) only when no other MOD_ROOT.
            modRoot(target, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SILENCE) {
            // HandleAuraModSilence(false): another silence keeps the flag.
            target.control.setSilenced(silencedByOther(target));
        }
        if (sp.aura() == SPELL_AURA_MOD_PACIFY) {
            // HandleAuraModPacify(false): another pacify keeps the flag.
            target.control.setPacified(pacifiedByOther(target));
        }
        if (sp.aura() == SPELL_AURA_MOD_PACIFY_SILENCE) {
            target.control.setPacified(pacifiedByOther(target));
            target.control.setSilenced(silencedByOther(target));
        }
        if (sp.aura() == SPELL_AURA_MOD_DECREASE_SPEED) {
            modDecreaseSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_SPEED
                || sp.aura() == SPELL_AURA_MOD_SPEED_ALWAYS
                || sp.aura() == SPELL_AURA_MOD_SPEED_NOT_STACK) {
            modIncreaseSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED) {
            modIncreaseMountedSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS) {
            modMountedSpeedAlways(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK) {
            modMountedSpeedNotStack(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_INCREASE_SWIM_SPEED) {
            modIncreaseSwimSpeed(target, sp, false);
        }
        if (sp.aura() == SPELL_AURA_MOD_SHAPESHIFT) {
            // HandleAuraModShapeshift(false) → SetShapeshiftForm(FORM_NONE). Apply removes other
            // shapeshift auras first, so only one form is active at a time.
            modShapeshift(target, sp, false);
        }
    }

    /**
     * Aura 36 — CMaNGOS HandleAuraModShapeshift: misc = ShapeshiftForm → UNIT_FIELD_BYTES_2 byte 3.
     * {@link Forms} does the rest: model, power, claws and passive spells.
     */
    private static void modShapeshift(Unit target, SpellInfo sp, boolean apply) {
        if (apply) {
            target.setShapeshiftForm(sp.misc());
        } else {
            target.setShapeshiftForm(Unit.FORM_NONE);
        }
    }

    /**
     * Aura 15 — CMaNGOS HandleModDecreaseArmor: TOTAL_VALUE on physical armor
     * ({@code UNIT_FIELD_RESISTANCES} school 0).
     */
    /**
     * Aura 22 — CMaNGOS HandleAuraModResistance: school bits in EffectMiscValue, TOTAL_VALUE amount,
     * then ApplyResistanceBuffModsMod for the character sheet bonus/malus columns.
     */
    private static void modResistance(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            int delta = apply ? amount : -amount;
            int resistField = UpdateFields.UNIT_FIELD_RESISTANCES + i;
            target.applied.scaled.add(target, resistField, delta);
            int buffBase = amount > 0
                    ? UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE
                    : UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE;
            int buffField = buffBase + i;
            target.setInt(buffField, target.getInt(buffField) + delta);
        }
    }

    /**
     * Aura 83 — CMaNGOS HandleModBaseResistance → BASE_VALUE per school bit.
     * Updates UNIT_FIELD_RESISTANCES only (no ApplyResistanceBuffModsMod).
     */
    private static void modBaseResistance(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            int resistField = UpdateFields.UNIT_FIELD_RESISTANCES + i;
            target.setInt(resistField, target.getInt(resistField) + delta);
        }
    }

    /**
     * Aura 142 — CMaNGOS HandleAuraModBaseResistancePercent → BASE_PCT per school bit.
     * Scales UNIT_FIELD_RESISTANCES only (no buff columns).
     */
    private static void modBaseResistancePct(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            if (i == 0 && target instanceof Player p) {
                p.armor.modifyItemArmorPercent(amount, apply);
                continue;
            }
            target.applied.scaled.percent(target, UpdateFields.UNIT_FIELD_RESISTANCES + i, amount, apply);
        }
    }

    /**
     * Aura 101 — CMaNGOS HandleModResistancePercent → TOTAL_PCT per school bit;
     * sheet buff columns get the resistance delta (ApplyResistanceBuffModsMod).
     */
    private static void modResistancePct(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            int resistField = UpdateFields.UNIT_FIELD_RESISTANCES + i;
            int change = target.applied.scaled.percent(target, resistField, amount, apply);
            int buffBase = amount > 0
                    ? UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE
                    : UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE;
            int buffField = buffBase + i;
            target.setInt(buffField, target.getInt(buffField) + change);
        }
    }

    /**
     * Aura 29 — CMaNGOS HandleAuraModStat: misc is stat index (0–4) or &lt; 0 for all stats;
     * TOTAL_VALUE amount then ApplyStatBuffMod for POSSTAT/NEGSTAT columns.
     * Stamina → UpdateMaxHealth; intellect → UpdateMaxPower(MANA) for players.
     */
    private static void modStat(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int misc = sp.misc();
        if (misc < -2 || misc > 4) {
            return;
        }
        boolean touchSta = false;
        boolean touchInt = false;
        int stamina = target.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int intellect = target.getInt(UpdateFields.UNIT_FIELD_STAT3);
        for (int i = 0; i < MAX_STATS; i++) {
            if (misc >= 0 && misc != i) {
                continue;
            }
            int delta = apply ? amount : -amount;
            int statField = UpdateFields.UNIT_FIELD_STAT0 + i;
            target.applied.scaled.add(target, statField, delta);
            int buffBase = amount > 0
                    ? UpdateFields.UNIT_FIELD_POSSTAT0
                    : UpdateFields.UNIT_FIELD_NEGSTAT0;
            int buffField = buffBase + i;
            target.setInt(buffField, target.getInt(buffField) + delta);
            if (i == 2) {
                touchSta = true;
            }
            if (i == 3) {
                touchInt = true;
            }
        }
        if (target instanceof Player p) {
            if (touchSta) {
                p.pools.recalculateMaxHealthFromStamina();
            }
            if (touchInt) {
                p.pools.recalculateMaxManaFromIntellect();
            }
        } else if (target instanceof Creature body && body.playerControlledPet) {
            fitCompanionPools(body, stamina, intellect);
        }
    }

    /**
     * The body of a companion got another stamina or intellect than {@code stamina} and {@code intellect}. Its stat fields hold what
     * the auras give; the first points are worth less, so what a point brings depends on those of the character.
     */
    public static void fitCompanionPools(Creature body, int stamina, int intellect) {
        Player snap = body.representedCharacter;
        if (snap == null) {
            return;
        }
        int own = snap.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int health = snap.pools.healthPoolForStamina(own + body.getInt(UpdateFields.UNIT_FIELD_STAT2))
                - snap.pools.healthPoolForStamina(own + stamina);
        health = Math.round(health * snap.applied.scaled.factor(UpdateFields.UNIT_FIELD_MAXHEALTH));
        if (health != 0) {
            scalePool(body, UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_HEALTH, Math.max(1, body.maxHealth() + health));
        }
        own = snap.getInt(UpdateFields.UNIT_FIELD_STAT3);
        int mana = snap.pools.manaPoolForIntellect(own + body.getInt(UpdateFields.UNIT_FIELD_STAT3))
                - snap.pools.manaPoolForIntellect(own + intellect);
        mana = Math.round(mana * snap.applied.scaled.factor(UpdateFields.UNIT_FIELD_MAXPOWER1));
        if (mana != 0) {
            scalePool(body, UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_POWER1,
                    Math.max(0, body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1) + mana));
        }
    }

    private static void scalePool(Creature body, int maxField, int currentField, int max) {
        int oldMax = body.getInt(maxField);
        int oldCurrent = body.getInt(currentField);
        body.setInt(maxField, max);
        if (oldMax <= 0) {
            return;
        }
        int current = (int) ((long) oldCurrent * max / oldMax);
        if (current < 0) {
            current = 0;
        }
        if (current > max) {
            current = max;
        }
        body.setInt(currentField, current);
    }

    /**
     * Aura 73 — CMaNGOS HandleModPowerCost: misc school mask →
     * UNIT_FIELD_POWER_COST_MODIFIER + school += amount.
     */
    private static void modPowerCostSchool(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            int field = UpdateFields.UNIT_FIELD_POWER_COST_MODIFIER + i;
            target.setInt(field, target.getInt(field) + delta);
        }
    }

    /**
     * Aura 72 — CMaNGOS HandleModPowerCostPCT: school bits in EffectMiscValue,
     * UNIT_FIELD_POWER_COST_MULTIPLIER += amount/100 (signed float).
     */
    private static void modPowerCostSchoolPct(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        float delta = (apply ? amount : -amount) / 100.0f;
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            int field = UpdateFields.UNIT_FIELD_POWER_COST_MULTIPLIER + i;
            target.setFloat(field, target.getFloat(field) + delta);
        }
    }

    /** Aura 134 — HandleAuraModRegenInterrupt → UpdateManaRegen interrupt %. */
    private static void modManaRegenInterrupt(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            if (target instanceof Creature body) {
                // Counts for the character of a companion; nobody asks this of an enemy.
                body.manaAuras.whileCasting((sp.minDmg() + sp.maxDmg()) / 2, apply);
            }
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.recovery.applyManaRegenInterruptMod(amount, apply);
    }

    /** Aura 219 — HandleModManaRegen → UpdateManaRegen GetStat(misc)*amount/500. */
    private static void modManaRegenFromStat(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            if (target instanceof Creature body) {
                // Counts for the character of a companion; nobody asks this of an enemy.
                body.manaAuras.fromStat(sp.misc(), (sp.minDmg() + sp.maxDmg()) / 2, apply);
            }
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int stat = sp.misc();
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        player.recovery.applyManaRegenFromStatMod(stat, amount, apply);
    }

    /**
     * Aura 135 — CMaNGOS HandleModHealingDone → UpdateSpellHealingBonus:
     * SpellBaseHealingBonusDone plus PLAYER_FIELD_MOD_HEALING_DONE_POS for players.
     */
    private static void modHealingDone(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0 || sp.misc() == 0) {
            return;
        }
        target.healing.applyFlatHealingDoneMod(sp.misc(), amount, apply);
        if (!(target instanceof Player)) {
            return;
        }
        int delta = apply ? amount : -amount;
        target.setInt(UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS,
                target.getInt(UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS) + delta);
    }

    /** HandleNoImmediateEffect MOD_HEALING_DONE_PERCENT — SpellHealingBonusDone product. */
    private static void modHealingDonePercent(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.healing.applyHealingDonePctMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_DAMAGE_TAKEN — mask+amount for MeleeDamageBonusTaken. */
    private static void modDamageTaken(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageTaken.applyDamageTakenMod(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_RANGED_DAMAGE_TAKEN — flat for RANGED_ATTACK. */
    private static void modRangedDamageTaken(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyRangedDamageTakenMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_RANGED_DAMAGE_TAKEN_PCT — pct for RANGED_ATTACK. */
    private static void modRangedDamageTakenPct(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyRangedDamageTakenPctMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_HEALING — mask+amount for SpellBaseHealingBonusTaken. */
    private static void modHealing(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.healing.applyHealingTakenMod(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_REGEN_DURING_COMBAT — GetTotalAuraModifier in RegenerateHealth. */
    private static void modRegenDuringCombat(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.regeneration.applyRegenDuringCombatMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_MECHANIC_RESISTANCE — misc mechanic + amount %. */
    private static void modMechanicResistance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mechanic = sp.misc();
        if (amount == 0 || mechanic == 0) {
            return;
        }
        target.resistance.applyMechanicResistanceMod(mechanic, amount, apply);
    }

    /** Aura 232 — CMaNGOS HandleNoImmediateEffect; CalculateAuraDuration stacking. */
    private static void mechanicDurationMod(Unit target, SpellInfo sp, boolean apply) {
        if (target == null) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mechanic = sp.misc();
        if (amount == 0 || mechanic == 0) {
            return;
        }
        target.resistance.applyMechanicDurationMod(mechanic, amount, apply);
    }

    /** Aura 234 — CMaNGOS HandleNoImmediateEffect; max-negative not-stack. */
    private static void mechanicDurationModNotStack(Unit target, SpellInfo sp, boolean apply) {
        if (target == null) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mechanic = sp.misc();
        if (amount == 0 || mechanic == 0) {
            return;
        }
        target.resistance.applyMechanicDurationModNotStack(mechanic, amount, apply);
    }

    /** Aura 235 — CMaNGOS HandleAuraModDispelResist; tracked for ProcessDispelList. */
    private static void modDispelResist(Unit target, SpellInfo sp, boolean apply) {
        if (target == null) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.resistance.applyDispelResistMod(amount, apply);
    }

    /** HandleModHealingPCT — store amount for SpellHealingBonusTaken max+/-. */
    private static void modHealingPct(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.healing.applyHealingTakenPctMod(amount, apply);
    }

    /** HandleForceReaction — misc faction id, amount = ReputationRank. */
    private static void modForceReaction(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int factionId = sp.misc();
        if (factionId == 0) {
            return;
        }
        int rank = (sp.minDmg() + sp.maxDmg()) / 2;
        player.reputations.applyForceReaction(factionId, rank, apply);
    }

    /** HandleNoImmediateEffect MOD_MELEE_DAMAGE_TAKEN — flat for BASE/OFFHAND_ATTACK. */
    private static void modMeleeDamageTaken(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyMeleeDamageTakenMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_MELEE_DAMAGE_TAKEN_PCT — pct for BASE/OFFHAND_ATTACK. */
    private static void modMeleeDamageTakenPct(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyMeleeDamageTakenPctMod(amount, apply);
    }

    /** HandleNoImmediateEffect RANGED_ATTACK_POWER_ATTACKER_BONUS — AP for ranged hitters. */
    private static void modRangedAttackPowerAttackerBonus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyRangedAttackPowerAttackerBonus(amount, apply);
    }

    /** HandleNoImmediateEffect DAMAGE_SHIELD — store for DealMeleeDamage reflect. */
    private static void modDamageShield(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        int schoolMask = sp.school();
        if (apply) {
            target.answers.addDamageShield(sp.id(), amount, schoolMask);
        } else {
            target.answers.removeDamageShield(sp.id(), amount, schoolMask);
        }
    }

    /** HandleSchoolAbsorb — store pool; consume in CalculateAbsorbAndResist. */
    private static void modSchoolAbsorb(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount <= 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            target.shields.addSchoolAbsorb(sp.id(), amount, schoolMask);
        } else {
            target.shields.removeSchoolAbsorb(sp.id(), schoolMask);
        }
    }

    /** HandleManaShield — pool + school mask; {@link Drains#shield} sets what it costs. */
    private static void modManaShield(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount <= 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            target.shields.addManaShield(sp.id(), amount, schoolMask, MANA_SHIELD_DEFAULT_MULTIPLIER);
        } else {
            target.shields.removeManaShield(sp.id(), schoolMask);
        }
    }

    /** HandleNoImmediateEffect REFLECT_SPELLS — GetTotalAuraModifier for GetReflectChance. */
    private static void modReflectSpells(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.answers.applyReflectSpells(amount, apply);
    }

    /** HandleNoImmediateEffect REFLECT_SPELLS_SCHOOL — misc mask + amount for GetReflectChance. */
    private static void modReflectSpellsSchool(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.answers.applyReflectSpellsSchool(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_LANGUAGE — miscvalue is language id (0 = universal). */
    private static void modLanguage(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        target.applyModLanguage(sp.misc(), apply);
    }

    /** HandleModMechanicImmunity — ApplySpellImmune(IMMUNITY_MECHANIC, EffectMiscValue). */
    private static void modMechanicImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int mechanic = sp.misc();
        if (mechanic == 0) {
            return;
        }
        target.immunities.applyMechanicImmunity(mechanic, apply);
    }

    /** HandleModMechanicImmunityMask — misc is mechanic flag bitmask. */
    private static void modMechanicImmunityMask(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        target.immunities.applyMechanicImmunityMask(mask, apply);
    }

    /** HandleNoImmediateEffect RESIST_PUSHBACK — Spell::Delayed chance. */
    private static void modResistPushback(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.resistance.applyResistPushbackMod(amount, apply);
    }

    /**
     * HandleAuraMounted — misc is the creature_template entry of the mount. Without that template the amount is the
     * display id.
     */
    private void modMounted(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int ofCreature = sp.misc() > 0 ? displayOfEntry.applyAsInt(sp.misc()) : 0;
        int displayId = ofCreature > 0 ? ofCreature : (sp.minDmg() + sp.maxDmg()) / 2;
        if (apply && displayId <= 0) {
            return;
        }
        target.mount(displayId, apply);
    }

    /** HandleNoImmediateEffect SPLIT_DAMAGE_PCT — store pct + school mask + caster. */
    private static void modSplitDamagePct(Unit caster, Unit target, SpellInfo sp,
                                          boolean apply) {
        if (apply && (!target.alive() || caster == null)) {
            return;
        }
        int pct = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (pct <= 0 || mask == 0) {
            return;
        }
        if (apply) {
            target.shields.addSplitDamagePct(sp.id(), pct, mask, caster);
        } else {
            target.shields.removeSplitDamagePct(sp.id(), pct, mask, caster);
        }
    }

    /** HandleNoImmediateEffect SPLIT_DAMAGE_FLAT — store flat + school mask + caster. */
    private static void modSplitDamageFlat(Unit caster, Unit target, SpellInfo sp,
                                           boolean apply) {
        if (apply && (!target.alive() || caster == null)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount <= 0 || mask == 0) {
            return;
        }
        if (apply) {
            target.shields.addSplitDamageFlat(sp.id(), amount, mask, caster);
        } else {
            target.shields.removeSplitDamageFlat(sp.id(), amount, mask, caster);
        }
    }

    /**
     * HandleChannelDeathItem — store on apply; non-death unapply clears without create
     * (death path uses {@link ChannelDeathItems#grantOnDeath}).
     */
    private static void modChannelDeathItem(Unit caster, Unit target, SpellInfo sp,
                                            boolean apply) {
        if (!target.alive() || caster == null) {
            return;
        }
        int count = (sp.minDmg() + sp.maxDmg()) / 2;
        int itemId = sp.misc();
        if (count <= 0 || itemId <= 0) {
            return;
        }
        if (apply) {
            target.answers.addChannelDeathItem(sp.id(), itemId, count, caster);
        } else {
            target.answers.removeChannelDeathItem(sp.id(), itemId, count, caster);
        }
    }

    /** HandleNoImmediateEffect MOD_DAMAGE_PERCENT_TAKEN — mask+pct for DamageBonusTaken. */
    private static void modDamagePercentTaken(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageTaken.applyDamageTakenPctMod(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_HEALTH_REGEN_PERCENT — OOC RegenerateHealth multiplier. */
    private static void modHealthRegenPercent(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.regeneration.applyHealthRegenPctMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_DETECT_RANGE — yards added in GetAttackDistance. */
    private static void modDetectRange(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.concealment.applyDetectRangeMod(amount, apply);
    }

    /** HandleNoImmediateEffect MOD_DETECTED_RANGE — yards on the detected target. */
    private static void modDetectedRange(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.concealment.applyDetectedRangeMod(amount, apply);
    }

    /** HandleNoImmediateEffect INTERRUPT_REGEN — skip OOC rage decay while present. */
    private static void modInterruptRegen(Unit target, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        target.regeneration.applyInterruptRegen(apply);
    }

    /** HandleNoImmediateEffect SPELL_MAGNET — register aura caster as redirect target. */
    private static void modSpellMagnet(Unit caster, Unit target, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        if (apply && caster == null) {
            return;
        }
        target.answers.applySpellMagnet(caster, apply);
    }

    /** HandleNoImmediateEffect ADD_CASTER_HIT_TRIGGER — amount is redirect chance. */
    private static void modCasterHitTrigger(Unit caster, Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        if (apply && caster == null) {
            return;
        }
        int chance = (sp.minDmg() + sp.maxDmg()) / 2;
        target.answers.applyCasterHitTrigger(caster, chance, apply);
    }

    /** HandleAuraModEffectImmunity — ApplySpellImmune(IMMUNITY_EFFECT, EffectMiscValue). */
    private static void modEffectImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int effect = sp.misc();
        if (effect == 0) {
            return;
        }
        target.immunities.applyEffectImmunity(effect, apply);
    }

    /** HandleAuraModStateImmunity — ApplySpellImmune(IMMUNITY_STATE, EffectMiscValue). */
    private static void modStateImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int auraType = sp.misc();
        if (auraType == 0) {
            return;
        }
        target.immunities.applyStateImmunity(auraType, apply);
    }

    /** HandleAuraModSchoolImmunity — ApplySpellImmune(IMMUNITY_SCHOOL) + UNIT_FLAG_IMMUNE. */
    private static void modSchoolImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int schoolMask = sp.misc();
        if (schoolMask == 0) {
            return;
        }
        target.immunities.applySchoolImmunity(schoolMask, apply);
    }

    /** HandleAuraModDmgImmunity — ApplySpellImmune(IMMUNITY_DAMAGE, EffectMiscValue). */
    private static void modDamageImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int schoolMask = sp.misc();
        if (schoolMask == 0) {
            return;
        }
        target.immunities.applyDamageImmunity(schoolMask, apply);
    }

    /** HandleAuraModDispelImmunity — ApplySpellDispelImmunity(DispelType). */
    private static void modDispelImmunity(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int dispelType = sp.misc();
        if (dispelType == 0) {
            return;
        }
        target.immunities.applyDispelImmunity(dispelType, apply);
    }

    /** HandleNoImmediateEffect PROC_TRIGGER_DAMAGE — store amount for melee proc. */
    private static void modProcTriggerDamage(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        int schoolMask = sp.school();
        if (apply) {
            target.answers.addProcTriggerDamage(sp.id(), amount, schoolMask);
        } else {
            target.answers.removeProcTriggerDamage(sp.id(), amount, schoolMask);
        }
    }

    /**
     * HandleAuraTransform — amount is resolved display id (after ChooseDisplayId in CMaNGOS);
     * apply SetDisplayId; unapply RestoreDisplayId → UNIT_FIELD_NATIVEDISPLAYID.
     */
    private void modTransform(Unit target, SpellInfo sp, boolean apply) {
        int ofCreature = sp.misc() > 0 ? displayOfEntry.applyAsInt(sp.misc()) : 0;
        int displayId = ofCreature > 0 ? ofCreature : (sp.minDmg() + sp.maxDmg()) / 2;
        target.looks.applyTransform(displayId, apply);
    }

    /** HandleNoImmediateEffect MOD_DAMAGE_DONE_CREATURE — mask+amount for DamageBonusDone. */
    private static void modDamageDoneCreature(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageDone.applyDamageDoneCreatureMod(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_MELEE_ATTACK_POWER_VERSUS — mask+AP for MeleeDamageBonusDone. */
    private static void modMeleeAttackPowerVersus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageDone.applyMeleeAttackPowerVersusMod(mask, amount, apply);
    }

    /** HandleNoImmediateEffect MOD_RANGED_ATTACK_POWER_VERSUS — mask+RAP for MeleeDamageBonusDone. */
    private static void modRangedAttackPowerVersus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageDone.applyRangedAttackPowerVersusMod(mask, amount, apply);
    }

    /**
     * Aura 13 — CMaNGOS HandleModDamageDone client fields only:
     * NORMAL → PLAYER_FIELD_MOD_DAMAGE_DONE_POS (or NEG if amount negative);
     * magic schools when EquippedItemClass −1 → POS/NEG+i for bits in misc mask.
     * A creature has no fields for it, and adds the flat bonus to its blows and spells.
     */
    private static void modDamageDone(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (target instanceof Player) {
            boolean positive = amount >= 0;
            // The NEG columns hold the negative amount itself.
            int signed = apply ? amount : -amount;
            if ((mask & 1) != 0) {
                if (sp.equippedItemClass() == -1) {
                    ((Player) target).weaponPower.modifyMainhandDamageFlat(signed);
                }
                int field = positive
                        ? UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS
                        : UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG;
                target.setInt(field, target.getInt(field) + signed);
            }
            if ((mask & 0x7E) == 0 || sp.equippedItemClass() != -1) {
                return;
            }
            target.damageDone.applyFlatSpellDamageDoneMod(mask & 0x7E, amount, apply);
            int base = positive
                    ? UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS
                    : UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_NEG;
            for (int i = 1; i < MAX_SPELL_SCHOOL; i++) {
                if ((mask & (1 << i)) == 0) {
                    continue;
                }
                target.setInt(base + i, target.getInt(base + i) + signed);
            }
            return;
        }
        target.damageDone.applyFlatSpellDamageDoneMod(mask, amount, apply);
    }

    private static final int ITEM_CLASS_WEAPON = 2;

    /**
     * Aura 79 — CMaNGOS HandleModDamagePercentDone EquippedItemClass −1:
     * NORMAL → PLAYER_FIELD_MOD_DAMAGE_DONE_PCT += amount/100;
     * magic schools → DONE_PCT+i for bits in misc mask.
     */
    private static void modDamagePercentDone(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (!(target instanceof Player)) {
            target.damageDone.applyDamageDonePctMod(mask, amount, apply);
            return;
        }
        int weapons = ((Player) target).passives.getOrDefault(sp.id(), 0);
        if (weapons != 0) {
            // A specialization: only what it names, also a wand of any school.
            ((Player) target).weaponPower.modifyWeaponDamagePercent(amount, apply, weapons);
            return;
        }
        if (sp.equippedItemClass() != ITEM_CLASS_WEAPON) {
            target.damageDone.applyDamageDonePctMod(mask, amount, apply);
        }
        float delta = (apply ? amount : -amount) / 100.0f;
        if ((mask & 1) != 0) {
            if (sp.equippedItemClass() == -1 && amount > -100) {
                ((Player) target).weaponPower.modifyWeaponDamagePercent(amount, apply);
            }
            target.setFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT,
                    target.getFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT) + delta);
        }
        if ((mask & 0x7E) == 0) {
            return;
        }
        for (int i = 1; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            target.setFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT + i,
                    target.getFloat(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_PCT + i) + delta);
        }
    }

    /**
     * Aura 71 — CMaNGOS HandleModSpellCritChanceShool: misc mask selects schools;
     * player UpdateSpellCritChance(school); creature m_modSpellCritChance[school].
     */
    private static void modSpellCritChanceSchool(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int mask = sp.misc();
        if (mask == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            if ((mask & (1 << i)) == 0) {
                continue;
            }
            if (target instanceof Player) {
                target.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + i,
                        target.getFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + i) + delta);
            } else {
                target.chances.adjustSpellCritChance(i, delta);
            }
        }
    }

    /**
     * Aura 68 — CMaNGOS HandleAuraModStalked → UNIT_DYNFLAG_TRACK_UNIT.
     */
    private static void modStalked(Unit target, boolean apply) {
        int dyn = target.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS);
        if (apply) {
            target.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn | Unit.UNIT_DYNFLAG_TRACK_UNIT);
        } else {
            target.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn & ~Unit.UNIT_DYNFLAG_TRACK_UNIT);
        }
    }

    /**
     * Aura 92 — CMaNGOS HandlePreventFleeing: while any MOD_FEAR remains,
     * clear fleeing on apply and restore on unapply.
     */
    private static void modPreventFleeing(Unit target, boolean apply) {
        if (target.control.fearAuraCount() == 0) {
            return;
        }
        target.control.setFleeing(!apply);
    }

    /**
     * Aura 93 — CMaNGOS HandleModUnattackable → UNIT_FLAG_UNTARGETABLE;
     * CombatStop on apply (Real).
     */
    private static void modUnattackable(Unit target, boolean apply) {
        if (apply) {
            target.combatStop();
        }
        target.control.setUntargetable(apply);
    }

    /** Aura 120 — CMaNGOS HandleAuraUntrackable → UNIT_VIS_FLAG_UNTRACKABLE. */
    private static void modUntrackable(Unit target, boolean apply) {
        target.concealment.setVisFlagUntrackable(apply);
    }

    /**
     * Aura 121 — CMaNGOS HandleAuraEmpathy → UNIT_DYNFLAG_SPECIALINFO
     * (player or CREATURE_TYPE_BEAST; type filter deferred until CreatureTemplate).
     */
    /**
     * Aura 10 — CMaNGOS HandleModThreat → ApplyPercentModFloatVar(m_threatModifier[school])
     * for each school bit in misc. Special-case spell amounts (Defiance / shrouds) later.
     */
    private static void modThreat(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        for (int school = 0; school < MAX_SPELL_SCHOOL; school++) {
            if ((mask & (1 << school)) != 0) {
                target.threatMods.applyThreatPercentMod(school, amount, apply);
            }
        }
    }

    /** HandleModTaunt — living creature threat list TauntUpdate. */
    private static void modTaunt(Unit caster, Unit target, boolean apply) {
        if (caster == null || !(target instanceof Creature c) || !c.alive()) {
            return;
        }
        if (apply) {
            c.addTauntCaster(caster.guid);
        } else {
            c.removeTauntCaster(caster.guid);
        }
    }

    /** Aura 221 — HandleAuraDetaunt → caster Creature TauntUpdate STATE_DETAUNTED. */
    private static void modDetaunt(Unit caster, Unit target, boolean apply) {
        if (!(caster instanceof Creature c) || target == null || !target.alive()) {
            return;
        }
        if (apply) {
            c.addDetauntTarget(target.guid);
        } else {
            c.removeDetauntTarget(target.guid);
        }
    }

    /** Aura 177 — HandleAoECharm → TakeCharmOf / Uncharm; skip self. */
    private static void modAoeCharm(Unit caster, Unit target, SpellInfo sp, boolean apply) {
        if (target == null || !target.alive()) {
            return;
        }
        if (!apply) {
            target.clearAoeCharm(sp.id());
            return;
        }
        if (caster == null || caster.guid == target.guid) {
            return;
        }
        target.applyAoeCharm(caster.guid, sp.id(), sp.misc());
    }

    /** Aura 178 — HandleNoImmediateEffect → MagicSpellHitResult debuff resist by dispel. */
    private static void modDebuffResistance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int dispelType = sp.misc();
        if (amount == 0 || dispelType == 0) {
            return;
        }
        target.resistance.applyDebuffResistanceMod(dispelType, amount, apply);
    }

    /** Aura 179 — HandleNoImmediateEffect → SpellCriticalBonus attacker spell crit. */
    private static void modAttackerSpellCritChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.chances.applyAttackerSpellCritChanceMod(schoolMask, amount, apply);
    }

    /** Aura 180 — HandleNoImmediateEffect → SpellDamageBonusDone flat versus creature. */
    private static void modFlatSpellDamageVersus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageDone.applyFlatSpellDamageVersusMod(mask, amount, apply);
    }

    /** Aura 182 — HandleAuraModResistenceOfStatPercent → UpdateArmor (NORMAL only). */
    private static void modResistanceOfStatPercent(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        int stat = sp.miscB();
        // CMaNGOS: non-NORMAL schools unsupported (error log); only armor path.
        if (amount == 0 || (schoolMask & 1) == 0 || stat < 0 || stat > 4) {
            return;
        }
        target.damageTaken.applyResistanceOfStatPercentMod(schoolMask, stat, amount, apply);
    }

    /** Aura 183 — HandleNoImmediateEffect → ThreatCalcHelper critical threat multiplier. */
    private static void modCriticalThreat(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.threatMods.applyCriticalThreatMod(schoolMask, amount, apply);
    }

    /** Aura 184 — HandleNoImmediateEffect → CalculateEffectiveMissChance melee. */
    private static void modAttackerMeleeHitChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyAttackerMeleeHitChanceMod(amount, apply);
    }

    /** Aura 185 — HandleNoImmediateEffect → CalculateEffectiveMissChance ranged. */
    private static void modAttackerRangedHitChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyAttackerRangedHitChanceMod(amount, apply);
    }

    /** Aura 186 — HandleNoImmediateEffect → MagicSpellHitResult by school mask. */
    private static void modAttackerSpellHitChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.chances.applyAttackerSpellHitChanceMod(schoolMask, amount, apply);
    }

    /** Aura 187 — HandleNoImmediateEffect → CalculateEffectiveCritChance melee. */
    private static void modAttackerMeleeCritChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyAttackerMeleeCritChanceMod(amount, apply);
    }

    /** Aura 188 — HandleNoImmediateEffect → CalculateEffectiveCritChance ranged. */
    private static void modAttackerRangedCritChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyAttackerRangedCritChanceMod(amount, apply);
    }

    /** Aura 189 — HandleModRating → ApplyRatingMod for each rating bit in misc. */
    private static void modRating(Unit target, SpellInfo sp, boolean apply) {
        Player player = target.holder();
        if (player == null || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        player.applyRatingMod(mask, amount, apply);
    }

    /** Aura 190 — HandleNoImmediateEffect → CalculateReputationGain by faction. */
    private static void modFactionReputationGain(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int faction = sp.misc();
        if (amount == 0 || faction == 0) {
            return;
        }
        player.reputationGains.applyFactionReputationGainMod(faction, amount, apply);
    }

    /** Aura 191 — HandleAuraModUseNormalSpeed → UpdateSpeed clamp (players). */
    private static void modUseNormalMovementSpeed(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        target.speeds.setUseNormalMovementSpeed(apply ? amount : 0);
    }

    /** Aura 192 — HandleModMeleeRangedSpeedPct → BASE+OFF+RANGED attack time %. */
    private static void modMeleeRangedHaste(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        weaponSpeed(target, amount, apply);
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, amount, apply);
    }

    /** Aura 193 — HandleModCombatSpeedPct → cast + BASE+OFF+RANGED. */
    private static void modHasteAll(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        modCastingSpeed(target, sp, apply);
        weaponSpeed(target, amount, apply);
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, amount, apply);
    }

    /** Aura 197 — HandleNoImmediateEffect → CalculateEffectiveCritChance spell+weapon. */
    private static void modAttackerSpellAndWeaponCritChance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyAttackerSpellAndWeaponCritChanceMod(amount, apply);
    }

    /** Aura 199 — HandleNoImmediateEffect → GetHitChance by school mask. */
    private static void modIncreasesSpellPctToHit(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.chances.applyIncreasesSpellPctToHitMod(schoolMask, amount, apply);
    }

    /** Aura 200 — HandleNoImmediateEffect → Player::GiveXP percent product. */
    private static void modXpPct(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.experience.applyXpPctMod(amount, apply);
    }

    /** Aura 202 — HandleNoImmediateEffect → ignore MeleeHitOutcome in combat checks. */
    private static void modIgnoreCombatResult(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int outcome = sp.misc();
        if (outcome == 0) {
            return;
        }
        target.chances.applyIgnoreCombatResultMod(outcome, apply);
    }

    /** Aura 203 — HandleNoImmediateEffect → GetCritTakenMultiplier melee. */
    private static void modAttackerMeleeCritDamage(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageDone.applyAttackerMeleeCritDamageMod(amount, apply);
    }

    /** Aura 204 — HandleNoImmediateEffect → GetCritTakenMultiplier ranged. */
    private static void modAttackerRangedCritDamage(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageDone.applyAttackerRangedCritDamageMod(amount, apply);
    }

    /** Aura 205 — HandleNoImmediateEffect → GetCritTakenMultiplier spell by school mask. */
    private static void modAttackerSpellCritDamage(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.damageDone.applyAttackerSpellCritDamageMod(schoolMask, amount, apply);
    }

    /** Aura 206 — HandleAuraModIncreaseFlightSpeed → UpdateSpeed(MOVE_FLIGHT) unmounted. */
    private static void modFlightSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.applyFlightSpeedMod(amount, apply);
    }

    /** Aura 207 — HandleAuraModIncreaseFlightSpeed → SetCanFly + mounted UpdateSpeed. */
    private static void modFlightSpeedMounted(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.sendCanFly(apply);
        target.speeds.setFlightSpeedMountedPct(apply ? amount : 0);
    }

    /** Aura 208 — HandleAuraModIncreaseFlightSpeed → stack_bonus unmounted. */
    private static void modFlightSpeedStacking(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.applyFlightSpeedStackingMod(amount, apply);
    }

    /** Aura 209 — HandleAuraModIncreaseFlightSpeed → stack_bonus when mounted. */
    private static void modFlightSpeedMountedStacking(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.applyFlightSpeedMountedStackingMod(amount, apply);
    }

    /** Aura 210 — HandleAuraModIncreaseFlightSpeed → non_stack_bonus unmounted. */
    private static void modFlightSpeedNotStacking(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.setFlightSpeedNotStackingPct(apply ? amount : 0);
    }

    /** Aura 211 — HandleAuraModIncreaseFlightSpeed → non_stack_bonus when mounted. */
    private static void modFlightSpeedMountedNotStacking(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.setFlightSpeedMountedNotStackingPct(apply ? amount : 0);
    }

    /** Aura 212 — HandleAuraModRangedAttackPowerOfStatPercent → RAP mods from stat %. */
    private static void modRangedAttackPowerOfStatPercent(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive() || player.isWandUser()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int stat = sp.misc();
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        player.weaponPower.applyRangedAttackPowerOfStatPercentMod(stat, amount, apply);
    }

    /** Aura 213 — HandleNoImmediateEffect → RewardRage attacker percent. */
    private static void modRageFromDamageDealt(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.rageGains.applyRageFromDamageDealtMod(amount, apply);
    }

    /** Aura 215 — HandleArenaPreparation → UNIT_FLAG_PREPARATION + power snapshot. */
    private static void modArenaPreparation(Unit target, boolean apply) {
        int flags = target.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        if (apply) {
            target.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | Unit.UNIT_FLAG_PREPARATION);
            target.setHealth(target.maxHealth());
            target.setInt(UpdateFields.UNIT_FIELD_POWER1,
                    target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
            target.setInt(UpdateFields.UNIT_FIELD_POWER4,
                    target.getInt(UpdateFields.UNIT_FIELD_MAXPOWER4));
            return;
        }
        target.setInt(UpdateFields.UNIT_FIELD_FLAGS, flags & ~Unit.UNIT_FLAG_PREPARATION);
        target.setInt(UpdateFields.UNIT_FIELD_POWER2, 0);
    }

    /**
     * HandleAuraModTotalThreat — player (or companion) target + alive caster; fade amount on all hostile
     * ThreatManagers (CMaNGOS HostileRefManager::threatTemporaryFade).
     */
    private static void modTotalThreat(Unit caster, Unit target, SpellInfo sp, boolean apply) {
        Player player = spellModPlayer(target);
        if (player == null || !target.alive()) {
            return;
        }
        // An aura that runs out has no caster any more, and still gives the threat back.
        if (apply && (caster == null || !caster.alive())) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.threatTemporaryFadeAll(target, amount, apply);
    }

    /** HandleModPowerRegenPCT — misc = Powers; amount is percent points. */
    private static void modPowerRegenPercent(Unit target, SpellInfo sp, boolean apply) {
        if (!target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.regeneration.applyPowerRegenPctMod(sp.misc(), amount, apply);
    }

    /**
     * Aura 107/108 — CMaNGOS HandleAddModifier: misc = SpellModOp, amount = value.
     * Affect mask from spell_affect is not loaded yet → {@link SpellModifiers#AFFECT_ALL}.
     */
    private static void addSpellModifier(Unit target, SpellInfo sp, int modType, boolean apply) {
        Player player = spellModPlayer(target);
        if (player == null) {
            return;
        }
        int op = sp.misc();
        if (op < 0 || op >= SpellModifiers.MAX_SPELLMOD) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        player.spellMods().add(new SpellModifiers.SpellModifier(
                op, modType, amount, sp.id(), SpellModifiers.AFFECT_ALL), apply);
    }

    /** Players keep their own spell mods. A companion body uses the represented character. */
    private static Player spellModPlayer(Unit target) {
        if (target instanceof Player player) {
            return player;
        }
        if (target instanceof Creature body && body.playerControlledPet) {
            return body.representedCharacter;
        }
        return null;
    }

    /**
     * Aura 1 / 76 — CMaNGOS HandleBindSight / HandleFarSight → player caster
     * Camera::SetView(target) / ResetView (writes PLAYER_FARSIGHT by default).
     */
    private static void bindSight(Unit caster, Unit target, boolean apply) {
        if (!(caster instanceof Player player) || target == null) {
            return;
        }
        if (apply) {
            player.charms.setFarSightGuid(target.guid);
            player.charms.setCameraViewGuid(target.guid);
        } else {
            player.charms.setFarSightGuid(0);
            player.charms.setCameraViewGuid(0);
        }
    }

    /**
     * Aura 2 — CMaNGOS HandleModPossess → TakePossessOf / Uncharm.
     * Not self; player caster only.
     */
    private static void modPossess(Unit caster, Unit target, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        if (!(caster instanceof Player player)) {
            return;
        }
        if (apply) {
            if (caster.guid == target.guid) {
                return;
            }
            player.charms.takePossessOf(target);
            return;
        }
        player.charms.uncharm(target);
    }

    /**
     * Aura 6 — CMaNGOS HandleModCharm → TakeCharmOf / Uncharm.
     * Not self. A creature as charmer: {@link CreatureCharm}.
     */
    private static void modCharm(Unit caster, Unit target, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        if (!(caster instanceof Player player)) {
            if (!apply) {
                CreatureCharm.release(target);
            } else if (caster instanceof Creature charmer) {
                CreatureCharm.take(charmer, target);
            }
            return;
        }
        if (apply) {
            if (caster.guid == target.guid) {
                return;
            }
            player.charms.takeCharmOf(target);
            return;
        }
        player.charms.uncharm(target);
    }

    /**
     * Aura 128 — CMaNGOS HandleModPossessPet → TakePossessOf only when target IsPet.
     */
    private static void modPossessPet(Unit caster, Unit target, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        if (!(caster instanceof Player player)) {
            return;
        }
        if (!(target instanceof Creature creature) || !creature.pet) {
            return;
        }
        if (apply) {
            player.charms.takePossessOf(target);
            return;
        }
        player.charms.uncharm(target);
    }

    private static void modEmpathy(Unit target, boolean apply) {
        int dyn = target.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS);
        if (apply) {
            target.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn | Unit.UNIT_DYNFLAG_SPECIALINFO);
        } else {
            target.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn & ~Unit.UNIT_DYNFLAG_SPECIALINFO);
        }
    }

    /** Aura 151 — CMaNGOS HandleAuraTrackStealthed → PLAYER_FIELD_BYTE_TRACK_STEALTHED. */
    private static void modTrackStealthed(Unit target, boolean apply) {
        if (target instanceof Player player) {
            player.setTrackingStealthed(apply);
        }
    }

    /**
     * Aura 57 — CMaNGOS HandleModSpellCritChance → UpdateAllSpellCritChances (player):
     * flat add to PLAYER_SPELL_CRIT_PERCENTAGE1..+6; creature m_modSpellCritChance[school].
     */
    private static void modSpellCritChanceAura(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        if (target instanceof Player) {
            for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
                target.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + i,
                        target.getFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + i) + delta);
            }
            return;
        }
        for (int i = 0; i < MAX_SPELL_SCHOOL; i++) {
            target.chances.adjustSpellCritChance(i, delta);
        }
    }

    /**
     * Aura 55 — CMaNGOS HandleModSpellHitChance: m_modSpellHitChance += amount
     * (creature path; player UpdateSpellHitChances same aura sum).
     */
    private static void modSpellHitChance(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        target.chances.adjustSpellHitChance(delta);
    }

    /**
     * Aura 54 — CMaNGOS HandleModHitChance EquippedItemClass −1 path:
     * m_modWeaponHitChance[BASE/OFF/RANGED] += amount (creature path; player UpdateWeaponHitChances same sum).
     */
    private static void modHitChance(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        for (int attack = Unit.BASE_ATTACK; attack <= Unit.RANGED_ATTACK; attack++) {
            if (counts(target, sp, attack)) {
                target.chances.adjustWeaponHitChance(attack, delta);
            }
        }
    }

    /** False for a passive spell about another weapon than the one of {@code attack}. */
    private static boolean counts(Unit target, SpellInfo sp, int attack) {
        int weapons = target instanceof Player p ? p.passives.getOrDefault(sp.id(), 0) : 0;
        return weapons == 0 || (weapons & 1 << attack) != 0;
    }

    /**
     * Aura 51 — CMaNGOS HandleAuraModBlockPercent → UpdateBlockPercentage (player).
     * Flat add to PLAYER_BLOCK_PERCENTAGE; creature m_modBlockChance later.
     */
    private static void modBlockPercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        if (!(target instanceof Player)) {
            target.chances.adjustBlock(delta);
            return;
        }
        target.setFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE,
                target.getFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE) + delta);
    }

    /**
     * Aura 47 — CMaNGOS HandleAuraModParryPercent → UpdateParryPercentage (player).
     * Flat add to PLAYER_PARRY_PERCENTAGE, or to the parry chance of a creature.
     */
    private static void modParryPercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        if (!(target instanceof Player)) {
            target.chances.adjustParry(delta);
            return;
        }
        target.setFloat(UpdateFields.PLAYER_PARRY_PERCENTAGE,
                target.getFloat(UpdateFields.PLAYER_PARRY_PERCENTAGE) + delta);
    }

    /**
     * Aura 49 — CMaNGOS HandleAuraModDodgePercent → UpdateDodgePercentage (player).
     * Flat add to PLAYER_DODGE_PERCENTAGE; creature m_modDodgeChance later.
     */
    private static void modDodgePercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        if (!(target instanceof Player)) {
            target.chances.adjustDodge(delta);
            return;
        }
        target.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE,
                target.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE) + delta);
    }

    /**
     * Aura 52 — CMaNGOS HandleAuraModCritPercent EquippedItemClass −1 path:
     * HandleBaseModValue(CRIT / OFFHAND / RANGED_CRIT_PERCENTAGE, FLAT_MOD).
     * Weapon-class masks and creature m_modCritChance later.
     */
    private static void modCritPercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = apply ? amount : -amount;
        if (!(target instanceof Player)) {
            target.chances.adjustCritChance(delta);
            return;
        }
        int[] fields = {UpdateFields.PLAYER_CRIT_PERCENTAGE, UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE,
            UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE};
        for (int attack = 0; attack < fields.length; attack++) {
            if (counts(target, sp, attack)) {
                target.setFloat(fields[attack], target.getFloat(fields[attack]) + delta);
            }
        }
    }

    /**
     * Aura 30 / 98 — CMaNGOS HandleAuraModSkill → ModifySkillBonus(misc=skillId, amount, permanent).
     * 30 = temporary; 98 MOD_SKILL_TALENT = permanent.
     */
    private static void modSkill(Unit target, SpellInfo sp, boolean apply, boolean permanent) {
        if (!(target instanceof Player player)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0 || sp.misc() == 0) {
            return;
        }
        player.skills.modifySkillBonus(sp.misc(), apply ? amount : -amount, permanent);
    }

    /** Stamina and intellect carry health and mana. */
    private static void fitPools(Unit target, int stamina, int intellect) {
        if (target instanceof Player p) {
            p.pools.recalculateMaxHealthFromStamina();
            p.pools.recalculateMaxManaFromIntellect();
        } else if (target instanceof Creature body && body.playerControlledPet) {
            fitCompanionPools(body, stamina, intellect);
        }
    }

    /**
     * Aura 80 — CMaNGOS HandleModPercentStat → HandleStatModifier(BASE_PCT) for matching stats.
     * Players only; misc −1 = all, 0–4 = one stat. Sheet uses UNIT_FIELD_STAT0+i percent math.
     */
    private static void modPercentStat(Unit target, SpellInfo sp, boolean apply) {
        if (target.holder() == null) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int misc = sp.misc();
        if (misc < -1 || misc > 4) {
            return;
        }
        int stamina = target.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int intellect = target.getInt(UpdateFields.UNIT_FIELD_STAT3);
        for (int i = 0; i < MAX_STATS; i++) {
            if (misc != -1 && misc != i) {
                continue;
            }
            int field = UpdateFields.UNIT_FIELD_STAT0 + i;
            target.applied.scaled.percent(target, field, amount, apply);
        }
        fitPools(target, stamina, intellect);
    }

    /**
     * Aura 137 — CMaNGOS HandleModTotalPercentStat → TOTAL_PCT on matching stats;
     * player/pet also ApplyStatPercentBuffMod (POSSTAT/NEGSTAT).
     */
    private static void modTotalStatPercentage(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int misc = sp.misc();
        if (misc < -1 || misc > 4) {
            return;
        }
        float factor = apply ? (100.0f + amount) / 100.0f : 100.0f / (100.0f + amount);
        boolean playerOrPet = target instanceof Player;
        int stamina = target.getInt(UpdateFields.UNIT_FIELD_STAT2);
        int intellect = target.getInt(UpdateFields.UNIT_FIELD_STAT3);
        for (int i = 0; i < MAX_STATS; i++) {
            if (misc != -1 && misc != i) {
                continue;
            }
            int field = UpdateFields.UNIT_FIELD_STAT0 + i;
            target.applied.scaled.percent(target, field, amount, apply);
            if (playerOrPet) {
                int pos = UpdateFields.UNIT_FIELD_POSSTAT0 + i;
                int neg = UpdateFields.UNIT_FIELD_NEGSTAT0 + i;
                target.setInt(pos, Math.round(target.getInt(pos) * factor));
                target.setInt(neg, Math.round(target.getInt(neg) * factor));
            }
        }
        fitPools(target, stamina, intellect);
    }

    /**
     * Aura 34 / 250 — CMaNGOS HandleAuraModIncreaseHealth default → HandleStatModifier(UNIT_MOD_HEALTH).
     * Clamp current health when max drops below it on unapply.
     */
    private static void modIncreaseHealth(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.applied.scaled.add(target, UpdateFields.UNIT_FIELD_MAXHEALTH, apply ? amount : -amount);
        fitHealth(target);
    }

    /**
     * Aura 133 — CMaNGOS HandleAuraModIncreaseHealthPercent → TOTAL_PCT on UNIT_MOD_HEALTH.
     * Multiplies max HP by (100+amount)/100; clamps current when max shrinks.
     */
    private static void modIncreaseHealthPercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.applied.scaled.percent(target, UpdateFields.UNIT_FIELD_MAXHEALTH, amount, apply);
        fitHealth(target);
    }

    /** At least 1 maximum health, and no more health than that. */
    private static void fitHealth(Unit target) {
        if (target.maxHealth() < 1) {
            target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1);
        }
        if (target.health() > target.maxHealth()) {
            target.setHealth(target.maxHealth());
        }
    }

    /**
     * Aura 230 — CMaNGOS HandleAuraModIncreaseMaxHealth (Commanding Shout).
     * TOTAL_VALUE on max health, then refresh current to the same percent of max.
     */
    private static void modIncreaseMaxHealth(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int oldHealth = target.health();
        int oldMax = target.maxHealth();
        double pct = oldMax > 0 ? (double) oldHealth / (double) oldMax : 0.0;
        int delta = apply ? amount : -amount;
        target.applied.scaled.add(target, UpdateFields.UNIT_FIELD_MAXHEALTH, delta);
        int max = Math.max(1, target.maxHealth());
        if (oldHealth > 0) {
            int newHealth = Math.max(1, (int) Math.ceil(max * pct));
            target.setHealth(newHealth);
        }
    }

    /**
     * Aura 35 — CMaNGOS HandleAuraModIncreaseEnergy: misc = Powers, TOTAL_VALUE on that max power.
     * Clamp current power when max drops on unapply.
     */
    private static void modIncreaseEnergy(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int power = sp.misc();
        if (power < 0 || power >= MAX_POWERS) {
            return;
        }
        int delta = apply ? amount : -amount;
        int maxField = UpdateFields.UNIT_FIELD_MAXPOWER1 + power;
        int curField = UpdateFields.UNIT_FIELD_POWER1 + power;
        target.applied.scaled.add(target, maxField, delta);
        int max = Math.max(0, target.getInt(maxField));
        if (target.getInt(curField) > max) {
            target.setInt(curField, max);
        }
    }

    /**
     * Aura 132 — CMaNGOS HandleAuraModIncreaseEnergyPercent → TOTAL_PCT on power max (misc = Powers).
     * Multiplies max power by (100+amount)/100; clamps current when max shrinks.
     */
    private static void modIncreaseEnergyPercent(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int power = sp.misc();
        if (power < 0 || power >= MAX_POWERS) {
            return;
        }
        int maxField = UpdateFields.UNIT_FIELD_MAXPOWER1 + power;
        int curField = UpdateFields.UNIT_FIELD_POWER1 + power;
        target.applied.scaled.percent(target, maxField, amount, apply);
        int max = Math.max(0, target.getInt(maxField));
        if (target.getInt(curField) > max) {
            target.setInt(curField, max);
        }
    }

    /**
     * Aura 33 — CMaNGOS HandleAuraModDecreaseSpeed → UpdateSpeed; amount is EffectBasePoints+1 %.
     * Stacking strongest-negative later (GetMaxNegativeAuraModifier).
     */
    private static void modDecreaseSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int others = target.applied.lowest(SPELL_AURA_MOD_DECREASE_SPEED);
        target.speeds.setDecreaseSpeedPct(apply ? Math.min(amount, others) : others);
    }

    /**
     * Aura 31 / 129 / 171 — CMaNGOS HandleAuraModIncreaseSpeed → UpdateSpeed;
     * amount EffectBasePoints+1 %. The highest one counts (GetMaxPositiveAuraModifier).
     */
    private static void modIncreaseSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int others = target.applied.highest(SPELL_AURA_MOD_INCREASE_SPEED, SPELL_AURA_MOD_SPEED_ALWAYS,
                SPELL_AURA_MOD_SPEED_NOT_STACK);
        target.speeds.setIncreaseSpeedPct(apply ? Math.max(amount, others) : others);
    }

    /**
     * Aura 32 — CMaNGOS HandleAuraModIncreaseMountedSpeed → UpdateSpeed(MOVE_RUN);
     * when mounted, main_speed_mod = MOD_INCREASE_MOUNTED_SPEED.
     */
    private static void modIncreaseMountedSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.setIncreaseMountedSpeedPct(apply ? amount : 0);
    }

    /** Aura 130 — stack_bonus GetTotalAuraMultiplier when mounted (UpdateSpeed MOVE_RUN). */
    private static void modMountedSpeedAlways(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.applyMountedSpeedAlwaysMod(amount, apply);
    }

    /** Aura 172 — non_stack_bonus GetMaxPositiveAuraModifier when mounted (UpdateSpeed MOVE_RUN). */
    private static void modMountedSpeedNotStack(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.setMountedSpeedNotStackPct(apply ? amount : 0);
    }

    /**
     * Aura 58 — CMaNGOS HandleAuraModIncreaseSwimSpeed → UpdateSpeed(MOVE_SWIM);
     * amount EffectBasePoints+1 %.
     */
    private static void modIncreaseSwimSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.setIncreaseSwimSpeedPct(apply ? amount : 0);
    }

    /**
     * Aura 16 — CMaNGOS HandleModStealth → PLAYER_FIELD_BYTES2 stealth + UNIT_VIS_FLAG_CREEP
     * + VISIBILITY_GROUP_STEALTH (UpdateVisibilityAndView via SpellEngine.visibilityUpdater).
     */
    private static void modStealth(Unit target, boolean apply) {
        if (apply) {
            target.concealment.addStealthAura();
            if (target instanceof Player player) {
                player.setStealthByte(true);
            }
            target.concealment.setVisFlagCreep(true);
            // CMaNGOS: SetVisibility(NO_DETECT) then STEALTH so the first grid pass hides.
            target.concealment.setVisibility(Concealment.Visibility.GROUP_NO_DETECT);
            target.concealment.setVisibility(Concealment.Visibility.GROUP_STEALTH);
            return;
        }
        if (!target.concealment.removeStealthAura()) {
            return;
        }
        target.concealment.setVisFlagCreep(false);
        if (target instanceof Player player) {
            player.setStealthByte(false);
        }
        if (target.concealment.invisAuraCount() > 0) {
            target.concealment.setVisibility(Concealment.Visibility.GROUP_INVISIBILITY);
        } else {
            target.concealment.setVisibility(Concealment.Visibility.ON);
        }
    }

    /** Aura 17 — CMaNGOS HandleModStealthDetect → AddStealthDetectionStrength(misc, ±amount). */
    private static void modStealthDetect(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.concealment.addStealthDetectionStrength(sp.misc(), apply ? amount : -amount);
    }

    /** Aura 228 — CMaNGOS HandleNoImmediateEffect holder; isVisibleForOrDetect Shadow Sight. */
    private static void detectStealth(Unit target, SpellInfo sp, boolean apply) {
        if (target == null) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0 && apply) {
            return;
        }
        target.concealment.applyDetectStealth(apply);
    }

    /** Aura 154 — CMaNGOS HandleModStealthLevel → AddStealthStrength(misc, ±amount). */
    private static void modStealthLevel(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.concealment.addStealthStrength(sp.misc(), apply ? amount : -amount);
    }

    /**
     * Aura 19 — CMaNGOS HandleInvisibilityDetect → SetInvisibilityDetectMask(misc, apply)
     * + AddInvisibilityDetectValue(misc, ±amount).
     */
    private static void modInvisibilityDetect(Unit target, SpellInfo sp, boolean apply) {
        int index = sp.misc();
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount != 0) {
            target.concealment.addInvisibilityDetectValue(index, apply ? amount : -amount);
        }
        target.concealment.setInvisibilityDetectMask(index, apply || target.concealment.invisibilityDetectValue(index) > 0);
    }

    /**
     * Aura 18 — CMaNGOS HandleInvisibility → glow byte + VISIBILITY_GROUP_INVISIBILITY when not stealthed.
     */
    private static void modInvisibility(Unit target, SpellInfo sp, boolean apply) {
        target.changeInvisibility(sp.misc(), (sp.minDmg() + sp.maxDmg()) / 2, apply);
        if (apply) {
            target.concealment.addInvisAura();
            if (target instanceof Player player) {
                player.setInvisibilityGlow(true);
            }
            if (target.concealment.visibility() == Concealment.Visibility.ON) {
                target.concealment.setVisibility(Concealment.Visibility.GROUP_INVISIBILITY);
            }
            return;
        }
        if (!target.concealment.removeInvisAura()) {
            return;
        }
        if (target instanceof Player player) {
            player.setInvisibilityGlow(false);
        }
        if (target.concealment.stealthAuraCount() > 0) {
            target.concealment.setVisibility(Concealment.Visibility.GROUP_STEALTH);
        } else {
            target.concealment.setVisibility(Concealment.Visibility.ON);
        }
    }

    /**
     * Aura 45 — CMaNGOS HandleAuraTrackResources → SetFlag/RemoveFlag(PLAYER_TRACK_RESOURCES, 1 &lt;&lt; (misc-1)).
     */
    private static void modTrackResources(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        int misc = sp.misc();
        if (misc < 1 || misc > 32) {
            return;
        }
        int bit = 1 << (misc - 1);
        int flags = player.getInt(UpdateFields.PLAYER_TRACK_RESOURCES);
        player.setInt(UpdateFields.PLAYER_TRACK_RESOURCES, apply ? flags | bit : flags & ~bit);
    }

    /**
     * Aura 44 — CMaNGOS HandleAuraTrackCreatures → SetFlag/RemoveFlag(PLAYER_TRACK_CREATURES, 1 &lt;&lt; (misc-1)).
     */
    private static void modTrackCreatures(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        int misc = sp.misc();
        if (misc < 1 || misc > 32) {
            return;
        }
        int bit = 1 << (misc - 1);
        int flags = player.getInt(UpdateFields.PLAYER_TRACK_CREATURES);
        player.setInt(UpdateFields.PLAYER_TRACK_CREATURES, apply ? flags | bit : flags & ~bit);
    }

    /**
     * Aura 95 — CMaNGOS HandleAuraGhost → PLAYER_FLAGS_GHOST + water walk (vis flags later).
     * Keep water walk on unapply when WATER_WALK aura still present — later.
     */
    private static void modGhost(Unit target, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        player.setGhost(apply);
        player.sendWaterWalk(apply);
    }

    /**
     * Aura 99 — CMaNGOS HandleAuraModAttackPower → HandleStatModifier(UNIT_MOD_ATTACK_POWER, TOTAL_VALUE).
     * Sheet bonus lives in UNIT_FIELD_ATTACK_POWER_MODS (same field ObjectMgr writes for ON_EQUIP 14052).
     * Packed pos/neg TWO_SHORT and full UpdateAttackPowerAndDamage later.
     */
    private static void modAttackPower(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        if (target instanceof Player player) {
            player.weaponPower.modifyAttackPowerAuraBonus(delta);
            return;
        }
        target.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
                target.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS) + delta);
        if (target instanceof Creature body && body.playerControlledPet) {
            addWeaponDamageFromAttackPower(body, delta);
        }
    }

    /** TBC weapon damage: AP / 14 * weapon speed in seconds, on top of the body's base range. */
    private static void addWeaponDamageFromAttackPower(Creature body, int attackPowerDelta) {
        int attackMs = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        if (attackMs <= 0 || attackPowerDelta == 0) {
            return;
        }
        float extra = attackPowerDelta / 14.0f * (attackMs / 1000.0f);
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE,
                body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE) + extra);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE,
                body.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE) + extra);
    }

    /**
     * Aura 122 — CMaNGOS HandleModOffhandDamagePercent → TOTAL_PCT on UNIT_MOD_DAMAGE_OFFHAND;
     * scales UNIT_FIELD_MIN/MAXOFFHANDDAMAGE by (100+amount)/100.
     */
    private static void modOffhandDamagePct(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        if (target instanceof Player player) {
            player.weaponPower.modifyOffhandDamagePercent(amount, apply);
            return;
        }
        float factor = (100.0f + amount) / 100.0f;
        scaleFloatField(target, UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, factor, apply);
        scaleFloatField(target, UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, factor, apply);
    }

    private static void scaleFloatField(Unit target, int field, float factor, boolean apply) {
        float old = target.getFloat(field);
        float neu = apply ? old * factor : old / factor;
        target.setFloat(field, neu);
    }

    /**
     * Aura 123 — CMaNGOS HandleModTargetResistance (client sheet only):
     * NORMAL → PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE;
     * full SPELL mask → PLAYER_FIELD_MOD_TARGET_RESISTANCE.
     */
    private static void modTargetResistance(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        int mask = sp.misc();
        if ((mask & 1) != 0) {
            target.setInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE,
                    target.getInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE) + delta);
        }
        if ((mask & SPELL_SCHOOL_MASK_SPELL) == SPELL_SCHOOL_MASK_SPELL) {
            target.setInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE,
                    target.getInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE) + delta);
        }
    }

    /**
     * Aura 166 — CMaNGOS HandleAuraModAttackPowerPercent → TOTAL_PCT;
     * UNIT_FIELD_ATTACK_POWER_MULTIPLIER = TOTAL_PCT − 1 (amount/100 additive for min green).
     */
    private static void modAttackPowerPct(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = (apply ? amount : -amount) / 100.0f;
        target.setFloat(UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER,
                target.getFloat(UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER) + delta);
        if (target instanceof Player player) {
            player.weaponPower.updateWeaponDamage();
        }
    }

    /**
     * Aura 124 — CMaNGOS HandleAuraModRangedAttackPower; wand-users (priest/mage/warlock) skip.
     */
    private static void modRangedAttackPower(Unit target, SpellInfo sp, boolean apply) {
        if (target instanceof Player player && player.isWandUser()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        target.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS,
                target.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS) + delta);
        showRangedDamage(target);
    }

    /**
     * Aura 167 — CMaNGOS HandleAuraModRangedAttackPowerPercent (wand-users skip);
     * UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER += amount/100.
     */
    private static void modRangedAttackPowerPct(Unit target, SpellInfo sp, boolean apply) {
        if (target instanceof Player player && player.isWandUser()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float delta = (apply ? amount : -amount) / 100.0f;
        target.setFloat(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER,
                target.getFloat(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER) + delta);
        showRangedDamage(target);
    }

    private static void showRangedDamage(Unit target) {
        if (target instanceof Player player) {
            player.weaponPower.updateWeaponDamage();
        }
    }

    /**
     * Aura 66 — CMaNGOS HandleFeignDeath → SetFeignDeath.
     * PLAYER_CONTROLLED: resist chance = max miss vs NPC attackers; failed roll skips CombatStop.
     */
    private static void modFeignDeath(Unit target, boolean apply) {
        if (!apply) {
            target.setFeignDeath(false);
            return;
        }
        target.setFeignDeath(true, feignDeathSucceeds(target));
    }

    /** CMaNGOS HandleFeignDeath roll_chance_f(max CalculateSpellMissChance vs NPC attackers). */
    private static boolean feignDeathSucceeds(Unit target) {
        if (!target.playerControlled()) {
            return true;
        }
        float resist = 0f;
        for (Unit attacker : target.attackers()) {
            if ((attacker.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PLAYER_CONTROLLED) != 0) {
                continue;
            }
            float chance = spellMissPercent(target);
            if (chance > resist) {
                resist = chance;
            }
        }
        return ThreadLocalRandom.current().nextFloat() * 100f >= resist;
    }

    /** CMaNGOS CalculateSpellMissChance base 4%, hit auras, Pre-WotLK floor 1%. */
    private static float spellMissPercent(Unit caster) {
        float pct = 4f - caster.spellHitChance();
        if (pct < 1f) {
            pct = 1f;
        }
        if (pct > 100f) {
            pct = 100f;
        }
        return pct;
    }

    /**
     * Aura 144 — CMaNGOS HandleAuraSafeFall (fall damage in HandleMovementOpcodes uses
     * GetTotalAuraModifier). Accumulate yards reduced from fall height.
     */
    private static void modSafeFall(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.speeds.addSafeFall(apply ? amount : -amount);
    }

    /**
     * Aura 158 — CMaNGOS HandleShieldBlockValue FLAT_MOD → PLAYER_SHIELD_BLOCK.
     */
    private static void modShieldBlockValue(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        int delta = apply ? amount : -amount;
        target.applied.scaled.add(target, UpdateFields.PLAYER_SHIELD_BLOCK, delta);
    }

    /**
     * Aura 150 — CMaNGOS HandleShieldBlockValue PCT_MOD → PLAYER_SHIELD_BLOCK × (100+amount)/100.
     */
    private static void modShieldBlockValuePct(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.applied.scaled.percent(target, UpdateFields.PLAYER_SHIELD_BLOCK, amount, apply);
    }

    /**
     * Aura 9 — CMaNGOS HandleModAttackSpeed → ApplyAttackTimePercentMod(BASE_ATTACK) only.
     */
    private static void modAttackSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        if (target instanceof Player player) {
            player.attackTimes.aura(Unit.BASE_ATTACK, amount, apply);
            if (isSealOfTheCrusader(sp.id())) {
                float reduction = -100.0f * amount / (amount + 100.0f);
                player.weaponPower.modifyMainhandDamagePercent(reduction, apply);
            }
            return;
        }
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_BASEATTACKTIME, amount, apply);
    }

    /** Both hands. */
    private static void weaponSpeed(Unit target, int amount, boolean apply) {
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_BASEATTACKTIME, amount, apply);
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1, amount, apply);
    }

    private static boolean isSealOfTheCrusader(int spellId) {
        return switch (spellId) {
            case 21082, 20162, 20305, 20306, 20307, 20308, 27158 -> true;
            default -> false;
        };
    }

    /**
     * Aura 138 — CMaNGOS HandleModMeleeSpeedPct → ApplyAttackTimePercentMod(BASE+OFF).
     * Attack times stay int ms (Combat); percent math mirrors ApplyPercentModFloatValue.
     */
    private static void modMeleeHaste(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        weaponSpeed(target, amount, apply);
    }

    /**
     * Aura 140 — CMaNGOS HandleAuraModRangedHaste → ApplyAttackTimePercentMod(RANGED_ATTACK).
     */
    private static void modRangedHaste(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        applyAttackTimePercentMod(target, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, amount, apply);
    }

    /**
     * Aura 143 — CMaNGOS HandleAuraModResistanceExclusive — max+/- per school bit.
     */
    private static void modResistanceExclusive(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageTaken.applyResistanceExclusiveMod(mask, amount, apply);
    }

    /**
     * Aura 141 — CMaNGOS HandleRangedAmmoHaste — only highest ammo mod affects ranged attack time.
     */
    private static void modRangedAmmoHaste(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        if (apply) {
            if (player.ammoHaste.highestAmmoMod() >= amount) {
                player.ammoHaste.addRangedAmmoHasteMod(amount);
                return;
            }
            int oldHighest = player.ammoHaste.highestAmmoMod();
            player.ammoHaste.addRangedAmmoHasteMod(amount);
            if (oldHighest > 0) {
                applyAttackTimePercentMod(player, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, oldHighest, false);
            }
            applyAttackTimePercentMod(player, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, amount, true);
            player.ammoHaste.setHighestAmmoMod(amount);
            return;
        }
        int oldHighest = player.ammoHaste.highestAmmoMod();
        player.ammoHaste.removeRangedAmmoHasteMod(amount);
        int newHighest = player.ammoHaste.maxRangedAmmoHasteMod();
        if (oldHighest > 0) {
            applyAttackTimePercentMod(player, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, oldHighest, false);
        }
        if (newHighest > 0) {
            applyAttackTimePercentMod(player, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME, newHighest, true);
        }
        player.ammoHaste.setHighestAmmoMod(newHighest);
    }

    /** CMaNGOS Unit::ApplyAttackTimePercentMod without attack-timer / m_modAttackSpeedPct side effects. */
    private static void applyAttackTimePercentMod(Unit target, int field, int amount, boolean apply) {
        if (target instanceof Player player) {
            player.attackTimes.aura(field - UpdateFields.UNIT_FIELD_BASEATTACKTIME, amount, apply);
            return;
        }
        int cur = target.getInt(field);
        if (cur <= 0) {
            return;
        }
        float val = amount;
        float factor;
        if (val > 0) {
            float v = val;
            boolean pctApply = !apply;
            factor = pctApply ? (100.0f + v) / 100.0f : 100.0f / (100.0f + v);
        } else {
            float v = -val;
            factor = apply ? (100.0f + v) / 100.0f : 100.0f / (100.0f + v);
        }
        int next = Math.round(cur * factor);
        target.setInt(field, Math.max(1, next));
    }

    /**
     * Aura 82 — CMaNGOS HandleWaterBreathing → SetWaterBreathingIntervalMultiplier(0) on apply;
     * restore 1.0 on unapply when no other WATER_BREATHING (HasAuraType / MOD_WATER_BREATHING later).
     */
    private static void modWaterBreathing(Unit target, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        player.setWaterBreathingIntervalMultiplier(apply ? 0f : 1.0f);
    }

    /** Aura 155 — CMaNGOS HandleModWaterBreathing → product interval multiplier. */
    private static void modWaterBreathingPct(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.applyModWaterBreathingPct(amount, apply);
    }

    /** Aura 156 — CalculateReputationGain GetTotalAuraModifier. */
    private static void modReputationGain(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        player.reputationGains.applyReputationGainMod(amount, apply);
    }

    /** Aura 159 — RewardHonor HasAuraType(NO_PVP_CREDIT). */
    private static void modNoPvpCredit(Unit target, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        player.applyNoPvpCredit(apply);
    }

    /** Aura 160 — MagicSpellHitResult GetTotalAuraModifier. */
    private static void modAoeAvoidance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyAoeAvoidanceMod(amount, apply);
    }

    /** Aura 229 — SpellDamageBonusTaken GetTotalAuraMultiplier for AoE spells. */
    private static void modAoeDamageAvoidance(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageTaken.applyAoeDamageAvoidanceMod(amount, apply);
    }

    /** Aura 161 — RegenerateHealth flat GetTotalAuraModifier while in combat. */
    private static void modHealthRegenInCombat(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.regeneration.applyHealthRegenInCombatMod(amount, apply);
    }

    /** Aura 162 — HandleAuraPowerBurn register for PeriodicTick. */
    private static void modPowerBurnMana(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount <= 0) {
            return;
        }
        target.applyPowerBurnMana(amount, sp.misc(), apply);
    }

    /** Aura 163 — crit damage bonus GetTotalAuraModifier. */
    private static void modCritDamageBonus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.damageDone.applyCritDamageBonusMod(amount, apply);
    }

    /** Aura 168 — damage done versus creature type mask. */
    private static void modDamageDoneVersus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.damageDone.applyDamageDoneVersusMod(mask, amount, apply);
    }

    /** Aura 169 — crit % versus creature type mask. */
    private static void modCritPercentVersus(Unit target, SpellInfo sp, boolean apply) {
        if (apply && !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int mask = sp.misc();
        if (amount == 0 || mask == 0) {
            return;
        }
        target.chances.applyCritPercentVersusMod(mask, amount, apply);
    }

    /** Aura 170 — HandleDetectAmore → PLAYER_FIELD_BYTES2 byte 1 flag. */
    private static void modDetectAmore(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player) || !player.alive()) {
            return;
        }
        int misc = sp.misc();
        if (misc <= 0) {
            return;
        }
        player.applyDetectAmoreByte(misc, apply);
    }

    /** Aura 174 — HandleModSpellDamagePercentFromStat → SpellBaseDamageBonusDone. */
    private static void modSpellDamageOfStatPercent(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        int stat = sp.miscB();
        if (amount == 0 || schoolMask == 0 || stat < 0 || stat > 4) {
            return;
        }
        target.damageDone.applySpellDamageOfStatPercentMod(schoolMask, stat, amount, apply);
    }

    /** Aura 237 — HandleModSpellDamagePercentFromAttackPower → SpellBaseDamageBonusDone. */
    private static void modSpellDamageOfAttackPower(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.damageDone.applySpellDamageOfAttackPowerMod(schoolMask, amount, apply);
    }

    /** Aura 175 — HandleModSpellHealingPercentFromStat → SpellBaseHealingBonusDone. */
    private static void modSpellHealingOfStatPercent(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int stat = sp.misc();
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        target.healing.applySpellHealingOfStatPercentMod(stat, amount, apply);
    }

    /** Aura 238 — HandleModSpellHealingPercentFromAttackPower → SpellBaseHealingBonusDone. */
    private static void modSpellHealingOfAttackPower(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player) || !target.alive()) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        int schoolMask = sp.misc();
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        target.healing.applySpellHealingOfAttackPowerMod(schoolMask, amount, apply);
    }

    /** Aura 176 — HandleSpiritOfRedemption — IMMUNITY_DAMAGE 255; die at end. */
    private static void modSpiritOfRedemption(Unit target, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        if (apply && !player.alive()) {
            return;
        }
        player.applySpiritOfRedemption(apply);
    }

    /**
     * Aura 65 — CMaNGOS HandleModCastingSpeed → ApplyCastTimePercentMod(amount, apply).
     * Positive amount: ApplyPercentModFloatValue(UNIT_MOD_CAST_SPEED, amount, !apply).
     * Bloodlust/Heroism exclusive max later.
     */
    private static void modCastingSpeed(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        float val = amount;
        if (val > 0) {
            target.applyPercentModFloatValue(UpdateFields.UNIT_MOD_CAST_SPEED, val, !apply);
        } else {
            target.applyPercentModFloatValue(UpdateFields.UNIT_MOD_CAST_SPEED, -val, apply);
        }
    }

    /**
     * Aura 61 — CMaNGOS HandleAuraModScale: scale = max(0.1, (100+MOD_SCALE)/100 * (100+MOD_SCALE_2)/100).
     */
    private static void modScale(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.looks.applyScaleMod(amount, apply);
    }

    /** Aura 239 — same handler as MOD_SCALE; second product factor. */
    private static void modScale2(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.looks.applyScale2Mod(amount, apply);
    }

    /**
     * Aura 240 — CMaNGOS HandleAuraModExpertise → Player::UpdateExpertise BASE + OFF.
     * Item-neutral ({@code EquippedItemClass == -1}) or weapon-gated (miscB = subclass mask).
     */
    private static void modExpertise(Unit target, SpellInfo sp, boolean apply) {
        if (!(target instanceof Player player)) {
            return;
        }
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        if (sp.equippedItemClass() == -1) {
            player.weaponPower.applyExpertiseMod(amount, apply);
            return;
        }
        player.weaponPower.applyWeaponExpertiseMod(amount, sp.equippedItemClass(), sp.miscB(), apply);
    }

    /** Aura 241 — CMaNGOS HandleForceMoveForward → UNIT_FLAG2_FORCE_MOVE. */
    private static void forceMoveForward(Unit target, boolean apply) {
        target.setForceMoveForward(apply);
    }

    /**
     * Aura 243 — CMaNGOS HandleFactionOverride: LookupEntry(misc) then setFaction / RestoreOriginalFaction;
     * then RemoveUnattackableTargets.
     */
    private void factionOverride(Unit target, SpellInfo sp, boolean apply) {
        int misc = sp.misc();
        if (misc == 0 || factions.get(misc) == null) {
            return;
        }
        if (apply) {
            target.setFaction(misc);
        } else {
            target.restoreOriginalFaction();
        }
        target.removeUnattackableTargets(factions);
    }

    /** Aura 244 — CMaNGOS HandleComprehendLanguage → UNIT_FLAG2_COMPREHEND_LANG. */
    private static void comprehendLanguage(Unit target, boolean apply) {
        target.setComprehendLanguage(apply);
    }

    /** Aura 247 — CMaNGOS HandleAuraMirrorImage (creature target only). */
    private static void mirrorImage(Unit caster, Unit target, boolean apply) {
        if (!(target instanceof Creature creature)) {
            return;
        }
        if (apply) {
            creature.applyMirrorImage(caster);
        } else {
            creature.clearMirrorImage();
        }
    }

    /**
     * Aura 248 — HandleNoImmediateEffect; amount keyed by VICTIMSTATE misc for MeleeTable.
     */
    private static void modCombatResultChance(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyCombatResultChanceMod(sp.misc(), amount, apply);
    }

    /** Aura 251 — HandleNULL; track amount for CalculateEffectiveDodgeChance. */
    private static void modEnemyDodge(Unit target, SpellInfo sp, boolean apply) {
        int amount = (sp.minDmg() + sp.maxDmg()) / 2;
        if (amount == 0) {
            return;
        }
        target.chances.applyEnemyDodgeMod(amount, apply);
    }

    /** Aura 261 — CMaNGOS HandleAuraPhase → SetPhaseMask(misc) / 1; pet same mask. */
    private static void auraPhase(Unit target, SpellInfo sp, boolean apply) {
        int mask = apply ? sp.misc() : 1;
        target.setPhaseMask(mask);
        if (target instanceof Player player && player.pet != null) {
            player.pet.asUnit().setPhaseMask(mask);
            for (org.tbc.world.companion.Companion c : player.companions) {
                if (c != null && c.pet() != null) {
                    c.pet().asUnit().setPhaseMask(mask);
                }
            }
        }
    }

    /** Aura 112 — CMaNGOS RegisterOverrideScriptAura(misc). */
    private static void overrideClassScripts(Unit target, SpellInfo sp, boolean apply) {
        if (target == null || sp.misc() == 0) {
            return;
        }
        target.answers.registerOverrideScriptAura(sp.misc(), sp.id(), apply);
    }

    /**
     * Aura 26 — CMaNGOS HandleAuraModRoot / SetImmobilizedState with HasAuraType stacking.
     * Apply always SendMoveRoot (order counter); unapply clears only when no MOD_ROOT remain.
     */
    private static void modRoot(Unit target, boolean apply) {
        if (apply) {
            target.control.addRootAura();
            target.sendMoveRoot(true);
        } else if (target.control.removeRootAura()) {
            target.sendMoveRoot(false);
        }
    }

    private static boolean silencedByOther(Unit target) {
        return target.applied.has(SPELL_AURA_MOD_SILENCE) || target.applied.has(SPELL_AURA_MOD_PACIFY_SILENCE);
    }

    private static boolean pacifiedByOther(Unit target) {
        return target.applied.has(SPELL_AURA_MOD_PACIFY) || target.applied.has(SPELL_AURA_MOD_PACIFY_SILENCE);
    }

    /** Aura 12 — CMaNGOS HandleAuraModStun / SetStunned with HasAuraType stacking. */
    private static void modStun(Unit target) {
        target.control.addStunAura();
        immobilize(target);
        target.control.setStunned(true);
    }

    /**
     * CMaNGOS Unit::SetImmobilizedState → add UNIT_STAT_ROOT then SendMoveRoot(true).
     * Root itself has no UNIT_FIELD_FLAGS bit; players get SMSG_FORCE_MOVE_ROOT, other units
     * SMSG_SPLINE_MOVE_ROOT (Unit.cpp). Players' SendMoveRoot does not set unit state.
     */
    private static void immobilize(Unit target) {
        target.setRooted(true);
        target.sendMoveRoot(true);
    }
}
