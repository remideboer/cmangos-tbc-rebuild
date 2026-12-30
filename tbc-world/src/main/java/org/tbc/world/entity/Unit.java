package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AppliedAuras;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * Anything that can live, move and fight: players, creatures and pets. It holds the state that they share, such as
 * health, speed, visibility and auras, and above all the sum of what every aura does to it.
 *
 * <p>The pairs of {@code applyX} and {@code xBonus} follow one pattern: an aura calls the first when it lands and when
 * it ends, and the calculation of a blow, a heal or a speed asks for the second.
 *
 * <p>Changes when: auras can change something new on a unit; also when speed, visibility, standing or sitting, shields
 * or immunity change (docs/split-candidates.md). The rules of a fight belong in {@code combat}, those of a spell in
 * {@code spell}.
 * <p>Works with: {@code AuraEngine} (applies the auras), {@code Combat} (asks for the bonuses), {@link AppliedAuras}
 * (what each aura brought, to take it back), {@link Player} and {@link Creature} (add what only they have).
 */
public class Unit extends Entity {
    /** Spell schools closed by an interrupt. */
    public final org.tbc.world.spell.SchoolLockout lockout = new org.tbc.world.spell.SchoolLockout();
    public static final int TYPEID_UNIT = 3;
    public static final int TYPEID_PLAYER = 4;
    public static final int UNIT_FLAG_SPAWNING = 0x00000002;
    public static final int UNIT_FLAG_PLAYER_CONTROLLED = 0x8;
    public static final int UNIT_FLAG_EVADING_HOME = 0x00000010;
    /** Unit.h UNIT_FLAG_PREPARATION — arena prep; no reagent for ATTR_EX5_NO_REAGENT_WHILE_PREP. */
    public static final int UNIT_FLAG_PREPARATION = 0x00000020;
    public static final int UNIT_FLAG_NOT_ATTACKABLE_1 = 0x00000080;
    public static final int UNIT_FLAG_IMMUNE_TO_PLAYER = 0x00000100;
    public static final int UNIT_FLAG_IMMUNE_TO_NPC = 0x00000200;
    public static final int UNIT_FLAG_PVP = 0x00001000;
    /** Unit.h UNIT_FLAG_SILENCED — silenced, 2.1.1. */
    public static final int UNIT_FLAG_SILENCED = 0x00002000;
    public static final int UNIT_FLAG_UNTARGETABLE = 0x00010000;
    /** Unit.h UNIT_FLAG_PACIFIED. */
    public static final int UNIT_FLAG_PACIFIED = 0x00020000;
    public static final int UNIT_FLAG_STUNNED = 0x00040000;
    public static final int UNIT_FLAG_IN_COMBAT = 0x00080000;
    public static final int UNIT_FLAG_TAXI_FLIGHT = 0x00100000;
    /** Unit.h UNIT_FLAG_DISARMED — melee weapons disabled. */
    public static final int UNIT_FLAG_DISARMED = 0x00200000;
    /** Unit.h UNIT_FLAG_CONFUSED — subject to confused movement. */
    public static final int UNIT_FLAG_CONFUSED = 0x00400000;
    /** Unit.h UNIT_FLAG_FLEEING — subject to fleeing movement. */
    public static final int UNIT_FLAG_FLEEING = 0x00800000;
    /** Unit.h UNIT_FLAG_POSSESSED — remote control; paired with SMSG_CLIENT_CONTROL_UPDATE. */
    public static final int UNIT_FLAG_POSSESSED = 0x01000000;
    public static final int UNIT_FLAG_UNINTERACTIBLE = 0x02000000;
    public static final int UNIT_FLAG_SKINNABLE = 0x04000000;
    /** Unit.h UNIT_FLAG_PREVENT_ANIM — Feign Death. */
    public static final int UNIT_FLAG_PREVENT_ANIM = 0x20000000;
    /** Unit.h UNIT_FLAG_IMMUNE — school immunity (e.g. Divine Shield). */
    public static final int UNIT_FLAG_IMMUNE = 0x80000000;
    /** Unit.h UNIT_FLAG_MOUNT — set while SPELL_AURA_MOUNTED is applied. */
    public static final int UNIT_FLAG_MOUNT = 0x08000000;
    /** Unit.h UNIT_FLAG2_FEIGN_DEATH. */
    public static final int UNIT_FLAG2_FEIGN_DEATH = 0x00000001;
    /** Unit.h VICTIMSTATE_* — SPELL_AURA_MOD_COMBAT_RESULT_CHANCE miscvalue. */
    public static final int VICTIMSTATE_DODGE = 2;
    public static final int VICTIMSTATE_PARRY = 3;
    public static final int VICTIMSTATE_BLOCKS = 5;
    /** Unit.h UNIT_FLAG2_COMPREHEND_LANG — SPELL_AURA_COMPREHEND_LANGUAGE. */
    public static final int UNIT_FLAG2_COMPREHEND_LANG = 0x00000008;
    /** Unit.h UNIT_FLAG2_CLONED — SPELL_AURA_MIRROR_IMAGE. */
    public static final int UNIT_FLAG2_CLONED = 0x00000010;
    /** Unit.h UNIT_FLAG2_FORCE_MOVE — SPELL_AURA_FORCE_MOVE_FORWARD. */
    public static final int UNIT_FLAG2_FORCE_MOVE = 0x00000040;
    /** SharedDefines.h POWER_MANA — UNIT_FIELD_BYTES_0 power byte / POWER1. */
    public static final int POWER_MANA = 0;
    /** ChrClasses.dbc CLASS_WARRIOR — the UnitClass of most creatures. */
    public static final int CLASS_WARRIOR = 1;
    /** ChrClasses.dbc CLASS_MAGE — creature UnitClass that uses mana. */
    public static final int CLASS_MAGE = 8;
    /** SharedDefines.h UNIT_DYNFLAG_DEAD. */
    public static final int UNIT_DYNFLAG_DEAD = 0x0020;
    /** SharedDefines.h UNIT_DYNFLAG_TRACK_UNIT — Hunter's Mark. */
    public static final int UNIT_DYNFLAG_TRACK_UNIT = 0x0002;
    /** SharedDefines.h UNIT_DYNFLAG_SPECIALINFO — Beast Lore / Empathy. */
    public static final int UNIT_DYNFLAG_SPECIALINFO = 0x0010;
    public static final int UPDATEFLAG_SELF = 0x01;
    public static final int UPDATEFLAG_LOWGUID = 0x08;
    public static final int UPDATEFLAG_HIGHGUID = 0x10;
    public static final int UPDATEFLAG_LIVING = 0x20;
    public static final int UPDATEFLAG_HAS_POSITION = 0x40;
    public static final int PLAYER_CREATE_FLAGS = UPDATEFLAG_SELF | UPDATEFLAG_HIGHGUID | UPDATEFLAG_LIVING | UPDATEFLAG_HAS_POSITION;
    public static final int UNIT_STAND_STATE_STAND = 0;
    public static final int UNIT_STAND_STATE_SIT = 1;
    public static final int UNIT_STAND_STATE_SLEEP = 3;
    public static final int UNIT_STAND_STATE_DEAD = 7;
    public static final int UNIT_STAND_STATE_KNEEL = 8;
    /** UNIT_FIELD_BYTES_1 byte 3 — ghosts (BuildPlayerRepop). */
    public static final int UNIT_BYTE1_FLAG_ALWAYS_STAND = 0x01;
    /** SpellDefines.h ShapeshiftForm — UNIT_FIELD_BYTES_2 byte 3. */
    public static final int FORM_NONE = 0;
    public static final int FORM_CAT = 0x01;
    public static final int FORM_TREE = 0x02;
    public static final int FORM_TRAVEL = 0x03;
    public static final int FORM_AQUA = 0x04;
    public static final int FORM_BEAR = 0x05;
    public static final int FORM_DIREBEAR = 0x08;
    public static final int FORM_GHOSTWOLF = 0x10;
    public static final int FORM_BATTLESTANCE = 0x11;
    public static final int FORM_DEFENSIVESTANCE = 0x12;
    public static final int FORM_BERSERKERSTANCE = 0x13;
    public static final int FORM_FLIGHT_EPIC = 0x1B;
    public static final int FORM_FLIGHT = 0x1D;
    public static final int FORM_MOONKIN = 0x1F;

    /** Unit.cpp baseMoveSpeed[MOVE_RUN]. */
    public static final float BASE_RUN_SPEED = 7.0f;
    /** Unit.cpp baseMoveSpeed[MOVE_SWIM]. */
    public static final float BASE_SWIM_SPEED = 4.722222f;
    /** Unit.cpp baseMoveSpeed[MOVE_FLIGHT]. */
    public static final float BASE_FLIGHT_SPEED = 7.0f;
    /** SharedDefines.h WeaponAttackType. */
    public static final int BASE_ATTACK = 0;
    public static final int OFF_ATTACK = 1;
    public static final int RANGED_ATTACK = 2;
    public static final int MAX_ATTACK = 3;

    public MovementInfo movement = new MovementInfo();
    public long victim;
    public boolean inCombat;
    private int extraAttacks;
    /** CMaNGOS m_modWeaponHitChance[MAX_ATTACK] — SPELL_AURA_MOD_HIT_CHANCE + ratings. */
    private final float[] modWeaponHitChance = new float[MAX_ATTACK];
    /** CMaNGOS m_modSpellHitChance — SPELL_AURA_MOD_SPELL_HIT_CHANCE + CR_HIT_SPELL. */
    private float modSpellHitChance;
    /** CMaNGOS m_modSpellCritChance[MAX_SPELL_SCHOOL] — SPELL_AURA_MOD_SPELL_CRIT_CHANCE. */
    private final float[] modSpellCritChance = new float[7];
    private float critChanceBonus;
    private float dodgeBonus;
    private float parryBonus;
    private float blockBonus;
    private boolean rooted;
    /** Active SPELL_AURA_MOD_ROOT holders — SetImmobilizedState stacking. */
    private int rootAuraCount;
    /** Active SPELL_AURA_MOD_STUN holders — HasAuraType stacking before SetStunned(false). */
    private int stunAuraCount;
    /** Active SPELL_AURA_MOD_FEAR holders — HasAuraType for PREVENTS_FLEEING. */
    private int fearAuraCount;
    /** Active SPELL_AURA_MOD_STEALTH holders — HasAuraType before clearing visibility. */
    private int stealthAuraCount;
    /** Active SPELL_AURA_DETECT_STEALTH holders — Shadow Sight / isVisibleForOrDetect. */
    private int detectStealthAuraCount;
    /** Active SPELL_AURA_MOD_INVISIBILITY holders. */
    private int invisAuraCount;
    final Invisibility invisibility = new Invisibility();
    /** ObjectVisibility.h StealthType — unit vs trap. */
    public static final int STEALTH_UNIT = 0;
    public static final int STEALTH_TRAP = 1;
    public static final int STEALTH_TYPE_MAX = 2;
    /** ObjectVisibility.h InvisibilityType. */
    public static final int INVISIBILITY_TRAP = 3;
    public static final int INVISIBILITY_TYPE_MAX = 32;
    /** CMaNGOS VisibilityData::m_stealthDetectStrength[STEALTH_TYPE_MAX]. */
    private final int[] stealthDetectStrength = new int[STEALTH_TYPE_MAX];
    /** CMaNGOS VisibilityData::m_stealthStrength[STEALTH_TYPE_MAX]. */
    private final int[] stealthStrength = new int[STEALTH_TYPE_MAX];
    /** CMaNGOS VisibilityData::m_detectInvisibilityMask. */
    private int invisibilityDetectMask;
    /** CMaNGOS VisibilityData::m_invisibilityDetectValues. */
    private final int[] invisibilityDetectValues = new int[INVISIBILITY_TYPE_MAX];
    /** CMaNGOS Unit::m_threatModifier[MAX_SPELL_SCHOOL]; default 1.0. */
    private final float[] threatModifier = new float[]{1f, 1f, 1f, 1f, 1f, 1f, 1f};
    /** SPELL_AURA_MOD_DAMAGE_TAKEN stacks — GetTotalAuraModifierByMiscMask. */
    private final java.util.ArrayList<int[]> damageTakenMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_COMBAT_RESULT_CHANCE — [victimState, amount] for CalculateEffective*Chance. */
    private final java.util.ArrayList<int[]> combatResultChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ENEMY_DODGE — GetTotalAuraModifier in CalculateEffectiveDodgeChance. */
    private int enemyDodgeMod;
    /** SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN — GetTotalAuraModifier (no mask). */
    private int rangedDamageTaken;
    /** SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN — GetTotalAuraModifier (no mask). */
    private int meleeDamageTaken;
    /** SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS — GetTotalAuraModifier on victim. */
    private int rangedAttackPowerAttackerBonus;
    /** SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS. */
    private int meleeAttackPowerAttackerBonus;
    /** SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS — GetTotalAuraMultiplier when mounted. */
    private final java.util.ArrayList<Integer> mountedSpeedAlwaysMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK — GetMaxPositiveAuraModifier non_stack when mounted. */
    private int mountedSpeedNotStackPct;
    /** SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT — GetTotalAuraMultiplier (no mask). */
    private final java.util.ArrayList<Integer> rangedDamageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT — GetTotalAuraMultiplier (no mask). */
    private final java.util.ArrayList<Integer> meleeDamageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE — GetTotalAuraMultiplier for AoE taken. */
    private final java.util.ArrayList<Integer> aoeDamageAvoidanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SCALE (61) total amount for HandleAuraModScale. */
    private int scaleMod;
    /** SPELL_AURA_MOD_SCALE_2 (239) total amount for HandleAuraModScale. */
    private int scale2Mod;
    /** SPELL_AURA_MOD_HEALING — SpellBaseHealingBonusTaken by school mask. */
    private final java.util.ArrayList<int[]> healingTakenMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALING_DONE — SpellBaseHealingBonusDone by school mask. */
    private final java.util.ArrayList<int[]> flatHealingDoneMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALING_DONE_PERCENT — product in SpellHealingBonusDone. */
    private final java.util.ArrayList<Integer> healingDonePctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MECHANIC_RESISTANCE — GetTotalAuraModifierByMiscValue. */
    private final java.util.ArrayList<int[]> mechanicResistanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_DURATION_MOD — stacking % by mechanic (CalculateAuraDuration). */
    private final java.util.ArrayList<int[]> mechanicDurationMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK — max-negative only. */
    private final java.util.ArrayList<int[]> mechanicDurationModsNotStack = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DISPEL_RESIST — GetTotalAuraModifier for ProcessDispelList. */
    private int dispelResistBonus;
    /** SPELL_AURA_MOD_DEBUFF_RESISTANCE — GetTotalAuraModifierByMiscValue(dispel). */
    private final java.util.ArrayList<int[]> debuffResistanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellCritChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> flatSpellDamageVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT — [schoolMask, stat, amount] armor. */
    private final java.util.ArrayList<int[]> resistanceOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_CRITICAL_THREAT — [schoolMask, amount] threat multiplier. */
    private final java.util.ArrayList<int[]> criticalThreatMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerMeleeHitChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerRangedHitChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellHitChanceMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerMeleeCritChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerRangedCritChanceBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE — GetTotalAuraModifier on victim. */
    private int attackerSpellAndWeaponCritChanceBonus;
    /** SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT — [schoolMask, amount] on caster. */
    private final java.util.ArrayList<int[]> increasesSpellPctToHitMods = new java.util.ArrayList<>();
    /** SPELL_AURA_IGNORE_COMBAT_RESULT — MeleeHitOutcome misc values on attacker. */
    private final java.util.ArrayList<Integer> ignoreCombatResults = new java.util.ArrayList<>();
    /** SPELL_AURA_OVERRIDE_CLASS_SCRIPTS — misc script id → applying spell id. */
    private final java.util.HashMap<Integer, Integer> classScripts = new java.util.HashMap<>();
    /** SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE — GetTotalAuraModifier on victim. */
    private int attackerMeleeCritDamageBonus;
    /** SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE — GetTotalAuraModifier on victim. */
    private int attackerRangedCritDamageBonus;
    /** SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE — [schoolMask, amount] on victim. */
    private final java.util.ArrayList<int[]> attackerSpellCritDamageMods = new java.util.ArrayList<>();
    /** SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED — GetMaxPositiveAuraModifier clamp. */
    private int useNormalMovementSpeed;
    /** SPELL_AURA_MOD_HEALING_PCT — max positive and max negative in SpellHealingBonusTaken. */
    private final java.util.ArrayList<Integer> healingTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RESISTANCE_EXCLUSIVE — [schoolMask, amount] max+/- per school. */
    private final java.util.ArrayList<int[]> resistanceExclusiveMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_REGEN_DURING_COMBAT — GetTotalAuraModifier in RegenerateHealth. */
    private int regenDuringCombat;
    /** SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN — GetTotalAuraMultiplierByMiscMask. */
    private final java.util.ArrayList<int[]> damageTakenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DAMAGE_PERCENT_DONE — [schoolMask, amount], for spells of anyone and blows of a creature. */
    private final java.util.ArrayList<int[]> damageDonePctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_HEALTH_REGEN_PERCENT — product (100+amount)/100 in RegenerateHealth. */
    private final java.util.ArrayList<Integer> healthRegenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_DETECT_RANGE — GetTotalAuraModifier in GetAttackDistance. */
    private int detectRangeBonus;
    /** SPELL_AURA_MOD_DETECTED_RANGE — target GetTotalAuraModifier in GetAttackDistance. */
    private int detectedRangeBonus;
    /** SPELL_AURA_RESIST_PUSHBACK — GetTotalAuraModifier in Spell::Delayed. */
    private int resistPushbackBonus;
    /** SPELL_AURA_MOD_AOE_AVOIDANCE — GetTotalAuraModifier in MagicSpellHitResult. */
    private int aoeAvoidanceBonus;
    /** SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT — flat in RegenerateHealth while in combat. */
    private int healthRegenInCombat;
    /** SPELL_AURA_MOD_CRIT_DAMAGE_BONUS — GetTotalAuraModifier in crit damage. */
    private int critDamageBonus;
    /** SPELL_AURA_MOD_DAMAGE_DONE_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> damageDoneVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_CRIT_PERCENT_VERSUS — [creatureTypeMask, amount]. */
    private final java.util.ArrayList<int[]> critPercentVersusMods = new java.util.ArrayList<>();
    /** Item-neutral SPELL_AURA_MOD_DAMAGE_DONE — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> flatSpellDamageDoneMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT — [schoolMask, stat, amount]. */
    private final java.util.ArrayList<int[]> spellDamageOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> spellDamageOfAttackPowerMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT — [stat, amount]. */
    private final java.util.ArrayList<int[]> spellHealingOfStatPercentMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER — [schoolMask, amount]. */
    private final java.util.ArrayList<int[]> spellHealingOfAttackPowerMods = new java.util.ArrayList<>();
    /** SPELL_AURA_SPIRIT_OF_REDEMPTION active. */
    private boolean spiritOfRedemption;
    /** SPELL_AURA_AOE_CHARM — caster guid + spell id + misc radius. */
    private long aoeCharmCasterGuid;
    private int aoeCharmSpellId;
    private int aoeCharmRadius;
    /** SPELL_AURA_POWER_BURN_MANA — [amount, powerType] periodic burn. */
    private final java.util.ArrayList<int[]> powerBurnManaMods = new java.util.ArrayList<>();
    /** SPELL_AURA_INTERRUPT_REGEN holders — HasAuraType in Player::RegenerateAll. */
    private int interruptRegenCount;
    /** SPELL_AURA_SPELL_MAGNET — SelectMagnetTarget redirects magic to aura caster. */
    private final java.util.ArrayList<Unit> spellMagnets = new java.util.ArrayList<>();
    /** SPELL_AURA_ADD_CASTER_HIT_TRIGGER — SelectMagnetTarget melee/ranged path. */
    private final java.util.ArrayList<CasterHitTrigger> casterHitTriggers = new java.util.ArrayList<>();

    /** Chance percent to redirect physical hit to {@code caster}. */
    public record CasterHitTrigger(Unit caster, int chance) {}
    /** SPELL_AURA_MOD_DAMAGE_DONE_CREATURE — GetTotalAuraModifierByMiscMask(creatureTypeMask). */
    private final java.util.ArrayList<int[]> damageDoneCreatureMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone. */
    private final java.util.ArrayList<int[]> meleeApVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS — GetTotalAuraModifierByMiscMask in MeleeDamageBonusDone. */
    private final java.util.ArrayList<int[]> rangedApVersusMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_POWER_REGEN_PERCENT — [powerType, amount] product (100+amount)/100. */
    private final java.util.ArrayList<int[]> powerRegenPctMods = new java.util.ArrayList<>();
    /** SPELL_AURA_DAMAGE_SHIELD stacks — DealMeleeDamage reflect. */
    private final java.util.ArrayList<DamageShield> damageShields = new java.util.ArrayList<>();
    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_REFLECT_SPELLS). */
    private int reflectSpellsChance;
    /** SPELL_AURA_REFLECT_SPELLS_SCHOOL — GetTotalAuraModifierByMiscMask. */
    private final java.util.ArrayList<int[]> reflectSpellsSchoolMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_LANGUAGE — HandleMessagechatOpcode overwrites lang (oldest first). */
    private final java.util.ArrayList<Integer> modLanguages = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_EFFECT] types (SpellEffects). */
    private final java.util.ArrayList<Integer> effectImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_STATE] types (AuraType). */
    private final java.util.ArrayList<Integer> stateImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_SCHOOL] school masks. */
    private final java.util.ArrayList<Integer> schoolImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_DAMAGE] school masks. */
    private final java.util.ArrayList<Integer> damageImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_DISPEL] DispelType values. */
    private final java.util.ArrayList<Integer> dispelImmunities = new java.util.ArrayList<>();
    /** CMaNGOS m_spellImmune[IMMUNITY_MECHANIC] Mechanics. */
    private final java.util.ArrayList<Integer> mechanicImmunities = new java.util.ArrayList<>();
    /** SPELL_AURA_MECHANIC_IMMUNITY_MASK — misc bitmask of convertEnumToFlag(mechanic). */
    private final java.util.ArrayList<Integer> mechanicImmunityMasks = new java.util.ArrayList<>();
    /** SPELL_AURA_PROC_TRIGGER_DAMAGE stacks — HandleProcTriggerDamageAuraProc. */
    private final java.util.ArrayList<ProcTriggerDamage> procTriggerDamages = new java.util.ArrayList<>();
    /** SPELL_AURA_SCHOOL_ABSORB stacks — Unit::CalculateAbsorbAndResist. */
    private final java.util.ArrayList<SchoolAbsorb> schoolAbsorbs = new java.util.ArrayList<>();
    /** SPELL_AURA_MANA_SHIELD — absorb burns mana × multiplier. */
    private final java.util.ArrayList<ManaShield> manaShields = new java.util.ArrayList<>();
    private final java.util.ArrayList<Aura> spentShields = new java.util.ArrayList<>();
    /** SPELL_AURA_SPLIT_DAMAGE_PCT stacks — CalculateAbsorbAndResist split loop. */
    private final java.util.ArrayList<SplitDamagePct> splitDamagePcts = new java.util.ArrayList<>();
    /** SPELL_AURA_SPLIT_DAMAGE_FLAT stacks — CalculateAbsorbAndResist flat split loop. */
    private final java.util.ArrayList<SplitDamageFlat> splitDamageFlats = new java.util.ArrayList<>();
    /** SPELL_AURA_CHANNEL_DEATH_ITEM — create item for caster on death remove. */
    private final java.util.ArrayList<ChannelDeathItem> channelDeathItems = new java.util.ArrayList<>();

    /** One DAMAGE_SHIELD aura entry (spellId, amount, schoolMask). */
    public record DamageShield(int spellId, int amount, int schoolMask) {
    }

    /** One PROC_TRIGGER_DAMAGE aura entry (spellId, amount, schoolMask). */
    public record ProcTriggerDamage(int spellId, int amount, int schoolMask) {
    }

    /** What happens to the part of the damage that another unit takes. */
    @FunctionalInterface
    public interface Sharing {
        /** False when {@code bearer} is not there to take it. */
        boolean takes(Unit bearer, int spellId, int damage, int schoolMask);
    }

    /** Set along with the aura; without a world only the health of the bearer goes down. */
    public Sharing sharing = (bearer, spellId, damage, schoolMask) -> {
        bearer.setHealth(bearer.health() - damage);
        return true;
    };

    /** One SPLIT_DAMAGE_PCT aura (pct of remaining → alive caster). */
    public record SplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
    }

    /** One SPLIT_DAMAGE_FLAT aura (flat of remaining → alive caster). */
    public record SplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
    }

    /** One CHANNEL_DEATH_ITEM aura (itemId × count → caster on death). */
    public record ChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
    }

    /**
     * One MANA_SHIELD aura — amount depletes; mana cost = absorbed × manaMultiplier.
     */
    public static final class ManaShield {
        private final int spellId;
        private int amount;
        private final int schoolMask;
        private float manaMultiplier;

        public ManaShield(int spellId, int amount, int schoolMask, float manaMultiplier) {
            this.spellId = spellId;
            this.amount = amount;
            this.schoolMask = schoolMask;
            this.manaMultiplier = manaMultiplier;
        }

        public int spellId() {
            return spellId;
        }

        public int amount() {
            return amount;
        }

        public int schoolMask() {
            return schoolMask;
        }

        public float manaMultiplier() {
            return manaMultiplier;
        }

        public int take(int damage) {
            int absorbed = Math.min(amount, damage);
            amount -= absorbed;
            return absorbed;
        }
    }

    /**
     * One SCHOOL_ABSORB aura entry — amount depletes in place (CMaNGOS mod->m_amount).
     */
    public static final class SchoolAbsorb {
        private final int spellId;
        private int amount;
        private final int schoolMask;

        public SchoolAbsorb(int spellId, int amount, int schoolMask) {
            this.spellId = spellId;
            this.amount = amount;
            this.schoolMask = schoolMask;
        }

        public int spellId() {
            return spellId;
        }

        public int amount() {
            return amount;
        }

        public int schoolMask() {
            return schoolMask;
        }

        /** Absorb up to {@code damage}; returns absorbed and reduces remaining pool. */
        public int take(int damage) {
            int absorbed = Math.min(amount, damage);
            amount -= absorbed;
            return absorbed;
        }
    }
    /**
     * CMaNGOS UnitVisibility — stealth/invis adjust who sees this unit (UpdateVisibilityAndView).
     * Default VISIBILITY_ON.
     */
    private Visibility visibility = Visibility.ON;
    /** CMaNGOS GetMaxNegativeAuraModifier(SPELL_AURA_MOD_DECREASE_SPEED); 0 = none. */
    private int decreaseSpeedPct;
    /** CMaNGOS GetMaxPositiveAuraModifier(SPELL_AURA_MOD_INCREASE_SPEED); 0 = none. */
    private int increaseSpeedPct;
    /** CMaNGOS GetMaxPositiveAuraModifier(SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED); 0 = none. */
    private int increaseMountedSpeedPct;
    /** CMaNGOS GetMaxPositiveAuraModifier(SPELL_AURA_MOD_INCREASE_SWIM_SPEED); 0 = none. */
    private int increaseSwimSpeedPct;
    /** SPELL_AURA_MOD_FLIGHT_SPEED — GetTotalAuraModifier when unmounted. */
    private int flightSpeedPct;
    /** SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED — GetMaxPositiveAuraModifier when mounted. */
    private int flightSpeedMountedPct;
    /** SPELL_AURA_MOD_FLIGHT_SPEED_STACKING — GetTotalAuraMultiplier when unmounted. */
    private final java.util.ArrayList<Integer> flightSpeedStackingMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING — GetTotalAuraMultiplier when mounted. */
    private final java.util.ArrayList<Integer> flightSpeedMountedStackingMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING — GetMaxPositiveAuraModifier when unmounted. */
    private int flightSpeedNotStackingPct;
    /** SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING — GetMaxPositiveAuraModifier when mounted. */
    private int flightSpeedMountedNotStackingPct;
    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_SAFE_FALL) — yards subtracted from fall height. */
    private int safeFallBonus;
    /** CMaNGOS m_speed_rate[MOVE_RUN]; default 1.0. */
    private float runSpeedRate = 1.0f;
    public static final float BASE_WALK_SPEED = 2.5f;
    private float walkSpeed = BASE_WALK_SPEED;
    /** Custom: the part of the running speed that is left on foot at peace; 1 = all of it. */
    private float footPace = 1.0f;
    /** Percent from which something is meant to get along faster: Aspect of the Cheetah, Ghost Wolf, Travel Form, Sprint. */
    private static final int TRAVELS_FASTER = 30;
    /** CMaNGOS m_speed_rate[MOVE_SWIM]; default 1.0. */
    private float swimSpeedRate = 1.0f;
    private float flightSpeedRate = 1.0f;
    /** Classless unproficient-armor move-speed penalty (negative percent points, e.g. -15). */
    private float equipmentSpeedPenaltyPct;
    private boolean knockBackPending;
    private float knockBackVcos;
    private float knockBackVsin;
    private float knockBackHoriz;
    private float knockBackVert;

    /** CMaNGOS UNIT_STAT_ROOT — EffectKnockBack returns early. */
    public boolean rooted() {
        return rooted;
    }

    public void setRooted(boolean rooted) {
        this.rooted = rooted;
    }

    /** Stacking SPELL_AURA_MOD_ROOT — CMaNGOS HasAuraType before SetImmobilizedState(false). */
    public int rootAuraCount() {
        return rootAuraCount;
    }

    /** @return true if this was the first root (should SendMoveRoot true). */
    public boolean addRootAura() {
        rootAuraCount++;
        rooted = true;
        return rootAuraCount == 1;
    }

    /** @return true if no MOD_ROOT remain (should SendMoveRoot false). */
    public boolean removeRootAura() {
        if (rootAuraCount > 0) {
            rootAuraCount--;
        }
        if (rootAuraCount == 0) {
            rooted = false;
            return true;
        }
        return false;
    }

    /** Stacking SPELL_AURA_MOD_STUN — CMaNGOS HasAuraType before SetStunned(false). */
    public int stunAuraCount() {
        return stunAuraCount;
    }

    /** @return true if this was the first stun. */
    public boolean addStunAura() {
        stunAuraCount++;
        return stunAuraCount == 1;
    }

    /** @return true if no MOD_STUN remain (should SetStunned(false) + maybe unroot). */
    public boolean removeStunAura() {
        if (stunAuraCount > 0) {
            stunAuraCount--;
        }
        return stunAuraCount == 0;
    }

    /** Stacking SPELL_AURA_MOD_FEAR — CMaNGOS HasAuraType for HandlePreventFleeing. */
    public int fearAuraCount() {
        return fearAuraCount;
    }

    public boolean addFearAura() {
        fearAuraCount++;
        return fearAuraCount == 1;
    }

    /** @return true if no MOD_FEAR remain. */
    public boolean removeFearAura() {
        if (fearAuraCount > 0) {
            fearAuraCount--;
        }
        return fearAuraCount == 0;
    }

    /**
     * CMaNGOS UnitVisibility (Unit.h). Values match the C++ enum.
     */
    public enum Visibility {
        OFF(0),
        ON(1),
        GROUP_STEALTH(2),
        GROUP_INVISIBILITY(3),
        GROUP_NO_DETECT(4);

        public final int code;

        Visibility(int code) {
            this.code = code;
        }
    }

    /** UNIT_FIELD_BYTES_1 byte 2 — UNIT_VIS_FLAG_CREEP (Unit.h). */
    public static final int UNIT_VIS_FLAG_CREEP = 0x02;
    /** UNIT_FIELD_BYTES_1 byte 2 — UNIT_VIS_FLAG_UNTRACKABLE (Unit.h). */
    public static final int UNIT_VIS_FLAG_UNTRACKABLE = 0x04;

    public Visibility visibility() {
        return visibility;
    }

    public void setVisibility(Visibility v) {
        if (v != null) {
            visibility = v;
        }
    }

    /** Set/clear UNIT_VIS_FLAG_CREEP on UNIT_FIELD_BYTES_1 offset 2. */
    public void setVisFlagCreep(boolean apply) {
        int bytes = getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        int mask = UNIT_VIS_FLAG_CREEP << 16;
        setInt(UpdateFields.UNIT_FIELD_BYTES_1, apply ? bytes | mask : bytes & ~mask);
    }

    public boolean hasVisFlagCreep() {
        return ((getInt(UpdateFields.UNIT_FIELD_BYTES_1) >>> 16) & 0xFF & UNIT_VIS_FLAG_CREEP) != 0;
    }

    /** Set/clear UNIT_VIS_FLAG_UNTRACKABLE on UNIT_FIELD_BYTES_1 offset 2. */
    public void setVisFlagUntrackable(boolean apply) {
        int bytes = getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        int mask = UNIT_VIS_FLAG_UNTRACKABLE << 16;
        setInt(UpdateFields.UNIT_FIELD_BYTES_1, apply ? bytes | mask : bytes & ~mask);
    }

    public boolean hasVisFlagUntrackable() {
        return ((getInt(UpdateFields.UNIT_FIELD_BYTES_1) >>> 16) & 0xFF & UNIT_VIS_FLAG_UNTRACKABLE) != 0;
    }

    public int stealthAuraCount() {
        return stealthAuraCount;
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_DETECT_STEALTH). */
    public boolean hasDetectStealth() {
        return detectStealthAuraCount > 0;
    }

    /** Stacking SPELL_AURA_DETECT_STEALTH apply/unapply. */
    public void applyDetectStealth(boolean apply) {
        if (apply) {
            detectStealthAuraCount++;
        } else if (detectStealthAuraCount > 0) {
            detectStealthAuraCount--;
        }
    }

    /** CMaNGOS VisibilityData::GetStealthDetectionStrength. */
    public int stealthDetectionStrength(int stealthType) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX) {
            return 0;
        }
        return stealthDetectStrength[stealthType];
    }

    /** CMaNGOS VisibilityData::AddStealthDetectionStrength. */
    public void addStealthDetectionStrength(int stealthType, int delta) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX || delta == 0) {
            return;
        }
        stealthDetectStrength[stealthType] += delta;
        if (stealthDetectStrength[stealthType] < 0) {
            stealthDetectStrength[stealthType] = 0;
        }
    }

    /** CMaNGOS VisibilityData::GetStealthStrength. */
    public int stealthStrength(int stealthType) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX) {
            return 0;
        }
        return stealthStrength[stealthType];
    }

    /** CMaNGOS VisibilityData::AddStealthStrength. */
    public void addStealthStrength(int stealthType, int delta) {
        if (stealthType < 0 || stealthType >= STEALTH_TYPE_MAX || delta == 0) {
            return;
        }
        stealthStrength[stealthType] += delta;
        if (stealthStrength[stealthType] < 0) {
            stealthStrength[stealthType] = 0;
        }
    }

    /** CMaNGOS VisibilityData::GetInvisibilityDetectMask bit. */
    public boolean hasInvisibilityDetectMask(int index) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return false;
        }
        return (invisibilityDetectMask & (1 << index)) != 0;
    }

    /** CMaNGOS VisibilityData::SetInvisibilityDetectMask. */
    public void setInvisibilityDetectMask(int index, boolean apply) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return;
        }
        if (apply) {
            invisibilityDetectMask |= (1 << index);
        } else {
            invisibilityDetectMask &= ~(1 << index);
        }
    }

    /** CMaNGOS VisibilityData::GetInvisibilityDetectValue. */
    public int invisibilityDetectValue(int index) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX) {
            return 0;
        }
        return invisibilityDetectValues[index];
    }

    /** CMaNGOS VisibilityData::AddInvisibilityDetectValue. */
    public void addInvisibilityDetectValue(int index, int delta) {
        if (index < 0 || index >= INVISIBILITY_TYPE_MAX || delta == 0) {
            return;
        }
        invisibilityDetectValues[index] += delta;
    }

    /** CMaNGOS Unit::m_threatModifier[school]. */
    public float threatModifier(int school) {
        if (school < 0 || school >= threatModifier.length) {
            return 1.0f;
        }
        return threatModifier[school];
    }

    /** CMaNGOS ApplyPercentModFloatVar on m_threatModifier[school]. */
    public void applyThreatPercentMod(int school, float val, boolean apply) {
        if (school < 0 || school >= threatModifier.length) {
            return;
        }
        float v = val == -100.0f ? -99.99f : val;
        threatModifier[school] *= apply ? (100.0f + v) / 100.0f : 100.0f / (100.0f + v);
    }

    /**
     * CMaNGOS SPELL_AURA_MOD_DAMAGE_TAKEN apply/unapply — store mask+amount for
     * {@link #damageTakenBonus(int)}.
     */
    public void applyDamageTakenMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageTakenMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < damageTakenMods.size(); i++) {
            int[] m = damageTakenMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                damageTakenMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_TAKEN, schoolMask). */
    public int damageTakenBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageTakenMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_COMBAT_RESULT_CHANCE apply/unapply by VICTIMSTATE misc. */
    public void applyCombatResultChanceMod(int victimState, int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            combatResultChanceMods.add(new int[]{victimState, amount});
            return;
        }
        for (int i = 0; i < combatResultChanceMods.size(); i++) {
            int[] m = combatResultChanceMods.get(i);
            if (m[0] == victimState && m[1] == amount) {
                combatResultChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_COMBAT_RESULT_CHANCE, victimState). */
    public int combatResultChanceBonus(int victimState) {
        return BorrowedStats.plus(this, ownCombatResultChanceBonus(victimState), unit -> unit.combatResultChanceBonus(victimState));
    }

    private int ownCombatResultChanceBonus(int victimState) {
        int sum = 0;
        for (int[] m : combatResultChanceMods) {
            if (m[0] == victimState) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ENEMY_DODGE apply/unapply. */
    public void applyEnemyDodgeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        enemyDodgeMod += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_ENEMY_DODGE). */
    public int enemyDodgeBonus() {
        return enemyDodgeMod;
    }

    /** CMaNGOS WorldObject::SetPhaseMask. */
    public void setPhaseMask(int mask) {
        this.phaseMask = mask;
    }

    /** CMaNGOS WorldObject::GetPhaseMask. */
    public int phaseMask() {
        return phaseMask;
    }

    /** CMaNGOS Object.h InSamePhase — (GetPhaseMask() & other) != 0. */
    public boolean inSamePhase(Unit other) {
        return other != null && (phaseMask & other.phaseMask) != 0;
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN apply/unapply. */
    public void applyRangedDamageTakenMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rangedDamageTaken += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN). */
    public int rangedDamageTakenBonus() {
        return rangedDamageTaken;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN apply/unapply. */
    public void applyMeleeDamageTakenMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        meleeDamageTaken += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN). */
    public int meleeDamageTakenBonus() {
        return meleeDamageTaken;
    }

    /** CMaNGOS SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS apply/unapply. */
    public void applyRangedAttackPowerAttackerBonus(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rangedAttackPowerAttackerBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS). */
    public int rangedAttackPowerAttackerBonus() {
        return rangedAttackPowerAttackerBonus;
    }

    /** SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS: attack power for whoever strikes this unit in melee. */
    public void applyMeleeAttackPowerAttackerBonus(int amount, boolean apply) {
        meleeAttackPowerAttackerBonus += apply ? amount : -amount;
    }

    public int meleeAttackPowerAttackerBonus() {
        return meleeAttackPowerAttackerBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT apply/unapply. */
    public void applyRangedDamageTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            rangedDamageTakenPctMods.add(amount);
            return;
        }
        rangedDamageTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_RANGED_DAMAGE_TAKEN_PCT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float rangedDamageTakenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : rangedDamageTakenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT apply/unapply. */
    public void applyMeleeDamageTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            meleeDamageTakenPctMods.add(amount);
            return;
        }
        meleeDamageTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float meleeDamageTakenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : meleeDamageTakenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE apply/unapply. */
    public void applyAoeDamageAvoidanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            aoeDamageAvoidanceMods.add(amount);
            return;
        }
        aoeDamageAvoidanceMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_AOE_DAMAGE_AVOIDANCE).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float aoeDamageAvoidanceMultiplier() {
        float mult = 1.0f;
        for (int amount : aoeDamageAvoidanceMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_SCALE apply/unapply → refresh OBJECT_FIELD_SCALE_X. */
    public void applyScaleMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        scaleMod += apply ? amount : -amount;
        refreshObjectScale();
    }

    /** CMaNGOS SPELL_AURA_MOD_SCALE_2 apply/unapply → refresh OBJECT_FIELD_SCALE_X. */
    public void applyScale2Mod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        scale2Mod += apply ? amount : -amount;
        refreshObjectScale();
    }

    /**
     * CMaNGOS HandleAuraModScale:
     * max(0.1, (100+MOD_SCALE)/100 * (100+MOD_SCALE_2)/100).
     */
    private void refreshObjectScale() {
        float scale = Math.max(0.1f, (100f + scaleMod) / 100f * (100f + scale2Mod) / 100f);
        setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, scale);
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING apply/unapply. */
    public void applyHealingTakenMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            healingTakenMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < healingTakenMods.size(); i++) {
            int[] m = healingTakenMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                healingTakenMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SpellBaseHealingBonusTaken — sum by school mask. */
    public int healingTakenBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : healingTakenMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_DONE_PERCENT apply/unapply. */
    public void applyHealingDonePctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healingDonePctMods.add(amount);
            return;
        }
        healingDonePctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS SpellHealingBonusDone loop over SPELL_AURA_MOD_HEALING_DONE_PERCENT.
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float healingDonePctMultiplier() {
        float mult = 1.0f;
        for (int amount : healingDonePctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_MECHANIC_RESISTANCE apply/unapply. */
    public void applyMechanicResistanceMod(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicResistanceMods.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicResistanceMods.size(); i++) {
            int[] m = mechanicResistanceMods.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicResistanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_MECHANIC_RESISTANCE, mechanic). */
    public int mechanicResistanceBonus(int mechanic) {
        return BorrowedStats.plus(this, ownMechanicResistanceBonus(mechanic), unit -> unit.mechanicResistanceBonus(mechanic));
    }

    private int ownMechanicResistanceBonus(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : mechanicResistanceMods) {
            if (m[0] == mechanic) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_DURATION_MOD apply/unapply. */
    public void applyMechanicDurationMod(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicDurationMods.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicDurationMods.size(); i++) {
            int[] m = mechanicDurationMods.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicDurationMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MECHANIC_DURATION_MOD, mechanic). */
    public int mechanicDurationMod(int mechanic) {
        return BorrowedStats.plus(this, ownMechanicDurationMod(mechanic), unit -> unit.mechanicDurationMod(mechanic));
    }

    private int ownMechanicDurationMod(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : mechanicDurationMods) {
            if (m[0] == mechanic) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_DURATION_MOD_NOT_STACK apply/unapply. */
    public void applyMechanicDurationModNotStack(int mechanic, int amount, boolean apply) {
        if (mechanic == 0 || amount == 0) {
            return;
        }
        if (apply) {
            mechanicDurationModsNotStack.add(new int[]{mechanic, amount});
            return;
        }
        for (int i = 0; i < mechanicDurationModsNotStack.size(); i++) {
            int[] m = mechanicDurationModsNotStack.get(i);
            if (m[0] == mechanic && m[1] == amount) {
                mechanicDurationModsNotStack.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_DISPEL_RESIST apply/unapply. */
    public void applyDispelResistMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        dispelResistBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DISPEL_RESIST). */
    public int dispelResistBonus() {
        return dispelResistBonus;
    }

    /** CMaNGOS GetMaxNegativeAuraModifierByMiscValue(MECHANIC_DURATION_MOD_NOT_STACK). */
    public int mechanicDurationModNotStack(int mechanic) {
        return BorrowedStats.least(this, ownMechanicDurationModNotStack(mechanic), unit -> unit.mechanicDurationModNotStack(mechanic));
    }

    private int ownMechanicDurationModNotStack(int mechanic) {
        if (mechanic == 0) {
            return 0;
        }
        int mostNeg = 0;
        for (int[] m : mechanicDurationModsNotStack) {
            if (m[0] == mechanic && m[1] < mostNeg) {
                mostNeg = m[1];
            }
        }
        return mostNeg;
    }

    /**
     * CMaNGOS Unit::CalculateAuraDuration — min(0, stacking, not-stack max-negative).
     */
    public int calculateAuraDuration(int durationMs, int mechanic) {
        if (durationMs <= 0) {
            return durationMs;
        }
        int stacking = mechanicDurationMod(mechanic);
        int notStack = mechanicDurationModNotStack(mechanic);
        int mod = Math.min(0, Math.min(stacking, notStack));
        if (mod == 0) {
            return durationMs;
        }
        long scaled = (long) durationMs * (100 + mod) / 100;
        return scaled < 0 ? 0 : (int) scaled;
    }

    /** CMaNGOS SPELL_AURA_MOD_DEBUFF_RESISTANCE apply/unapply. */
    public void applyDebuffResistanceMod(int dispelType, int amount, boolean apply) {
        if (dispelType == 0 || amount == 0) {
            return;
        }
        if (apply) {
            debuffResistanceMods.add(new int[]{dispelType, amount});
            return;
        }
        for (int i = 0; i < debuffResistanceMods.size(); i++) {
            int[] m = debuffResistanceMods.get(i);
            if (m[0] == dispelType && m[1] == amount) {
                debuffResistanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_DEBUFF_RESISTANCE, type). */
    public int debuffResistanceBonus(int dispelType) {
        return BorrowedStats.plus(this, ownDebuffResistanceBonus(dispelType), unit -> unit.debuffResistanceBonus(dispelType));
    }

    private int ownDebuffResistanceBonus(int dispelType) {
        if (dispelType == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : debuffResistanceMods) {
            if (m[0] == dispelType) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE apply/unapply. */
    public void applyAttackerSpellCritChanceMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            attackerSpellCritChanceMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellCritChanceMods.size(); i++) {
            int[] m = attackerSpellCritChanceMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellCritChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_CHANCE, mask). */
    public int attackerSpellCritChanceBonus(int schoolMask) {
        return BorrowedStats.plus(this, ownAttackerSpellCritChanceBonus(schoolMask), unit -> unit.attackerSpellCritChanceBonus(schoolMask));
    }

    private int ownAttackerSpellCritChanceBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : attackerSpellCritChanceMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS apply/unapply. */
    public void applyFlatSpellDamageVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatSpellDamageVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < flatSpellDamageVersusMods.size(); i++) {
            int[] m = flatSpellDamageVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                flatSpellDamageVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS, mask). */
    public int flatSpellDamageVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : flatSpellDamageVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_RESISTANCE_OF_STAT_PERCENT apply/unapply. */
    public void applyResistanceOfStatPercentMod(int schoolMask, int stat, int amount, boolean apply) {
        if ((schoolMask & 1) == 0 || amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            resistanceOfStatPercentMods.add(new int[]{schoolMask, stat, amount});
            return;
        }
        for (int i = 0; i < resistanceOfStatPercentMods.size(); i++) {
            int[] m = resistanceOfStatPercentMods.get(i);
            if (m[0] == schoolMask && m[1] == stat && m[2] == amount) {
                resistanceOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Player::UpdateArmor — aura 182 portion for SCHOOL_MASK_NORMAL:
     * GetStat(miscB) * amount * 0.01.
     */
    public int resistanceOfStatPercentArmorBonus() {
        int sum = 0;
        for (int[] m : resistanceOfStatPercentMods) {
            if ((m[0] & 1) != 0) {
                sum += (int) (getInt(UpdateFields.UNIT_FIELD_STAT0 + m[1]) * (m[2] * 0.01f));
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_CRITICAL_THREAT apply/unapply. */
    public void applyCriticalThreatMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            criticalThreatMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < criticalThreatMods.size(); i++) {
            int[] m = criticalThreatMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                criticalThreatMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscMask(SPELL_AURA_MOD_CRITICAL_THREAT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float criticalThreatMultiplier(int schoolMask) {
        if (schoolMask == 0) {
            return 1.0f;
        }
        float mult = 1.0f;
        for (int[] m : criticalThreatMods) {
            if ((m[0] & schoolMask) != 0) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_HIT_CHANCE apply/unapply. */
    public void applyAttackerMeleeHitChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeHitChanceBonus += apply ? amount : -amount;
    }

    public int attackerMeleeHitChanceBonus() {
        return BorrowedStats.plus(this, attackerMeleeHitChanceBonus, unit -> unit.attackerMeleeHitChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_HIT_CHANCE apply/unapply. */
    public void applyAttackerRangedHitChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedHitChanceBonus += apply ? amount : -amount;
    }

    public int attackerRangedHitChanceBonus() {
        return BorrowedStats.plus(this, attackerRangedHitChanceBonus, unit -> unit.attackerRangedHitChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE apply/unapply. */
    public void applyAttackerSpellHitChanceMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            attackerSpellHitChanceMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellHitChanceMods.size(); i++) {
            int[] m = attackerSpellHitChanceMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellHitChanceMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_HIT_CHANCE, mask). */
    public int attackerSpellHitChanceBonus(int schoolMask) {
        return BorrowedStats.plus(this, ownAttackerSpellHitChanceBonus(schoolMask), unit -> unit.attackerSpellHitChanceBonus(schoolMask));
    }

    private int ownAttackerSpellHitChanceBonus(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : attackerSpellHitChanceMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_CHANCE apply/unapply. */
    public void applyAttackerMeleeCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerMeleeCritChanceBonus() {
        return BorrowedStats.plus(this, attackerMeleeCritChanceBonus, unit -> unit.attackerMeleeCritChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_CHANCE apply/unapply. */
    public void applyAttackerRangedCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerRangedCritChanceBonus() {
        return BorrowedStats.plus(this, attackerRangedCritChanceBonus, unit -> unit.attackerRangedCritChanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_AND_WEAPON_CRIT_CHANCE apply/unapply. */
    public void applyAttackerSpellAndWeaponCritChanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerSpellAndWeaponCritChanceBonus += apply ? amount : -amount;
    }

    public int attackerSpellAndWeaponCritChanceBonus() {
        return attackerSpellAndWeaponCritChanceBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT apply/unapply. */
    public void applyIncreasesSpellPctToHitMod(int schoolMask, int amount, boolean apply) {
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            increasesSpellPctToHitMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < increasesSpellPctToHitMods.size(); i++) {
            int[] m = increasesSpellPctToHitMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                increasesSpellPctToHitMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_INCREASES_SPELL_PCT_TO_HIT, mask). */
    public int increasesSpellPctToHitBonus(int schoolMask) {
        return BorrowedStats.plus(this, ownIncreasesSpellPctToHitBonus(schoolMask), unit -> unit.increasesSpellPctToHitBonus(schoolMask));
    }

    private int ownIncreasesSpellPctToHitBonus(int schoolMask) {
        int sum = 0;
        for (int[] m : increasesSpellPctToHitMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_IGNORE_COMBAT_RESULT apply/unapply (misc = MeleeHitOutcome). */
    public void applyIgnoreCombatResultMod(int meleeHitOutcome, boolean apply) {
        if (meleeHitOutcome == 0) {
            return;
        }
        if (apply) {
            ignoreCombatResults.add(meleeHitOutcome);
            return;
        }
        ignoreCombatResults.remove((Integer) meleeHitOutcome);
    }

    /** CMaNGOS CanDodge/Parry/BlockAbility — attacker ignores this MeleeHitOutcome. */
    public boolean ignoresCombatResult(int meleeHitOutcome) {
        return ignoreCombatResults.contains(meleeHitOutcome);
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_MELEE_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerMeleeCritDamageMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerMeleeCritDamageBonus += apply ? amount : -amount;
    }

    public int attackerMeleeCritDamageBonus() {
        return BorrowedStats.plus(this, attackerMeleeCritDamageBonus, unit -> unit.attackerMeleeCritDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_RANGED_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerRangedCritDamageMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        attackerRangedCritDamageBonus += apply ? amount : -amount;
    }

    public int attackerRangedCritDamageBonus() {
        return BorrowedStats.plus(this, attackerRangedCritDamageBonus, unit -> unit.attackerRangedCritDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE apply/unapply. */
    public void applyAttackerSpellCritDamageMod(int schoolMask, int amount, boolean apply) {
        if (amount == 0 || schoolMask == 0) {
            return;
        }
        if (apply) {
            attackerSpellCritDamageMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < attackerSpellCritDamageMods.size(); i++) {
            int[] m = attackerSpellCritDamageMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                attackerSpellCritDamageMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_ATTACKER_SPELL_CRIT_DAMAGE, mask). */
    public int attackerSpellCritDamageBonus(int schoolMask) {
        int sum = 0;
        for (int[] m : attackerSpellCritDamageMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_PCT apply/unapply. */
    public void applyHealingTakenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healingTakenPctMods.add(amount);
            return;
        }
        healingTakenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS SpellHealingBonusTaken: max negative then max positive
     * GetMax*AuraModifier(SPELL_AURA_MOD_HEALING_PCT); 1.0 when none.
     */
    public float healingTakenPctMultiplier() {
        return BorrowedStats.times(this, ownHealingTakenPctMultiplier(), unit -> unit.healingTakenPctMultiplier());
    }

    private float ownHealingTakenPctMultiplier() {
        int maxNeg = 0;
        int maxPos = 0;
        for (int amount : healingTakenPctMods) {
            if (amount < maxNeg) {
                maxNeg = amount;
            } else if (amount > maxPos) {
                maxPos = amount;
            }
        }
        float mult = 1.0f;
        if (maxNeg != 0) {
            mult *= (100.0f + maxNeg) / 100.0f;
        }
        if (maxPos != 0) {
            mult *= (100.0f + maxPos) / 100.0f;
        }
        return mult;
    }

    /**
     * CMaNGOS HandleAuraModResistanceExclusive — max positive and max negative amount
     * per school bit; mutates UNIT_FIELD_RESISTANCES by the exclusive delta.
     */
    public void applyResistanceExclusiveMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        int[] oldEff = new int[7];
        for (int i = 0; i < 7; i++) {
            oldEff[i] = resistanceExclusiveEffective(i);
        }
        if (apply) {
            resistanceExclusiveMods.add(new int[]{schoolMask, amount});
        } else {
            for (int i = 0; i < resistanceExclusiveMods.size(); i++) {
                int[] m = resistanceExclusiveMods.get(i);
                if (m[0] == schoolMask && m[1] == amount) {
                    resistanceExclusiveMods.remove(i);
                    break;
                }
            }
        }
        for (int i = 0; i < 7; i++) {
            int delta = resistanceExclusiveEffective(i) - oldEff[i];
            if (delta == 0) {
                continue;
            }
            int resistField = UpdateFields.UNIT_FIELD_RESISTANCES + i;
            setInt(resistField, getInt(resistField) + delta);
            int buffBase = amount > 0
                    ? UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE
                    : UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSNEGATIVE;
            int buffField = buffBase + i;
            setInt(buffField, getInt(buffField) + delta);
        }
    }

    private int resistanceExclusiveEffective(int school) {
        int maxPos = 0;
        int maxNeg = 0;
        int bit = 1 << school;
        for (int[] m : resistanceExclusiveMods) {
            if ((m[0] & bit) == 0) {
                continue;
            }
            if (m[1] > maxPos) {
                maxPos = m[1];
            } else if (m[1] < maxNeg) {
                maxNeg = m[1];
            }
        }
        return maxPos + maxNeg;
    }

    /** CMaNGOS SPELL_AURA_MOD_REGEN_DURING_COMBAT apply/unapply. */
    public void applyRegenDuringCombatMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        regenDuringCombat += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_REGEN_DURING_COMBAT). */
    public int regenDuringCombatBonus() {
        return regenDuringCombat;
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_MOD_REGEN_DURING_COMBAT). */
    public boolean hasRegenDuringCombat() {
        return regenDuringCombat != 0;
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN apply/unapply. */
    public void applyDamageTakenPctMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageTakenPctMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < damageTakenPctMods.size(); i++) {
            int[] m = damageTakenPctMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                damageTakenPctMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscMask(SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN).
     * Product of (100+amount)/100 for matching school masks; 1.0 when none.
     */
    public float damageTakenPctMultiplier(int schoolMask) {
        return BorrowedStats.times(this, ownDamageTakenPctMultiplier(schoolMask), unit -> unit.damageTakenPctMultiplier(schoolMask));
    }

    private float ownDamageTakenPctMultiplier(int schoolMask) {
        if (schoolMask == 0) {
            return 1.0f;
        }
        float mult = 1.0f;
        for (int[] m : damageTakenPctMods) {
            if ((m[0] & schoolMask) != 0) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }

    /** SPELL_AURA_MOD_DAMAGE_PERCENT_DONE without a weapon that it asks for. */
    public void applyDamageDonePctMod(int schoolMask, int amount, boolean apply) {
        int[] mod = {schoolMask, amount};
        if (apply) {
            damageDonePctMods.add(mod);
            return;
        }
        for (int i = 0; i < damageDonePctMods.size(); i++) {
            if (java.util.Arrays.equals(damageDonePctMods.get(i), mod)) {
                damageDonePctMods.remove(i);
                return;
            }
        }
    }

    /** Unit::SpellDamageBonusDone, and for a creature also UNIT_MOD_DAMAGE_MAINHAND TOTAL_PCT. */
    public float damageDonePctMultiplier(int schoolMask) {
        int magic = schoolMask & ~1;
        float own = ownDamageDonePctMultiplier(schoolMask);
        // The weapon damage of a companion has the physical part of its character already.
        return magic == 0 ? own : BorrowedStats.times(this, own, unit -> unit.damageDonePctMultiplier(magic));
    }

    private float ownDamageDonePctMultiplier(int schoolMask) {
        float mult = 1f;
        for (int[] m : damageDonePctMods) {
            mult *= (m[0] & schoolMask) != 0 ? Math.max(0f, (100f + m[1]) / 100f) : 1f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALTH_REGEN_PERCENT apply/unapply. */
    public void applyHealthRegenPctMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            healthRegenPctMods.add(amount);
            return;
        }
        healthRegenPctMods.remove((Integer) amount);
    }

    /**
     * CMaNGOS Player::RegenerateHealth OOC loop over SPELL_AURA_MOD_HEALTH_REGEN_PERCENT.
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float healthRegenPctMultiplier() {
        float mult = 1.0f;
        for (int amount : healthRegenPctMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_DETECT_RANGE apply/unapply. */
    public void applyDetectRangeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        detectRangeBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DETECT_RANGE). */
    public int detectRangeBonus() {
        return detectRangeBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_DETECTED_RANGE apply/unapply. */
    public void applyDetectedRangeMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        detectedRangeBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_DETECTED_RANGE) on the detected unit. */
    public int detectedRangeBonus() {
        return detectedRangeBonus;
    }

    /** CMaNGOS SPELL_AURA_RESIST_PUSHBACK apply/unapply. */
    public void applyResistPushbackMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        resistPushbackBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_RESIST_PUSHBACK). */
    public int resistPushbackBonus() {
        return resistPushbackBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_AOE_AVOIDANCE apply/unapply. */
    public void applyAoeAvoidanceMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        aoeAvoidanceBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_AOE_AVOIDANCE). */
    public int aoeAvoidanceBonus() {
        return BorrowedStats.plus(this, aoeAvoidanceBonus, unit -> unit.aoeAvoidanceBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT apply/unapply. */
    public void applyHealthRegenInCombatMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        healthRegenInCombat += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT). */
    public int healthRegenInCombatBonus() {
        return healthRegenInCombat;
    }

    /** CMaNGOS SPELL_AURA_MOD_CRIT_DAMAGE_BONUS apply/unapply. */
    public void applyCritDamageBonusMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        critDamageBonus += apply ? amount : -amount;
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_MOD_CRIT_DAMAGE_BONUS). */
    public int critDamageBonus() {
        return BorrowedStats.plus(this, critDamageBonus, unit -> unit.critDamageBonus());
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_DONE_VERSUS apply/unapply. */
    public void applyDamageDoneVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageDoneVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < damageDoneVersusMods.size(); i++) {
            int[] m = damageDoneVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                damageDoneVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_DONE_VERSUS, mask). */
    public int damageDoneVersusBonus(int creatureTypeMask) {
        return BorrowedStats.plus(this, ownDamageDoneVersusBonus(creatureTypeMask), unit -> unit.damageDoneVersusBonus(creatureTypeMask));
    }

    private int ownDamageDoneVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageDoneVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_CRIT_PERCENT_VERSUS apply/unapply. */
    public void applyCritPercentVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            critPercentVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < critPercentVersusMods.size(); i++) {
            int[] m = critPercentVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                critPercentVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_CRIT_PERCENT_VERSUS, mask). */
    public int critPercentVersusBonus(int creatureTypeMask) {
        return BorrowedStats.plus(this, ownCritPercentVersusBonus(creatureTypeMask), unit -> unit.critPercentVersusBonus(creatureTypeMask));
    }

    private int ownCritPercentVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : critPercentVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS item-neutral SPELL_AURA_MOD_DAMAGE_DONE apply/unapply. */
    public void applyFlatSpellDamageDoneMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatSpellDamageDoneMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < flatSpellDamageDoneMods.size(); i++) {
            int[] mod = flatSpellDamageDoneMods.get(i);
            if (mod[0] == schoolMask && mod[1] == amount) {
                flatSpellDamageDoneMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_DAMAGE_OF_STAT_PERCENT apply/unapply. */
    public void applySpellDamageOfStatPercentMod(int schoolMask, int stat, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            spellDamageOfStatPercentMods.add(new int[]{schoolMask, stat, amount});
            return;
        }
        for (int i = 0; i < spellDamageOfStatPercentMods.size(); i++) {
            int[] m = spellDamageOfStatPercentMods.get(i);
            if (m[0] == schoolMask && m[1] == stat && m[2] == amount) {
                spellDamageOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /** The auras that raise spell damage of a school; gear is not in here. */
    protected int spellDamageBuffs(int schoolMask) {
        return flatSpellDamageDoneMods.stream().filter(m -> (m[0] & schoolMask) != 0 && m[1] > 0)
                .mapToInt(m -> m[1]).sum();
    }

    /** A stat with everything that counts for it. A companion has it in two parts: its character and the buffs on its body. */
    public int statWorth(int stat) {
        return getInt(UpdateFields.UNIT_FIELD_STAT0 + stat);
    }

    /** The same for attack power. */
    protected float powerWorth() {
        return totalAttackPowerValue();
    }

    /**
     * CMaNGOS Unit::SpellBaseDamageBonusDone — aura 174 + 237 portions:
     * GetStat(miscB) * amount / 100 and GetTotalAttackPowerValue(BASE) * amount / 100.
     */
    public int spellBaseDamageBonusDone(int schoolMask) {
        if (schoolMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] mod : flatSpellDamageDoneMods) {
            if ((mod[0] & schoolMask) != 0) {
                sum += mod[1];
            }
        }
        for (int[] m : spellDamageOfStatPercentMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += (int) (statWorth(m[1]) * m[2] / 100.0f);
            }
        }
        float ap = powerWorth();
        for (int[] m : spellDamageOfAttackPowerMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += (int) (ap * m[1] / 100.0f);
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_DAMAGE_OF_ATTACK_POWER apply/unapply. */
    public void applySpellDamageOfAttackPowerMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            spellDamageOfAttackPowerMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < spellDamageOfAttackPowerMods.size(); i++) {
            int[] m = spellDamageOfAttackPowerMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                spellDamageOfAttackPowerMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAttackPowerValue(BASE_ATTACK) — sheet AP + mods, * (1+multiplier).
     */
    public float totalAttackPowerValue() {
        int ap = getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER)
                + getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        if (ap < 0) {
            return 0.0f;
        }
        return ap * (1.0f + getFloat(UpdateFields.UNIT_FIELD_ATTACK_POWER_MULTIPLIER));
    }

    /** The same for bow, gun and crossbow. */
    public float totalRangedAttackPowerValue() {
        int ap = getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER)
                + getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS);
        return Math.max(0, ap) * (1.0f + getFloat(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MULTIPLIER));
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_HEALING_OF_STAT_PERCENT apply/unapply. */
    public void applySpellHealingOfStatPercentMod(int stat, int amount, boolean apply) {
        if (amount == 0 || stat < 0 || stat > 4) {
            return;
        }
        if (apply) {
            spellHealingOfStatPercentMods.add(new int[]{stat, amount});
            return;
        }
        for (int i = 0; i < spellHealingOfStatPercentMods.size(); i++) {
            int[] m = spellHealingOfStatPercentMods.get(i);
            if (m[0] == stat && m[1] == amount) {
                spellHealingOfStatPercentMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Unit::SpellBaseHealingBonusDone — aura 175 portion (all schools).
     */
    public int spellBaseHealingBonusDone() {
        return spellBaseHealingBonusDone(~0);
    }

    /** CMaNGOS SPELL_AURA_MOD_HEALING_DONE apply/unapply. */
    public void applyFlatHealingDoneMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            flatHealingDoneMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < flatHealingDoneMods.size(); i++) {
            int[] mod = flatHealingDoneMods.get(i);
            if (mod[0] == schoolMask && mod[1] == amount) {
                flatHealingDoneMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS Unit::SpellBaseHealingBonusDone — auras 135 + 175 + 238:
     * GetStat * amount / 100 and GetTotalAttackPowerValue(BASE) * amount / 100 by school.
     */
    public int spellBaseHealingBonusDone(int schoolMask) {
        int sum = 0;
        for (int[] mod : flatHealingDoneMods) {
            if ((mod[0] & schoolMask) != 0) {
                sum += mod[1];
            }
        }
        for (int[] m : spellHealingOfStatPercentMods) {
            sum += (int) (statWorth(m[0]) * m[1] / 100.0f);
        }
        if (schoolMask != 0) {
            float ap = powerWorth();
            for (int[] m : spellHealingOfAttackPowerMods) {
                if ((m[0] & schoolMask) != 0) {
                    sum += (int) (ap * m[1] / 100.0f);
                }
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_SPELL_HEALING_OF_ATTACK_POWER apply/unapply. */
    public void applySpellHealingOfAttackPowerMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            spellHealingOfAttackPowerMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < spellHealingOfAttackPowerMods.size(); i++) {
            int[] m = spellHealingOfAttackPowerMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                spellHealingOfAttackPowerMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS HandleSpiritOfRedemption — IMMUNITY_DAMAGE 255 + full mana on apply;
     * suicide (health 0) at aura end.
     */
    public void applySpiritOfRedemption(boolean apply) {
        if (apply) {
            spiritOfRedemption = true;
            applyDamageImmunity(255, true);
            if (maxPower() > 0) {
                setPower(maxPower());
            }
            return;
        }
        spiritOfRedemption = false;
        applyDamageImmunity(255, false);
        setHealth(0);
    }

    public boolean hasSpiritOfRedemption() {
        return spiritOfRedemption;
    }

    /** CMaNGOS TakeCharmOf (AoE charm, non-advertised). */
    public void applyAoeCharm(long casterGuid, int spellId, int radius) {
        aoeCharmCasterGuid = casterGuid;
        aoeCharmSpellId = spellId;
        aoeCharmRadius = radius;
    }

    /** CMaNGOS Uncharm for AoE charm spell id. */
    public void clearAoeCharm(int spellId) {
        if (aoeCharmSpellId != spellId) {
            return;
        }
        aoeCharmCasterGuid = 0;
        aoeCharmSpellId = 0;
        aoeCharmRadius = 0;
    }

    public boolean hasAoeCharm() {
        return aoeCharmSpellId != 0;
    }

    public long aoeCharmCasterGuid() {
        return aoeCharmCasterGuid;
    }

    public int aoeCharmRadius() {
        return aoeCharmRadius;
    }

    /** CMaNGOS SPELL_AURA_POWER_BURN_MANA register amount + power type. */
    public void applyPowerBurnMana(int amount, int powerType, boolean apply) {
        if (amount <= 0) {
            return;
        }
        if (apply) {
            powerBurnManaMods.add(new int[]{amount, powerType});
            return;
        }
        for (int i = 0; i < powerBurnManaMods.size(); i++) {
            int[] m = powerBurnManaMods.get(i);
            if (m[0] == amount && m[1] == powerType) {
                powerBurnManaMods.remove(i);
                return;
            }
        }
    }

    public int powerBurnManaAmount() {
        int sum = 0;
        for (int[] m : powerBurnManaMods) {
            sum += m[0];
        }
        return sum;
    }

    /**
     * CMaNGOS PeriodicTick POWER_BURN_MANA — burn matching power on this unit.
     * @return total power burned
     */
    public int tickPowerBurnMana() {
        if (!alive() || powerBurnManaMods.isEmpty()) {
            return 0;
        }
        int burned = 0;
        for (int[] m : powerBurnManaMods) {
            int amount = m[0];
            int powerType = m[1];
            if (powerType < 0 || powerType >= 5) {
                continue;
            }
            int field = UpdateFields.UNIT_FIELD_POWER1 + powerType;
            int cur = getInt(field);
            int take = Math.min(cur, amount);
            if (take > 0) {
                setInt(field, cur - take);
                burned += take;
            }
        }
        return burned;
    }

    /** CMaNGOS SPELL_AURA_INTERRUPT_REGEN apply/unapply. */
    public void applyInterruptRegen(boolean apply) {
        if (apply) {
            interruptRegenCount++;
            return;
        }
        if (interruptRegenCount > 0) {
            interruptRegenCount--;
        }
    }

    /** CMaNGOS HasAuraType(SPELL_AURA_INTERRUPT_REGEN). */
    public boolean interruptRegen() {
        return interruptRegenCount > 0;
    }

    /** CMaNGOS SPELL_AURA_SPELL_MAGNET apply/unapply (magnet = aura caster). */
    public void applySpellMagnet(Unit magnetCaster, boolean apply) {
        if (apply) {
            if (magnetCaster != null) {
                spellMagnets.add(magnetCaster);
            }
            return;
        }
        if (magnetCaster != null) {
            spellMagnets.remove(magnetCaster);
            return;
        }
        if (!spellMagnets.isEmpty()) {
            spellMagnets.remove(0);
        }
    }

    /**
     * CMaNGOS SelectMagnetTarget + UseMagnet — first alive magnet caster, consumed.
     */
    public Unit takeSpellMagnet() {
        while (!spellMagnets.isEmpty()) {
            Unit magnet = spellMagnets.remove(0);
            if (magnet != null && magnet.alive()) {
                return magnet;
            }
        }
        return null;
    }

    /** Peek without consume — true when any magnet is registered. */
    public boolean hasSpellMagnet() {
        return !spellMagnets.isEmpty();
    }

    /** CMaNGOS SPELL_AURA_ADD_CASTER_HIT_TRIGGER apply/unapply. */
    public void applyCasterHitTrigger(Unit magnetCaster, int chance, boolean apply) {
        if (apply) {
            if (magnetCaster != null) {
                casterHitTriggers.add(new CasterHitTrigger(magnetCaster, chance));
            }
            return;
        }
        if (magnetCaster != null) {
            casterHitTriggers.removeIf(t -> t.caster() == magnetCaster);
            return;
        }
        if (!casterHitTriggers.isEmpty()) {
            casterHitTriggers.remove(0);
        }
    }

    /**
     * CMaNGOS SelectMagnetTarget melee path — first alive trigger that passes chance, consumed.
     * Failed rolls leave the trigger for a later hit.
     */
    public Unit takeCasterHitTrigger() {
        var it = casterHitTriggers.iterator();
        while (it.hasNext()) {
            CasterHitTrigger t = it.next();
            if (t.caster() == null || !t.caster().alive()) {
                it.remove();
                continue;
            }
            if (t.chance() <= 0) {
                continue;
            }
            if (t.chance() < 100
                    && java.util.concurrent.ThreadLocalRandom.current().nextInt(100) >= t.chance()) {
                continue;
            }
            it.remove();
            return t.caster();
        }
        return null;
    }

    public boolean hasCasterHitTrigger() {
        return !casterHitTriggers.isEmpty();
    }

    /** CMaNGOS Unit::RegisterOverrideScriptAura / HasOverrideScript / GetOverrideScript. */
    public void registerOverrideScriptAura(int scriptId, int spellId, boolean apply) {
        if (scriptId == 0) {
            return;
        }
        if (apply) {
            classScripts.put(scriptId, spellId);
        } else {
            classScripts.remove(scriptId);
        }
    }

    public boolean hasOverrideScript(int scriptId) {
        return classScripts.containsKey(scriptId);
    }

    public int overrideScriptSpellId(int scriptId) {
        return classScripts.getOrDefault(scriptId, 0);
    }

    /** CMaNGOS SPELL_AURA_MOD_DAMAGE_DONE_CREATURE apply/unapply. */
    public void applyDamageDoneCreatureMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            damageDoneCreatureMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < damageDoneCreatureMods.size(); i++) {
            int[] m = damageDoneCreatureMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                damageDoneCreatureMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_DAMAGE_DONE_CREATURE, mask). */
    public int damageDoneCreatureBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : damageDoneCreatureMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS apply/unapply. */
    public void applyMeleeAttackPowerVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            meleeApVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < meleeApVersusMods.size(); i++) {
            int[] m = meleeApVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                meleeApVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS apply/unapply. */
    public void applyRangedAttackPowerVersusMod(int creatureTypeMask, int amount, boolean apply) {
        if (creatureTypeMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            rangedApVersusMods.add(new int[]{creatureTypeMask, amount});
            return;
        }
        for (int i = 0; i < rangedApVersusMods.size(); i++) {
            int[] m = rangedApVersusMods.get(i);
            if (m[0] == creatureTypeMask && m[1] == amount) {
                rangedApVersusMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_RANGED_ATTACK_POWER_VERSUS, mask). */
    public int rangedAttackPowerVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : rangedApVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS GetTotalAuraModifierByMiscMask(SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS, mask). */
    public int meleeAttackPowerVersusBonus(int creatureTypeMask) {
        if (creatureTypeMask == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : meleeApVersusMods) {
            if ((m[0] & creatureTypeMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_POWER_REGEN_PERCENT apply/unapply (misc = Powers). */
    public void applyPowerRegenPctMod(int powerType, int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            powerRegenPctMods.add(new int[]{powerType, amount});
            return;
        }
        for (int i = 0; i < powerRegenPctMods.size(); i++) {
            int[] m = powerRegenPctMods.get(i);
            if (m[0] == powerType && m[1] == amount) {
                powerRegenPctMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscValue(SPELL_AURA_MOD_POWER_REGEN_PERCENT, power).
     */
    public float powerRegenPctMultiplier(int powerType) {
        float mult = 1.0f;
        for (int[] m : powerRegenPctMods) {
            if (m[0] == powerType) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_REFLECT_SPELLS apply/unapply — feed {@link #reflectChance()}. */
    public void applyReflectSpells(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        reflectSpellsChance += apply ? amount : -amount;
    }

    /** CMaNGOS SPELL_AURA_REFLECT_SPELLS_SCHOOL apply/unapply. */
    public void applyReflectSpellsSchool(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            reflectSpellsSchoolMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < reflectSpellsSchoolMods.size(); i++) {
            int[] m = reflectSpellsSchoolMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                reflectSpellsSchoolMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifier(SPELL_AURA_REFLECT_SPELLS) portion of GetReflectChance. */
    public int reflectChance() {
        return reflectSpellsChance;
    }

    /**
     * CMaNGOS GetReflectChance(schoolMask) — REFLECT_SPELLS + REFLECT_SPELLS_SCHOOL by mask.
     */
    public int reflectChance(int schoolMask) {
        if (schoolMask == 0) {
            return reflectSpellsChance;
        }
        int sum = reflectSpellsChance;
        for (int[] m : reflectSpellsSchoolMods) {
            if ((m[0] & schoolMask) != 0) {
                sum += m[1];
            }
        }
        return sum;
    }

    /** CMaNGOS SPELL_AURA_MOD_LANGUAGE apply/unapply (miscvalue = language id). */
    public void applyModLanguage(int languageId, boolean apply) {
        if (apply) {
            modLanguages.add(languageId);
            return;
        }
        modLanguages.remove((Integer) languageId);
    }

    /** True when any MOD_LANGUAGE aura is present (misc may be LANG_UNIVERSAL 0). */
    public boolean hasModLanguage() {
        return !modLanguages.isEmpty();
    }

    /** Oldest MOD_LANGUAGE miscvalue; 0 when none or LANG_UNIVERSAL. */
    public int modLanguage() {
        return modLanguages.isEmpty() ? 0 : modLanguages.get(0);
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_EFFECT, effect). */
    public void applyEffectImmunity(int effect, boolean apply) {
        if (effect == 0) {
            return;
        }
        if (apply) {
            effectImmunities.add(effect);
            return;
        }
        effectImmunities.remove((Integer) effect);
    }

    /** CMaNGOS IsImmuneToSpellEffect — m_spellImmune[IMMUNITY_EFFECT] contains effect. */
    public boolean isImmuneToEffect(int effect) {
        return effect != 0 && effectImmunities.contains(effect);
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_STATE, auraType). */
    public void applyStateImmunity(int auraType, boolean apply) {
        if (auraType == 0) {
            return;
        }
        if (apply) {
            stateImmunities.add(auraType);
            return;
        }
        stateImmunities.remove((Integer) auraType);
    }

    /** CMaNGOS IsImmuneToSpellEffect — m_spellImmune[IMMUNITY_STATE] contains ApplyAuraName. */
    public boolean isImmuneToAura(int auraType) {
        return auraType != 0 && stateImmunities.contains(auraType);
    }

    /**
     * CMaNGOS ApplySpellImmune(IMMUNITY_SCHOOL) + SetFlag/RemoveFlag UNIT_FLAG_IMMUNE
     * when the last school-immunity aura drops.
     */
    public void applySchoolImmunity(int schoolMask, boolean apply) {
        if (schoolMask == 0) {
            return;
        }
        if (apply) {
            schoolImmunities.add(schoolMask);
            int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
            setInt(UpdateFields.UNIT_FIELD_FLAGS, flags | UNIT_FLAG_IMMUNE);
            return;
        }
        schoolImmunities.remove((Integer) schoolMask);
        if (schoolImmunities.isEmpty()) {
            int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
            setInt(UpdateFields.UNIT_FIELD_FLAGS, flags & ~UNIT_FLAG_IMMUNE);
        }
    }

    /** CMaNGOS IsImmuneToSchool — any stored mask overlaps schoolMask. */
    public boolean isImmuneToSchool(int schoolMask) {
        if (schoolMask == 0) {
            return false;
        }
        for (int mask : schoolImmunities) {
            if ((mask & schoolMask) != 0) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_DAMAGE, schoolMask). */
    public void applyDamageImmunity(int schoolMask, boolean apply) {
        if (schoolMask == 0) {
            return;
        }
        if (apply) {
            damageImmunities.add(schoolMask);
            return;
        }
        damageImmunities.remove((Integer) schoolMask);
    }

    /** CMaNGOS IsImmuneToDamage — any stored mask overlaps schoolMask; immunity to a school covers its damage. */
    public boolean isImmuneToDamage(int schoolMask) {
        if (isImmuneToSchool(schoolMask)) {
            return true;
        }
        for (int mask : damageImmunities) {
            if ((mask & schoolMask) != 0) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS ApplySpellDispelImmunity → ApplySpellImmune(IMMUNITY_DISPEL, type). */
    public void applyDispelImmunity(int dispelType, boolean apply) {
        if (dispelType == 0) {
            return;
        }
        if (apply) {
            dispelImmunities.add(dispelType);
            return;
        }
        dispelImmunities.remove((Integer) dispelType);
    }

    /** CMaNGOS IsImmuneToSpell — m_spellImmune[IMMUNITY_DISPEL] matches spell Dispel. */
    public boolean isImmuneToDispel(int dispelType) {
        return dispelType != 0 && dispelImmunities.contains(dispelType);
    }

    /** CMaNGOS ApplySpellImmune(IMMUNITY_MECHANIC, mechanic). */
    public void applyMechanicImmunity(int mechanic, boolean apply) {
        if (mechanic == 0) {
            return;
        }
        if (apply) {
            mechanicImmunities.add(mechanic);
        } else {
            mechanicImmunities.remove((Integer) mechanic);
        }
        // Aura::HandleModMechanicImmunity: Forbearance and Weakened Soul grey the buttons they refuse.
        int state = mechanic == MECHANIC_INVULNERABILITY ? AURA_STATE_FORBEARANCE
                : mechanic == MECHANIC_SHIELD ? AURA_STATE_WEAKENED_SOUL : 0;
        if (state != 0) {
            int bit = 1 << state - 1;
            int bits = getInt(UpdateFields.UNIT_FIELD_AURASTATE) & ~bit;
            setInt(UpdateFields.UNIT_FIELD_AURASTATE, mechanicImmunities.contains(mechanic) ? bits | bit : bits);
        }
    }

    /** CMaNGOS SPELL_AURA_MECHANIC_IMMUNITY_MASK apply/unapply. */
    public void applyMechanicImmunityMask(int mask, boolean apply) {
        if (mask == 0) {
            return;
        }
        if (apply) {
            mechanicImmunityMasks.add(mask);
            return;
        }
        mechanicImmunityMasks.remove((Integer) mask);
    }

    /**
     * CMaNGOS IsImmuneToSpell / spell effect — m_spellImmune[IMMUNITY_MECHANIC]
     * or MECHANIC_IMMUNITY_MASK & convertEnumToFlag(mechanic).
     */
    public boolean isImmuneToMechanic(int mechanic) {
        if (mechanic == 0) {
            return false;
        }
        if (mechanicImmunities.contains(mechanic)) {
            return true;
        }
        int flag = 1 << (mechanic - 1);
        for (int mask : mechanicImmunityMasks) {
            if ((mask & flag) != 0) {
                return true;
            }
        }
        return false;
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_DAMAGE_SHIELD) — oldest first. */
    public java.util.List<DamageShield> damageShields() {
        return java.util.List.copyOf(damageShields);
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_PROC_TRIGGER_DAMAGE) — oldest first. */
    public java.util.List<ProcTriggerDamage> procTriggerDamages() {
        return java.util.List.copyOf(procTriggerDamages);
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SCHOOL_ABSORB) — oldest first; amounts mutate. */
    public java.util.List<SchoolAbsorb> schoolAbsorbs() {
        return java.util.List.copyOf(schoolAbsorbs);
    }

    public void addSchoolAbsorb(int spellId, int amount, int schoolMask) {
        if (amount <= 0 || schoolMask == 0) {
            return;
        }
        schoolAbsorbs.add(new SchoolAbsorb(spellId, amount, schoolMask));
    }

    public void removeSchoolAbsorb(int spellId, int schoolMask) {
        for (int i = 0; i < schoolAbsorbs.size(); i++) {
            SchoolAbsorb s = schoolAbsorbs.get(i);
            if (s.spellId() == spellId && s.schoolMask() == schoolMask) {
                schoolAbsorbs.remove(i);
                return;
            }
        }
    }

    /** What to keep of {@code aura} when this unit logs out. */
    public AppliedAuras.Saved worthOf(Aura aura) {
        return applied.worth(aura.spellId(), aura.stacks(), effect -> switch (effect.aura()) {
            case org.tbc.world.spell.AuraEngine.SPELL_AURA_SCHOOL_ABSORB -> schoolAbsorbs.stream()
                    .filter(s -> s.spellId() == effect.id()).mapToInt(SchoolAbsorb::amount).sum();
            case org.tbc.world.spell.AuraEngine.SPELL_AURA_MANA_SHIELD -> manaShields.stream()
                    .filter(s -> s.spellId() == effect.id()).mapToInt(ManaShield::amount).sum();
            default -> -1;
        });
    }

    public java.util.List<ManaShield> manaShields() {
        return java.util.List.copyOf(manaShields);
    }

    public void addManaShield(int spellId, int amount, int schoolMask, float manaMultiplier) {
        if (amount <= 0 || schoolMask == 0 || manaMultiplier <= 0f) {
            return;
        }
        manaShields.add(new ManaShield(spellId, amount, schoolMask, manaMultiplier));
    }

    /** Mana for each point that the shield {@code spellId} absorbs from now on. */
    public void manaShieldCost(int spellId, float manaMultiplier) {
        manaShields.stream().filter(s -> s.spellId() == spellId).forEach(s -> s.manaMultiplier = manaMultiplier);
    }

    public void removeManaShield(int spellId, int schoolMask) {
        for (int i = 0; i < manaShields.size(); i++) {
            ManaShield s = manaShields.get(i);
            if (s.spellId() == spellId && s.schoolMask() == schoolMask) {
                manaShields.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS mana-shield loop in CalculateAbsorbAndResist — burn mana × multiplier.
     */
    public int absorbManaShieldDamage(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return 0;
        }
        int remaining = damage;
        int absorbed = 0;
        for (int i = 0; i < manaShields.size() && remaining > 0; ) {
            ManaShield shield = manaShields.get(i);
            if ((shield.schoolMask() & schoolMask) == 0) {
                i++;
                continue;
            }
            if (shield.amount() <= 0) {
                manaShields.remove(i);
                shieldSpent(shield.spellId());
                continue;
            }
            int maxByMana = (int) (power() / shield.manaMultiplier());
            int current = Math.min(remaining, Math.min(shield.amount(), maxByMana));
            if (current <= 0) {
                i++;
                continue;
            }
            int took = shield.take(current);
            setPower(power() - (int) (took * shield.manaMultiplier()));
            absorbed += took;
            remaining -= took;
            if (shield.amount() <= 0) {
                manaShields.remove(i);
                shieldSpent(shield.spellId());
            } else {
                i++;
            }
        }
        return absorbed;
    }

    private void shieldSpent(int spellId) {
        for (Aura a : auras) {
            if (a.spellId() == spellId) {
                spentShields.add(a);
            }
        }
        auras.removeIf(a -> a.spellId() == spellId);
    }

    /** Shields that took all they could since the last call. Their icon and other effects still have to go. */
    public java.util.List<Aura> takeSpentShields() {
        if (spentShields.isEmpty()) {
            return java.util.List.of();
        }
        java.util.List<Aura> spent = spentShields.stream().filter(a -> !hasAura(a.spellId())).toList();
        spentShields.clear();
        return spent;
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SPLIT_DAMAGE_PCT) — oldest first. */
    public java.util.List<SplitDamagePct> splitDamagePcts() {
        return java.util.List.copyOf(splitDamagePcts);
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_CHANNEL_DEATH_ITEM). */
    public java.util.List<ChannelDeathItem> channelDeathItems() {
        return java.util.List.copyOf(channelDeathItems);
    }

    public void addChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
        if (itemId <= 0 || count <= 0 || caster == null) {
            return;
        }
        channelDeathItems.add(new ChannelDeathItem(spellId, itemId, count, caster));
    }

    public void removeChannelDeathItem(int spellId, int itemId, int count, Unit caster) {
        for (int i = 0; i < channelDeathItems.size(); i++) {
            ChannelDeathItem c = channelDeathItems.get(i);
            if (c.spellId() == spellId && c.itemId() == itemId && c.count() == count
                    && c.caster() == caster) {
                channelDeathItems.remove(i);
                return;
            }
        }
    }

    public void clearChannelDeathItems() {
        channelDeathItems.clear();
    }

    public void addSplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
        if (pct <= 0 || schoolMask == 0 || caster == null) {
            return;
        }
        splitDamagePcts.add(new SplitDamagePct(spellId, pct, schoolMask, caster));
    }

    public void removeSplitDamagePct(int spellId, int pct, int schoolMask, Unit caster) {
        for (int i = 0; i < splitDamagePcts.size(); i++) {
            SplitDamagePct s = splitDamagePcts.get(i);
            if (s.spellId() == spellId && s.pct() == pct && s.schoolMask() == schoolMask
                    && (caster == null || s.caster() == caster)) {
                splitDamagePcts.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetAurasByType(SPELL_AURA_SPLIT_DAMAGE_FLAT) — oldest first. */
    public java.util.List<SplitDamageFlat> splitDamageFlats() {
        return java.util.List.copyOf(splitDamageFlats);
    }

    public void addSplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
        if (amount <= 0 || schoolMask == 0 || caster == null) {
            return;
        }
        splitDamageFlats.add(new SplitDamageFlat(spellId, amount, schoolMask, caster));
    }

    public void removeSplitDamageFlat(int spellId, int amount, int schoolMask, Unit caster) {
        for (int i = 0; i < splitDamageFlats.size(); i++) {
            SplitDamageFlat s = splitDamageFlats.get(i);
            if (s.spellId() == spellId && s.amount() == amount && s.schoolMask() == schoolMask
                    && (caster == null || s.caster() == caster)) {
                splitDamageFlats.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SPLIT_DAMAGE_FLAT — redirect flat of remaining to
     * each alive aura caster (not self); returns remaining on this unit.
     */
    public int applySplitDamageFlat(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return damage;
        }
        int remaining = damage;
        for (SplitDamageFlat s : splitDamageFlats()) {
            if (remaining <= 0) {
                break;
            }
            if ((s.schoolMask() & schoolMask) == 0) {
                continue;
            }
            Unit caster = s.caster();
            if (caster == null || caster == this || !caster.alive()) {
                continue;
            }
            int splitted = Math.min(remaining, s.amount());
            remaining -= sharing.takes(caster, s.spellId(), splitted, schoolMask) ? splitted : 0;
        }
        return remaining;
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SPLIT_DAMAGE_PCT — redirect pct of remaining to
     * each alive aura caster (not self); returns remaining on this unit.
     */
    public int applySplitDamagePct(int schoolMask, int damage) {
        if (damage <= 0 || schoolMask == 0) {
            return damage;
        }
        int remaining = damage;
        for (SplitDamagePct s : splitDamagePcts()) {
            if (remaining <= 0) {
                break;
            }
            if ((s.schoolMask() & schoolMask) == 0) {
                continue;
            }
            Unit caster = s.caster();
            if (caster == null || caster == this || !caster.alive()) {
                continue;
            }
            int splitted = remaining * s.pct() / 100;
            remaining -= sharing.takes(caster, s.spellId(), splitted, schoolMask) ? splitted : 0;
        }
        return remaining;
    }

    /**
     * CMaNGOS CalculateAbsorbAndResist SCHOOL_ABSORB loop — deplete matching shields;
     * remove broken holders from {@link #auras}.
     */
    public int absorbSchoolDamage(int schoolMask, int damage) {
        soaked.clear();
        if (damage <= 0 || schoolMask == 0) {
            return 0;
        }
        int remaining = damage;
        int absorbed = 0;
        for (int i = 0; i < schoolAbsorbs.size() && remaining > 0; ) {
            SchoolAbsorb shield = schoolAbsorbs.get(i);
            if ((shield.schoolMask() & schoolMask) == 0) {
                i++;
                continue;
            }
            if (shield.amount() <= 0) {
                schoolAbsorbs.remove(i);
                shieldSpent(shield.spellId());
                continue;
            }
            int took = shield.take(remaining);
            soaked.merge(shield.spellId(), took, Integer::sum);
            absorbed += took;
            remaining -= took;
            if (shield.amount() <= 0) {
                schoolAbsorbs.remove(i);
                shieldSpent(shield.spellId());
            } else {
                i++;
            }
        }
        return absorbed;
    }

    public void addProcTriggerDamage(int spellId, int amount, int schoolMask) {
        if (amount <= 0) {
            return;
        }
        procTriggerDamages.add(new ProcTriggerDamage(spellId, amount, schoolMask));
    }

    public void removeProcTriggerDamage(int spellId, int amount, int schoolMask) {
        for (int i = 0; i < procTriggerDamages.size(); i++) {
            ProcTriggerDamage p = procTriggerDamages.get(i);
            if (p.spellId() == spellId && p.amount() == amount && p.schoolMask() == schoolMask) {
                procTriggerDamages.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS HandleAuraTransform / RestoreDisplayId — set DISPLAYID; on remove restore
     * {@link UpdateFields#UNIT_FIELD_NATIVEDISPLAYID} (stacked transform reapply later).
     */
    public void applyTransform(int displayId, boolean apply) {
        if (apply) {
            if (displayId == 0) {
                return;
            }
            setInt(UpdateFields.UNIT_FIELD_DISPLAYID, displayId);
            return;
        }
        ownShape();
    }

    public final ManaAuras manaAuras = new ManaAuras();

    private int formModel;

    /** The model of a druid form or Ghost Wolf; 0 is the own body. */
    public void showForm(int model) {
        formModel = model;
        ownShape();
    }

    /** Whether it looks like an animal, a tree or a moonkin. */
    public boolean showsForm() {
        return formModel != 0;
    }

    /** RestoreDisplayId: what the unit looks like without a transform. */
    private void ownShape() {
        setInt(UpdateFields.UNIT_FIELD_DISPLAYID, formModel != 0 ? formModel : getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID));
    }

    public void addDamageShield(int spellId, int amount, int schoolMask) {
        if (amount <= 0) {
            return;
        }
        damageShields.add(new DamageShield(spellId, amount, schoolMask));
    }

    public void removeDamageShield(int spellId, int amount, int schoolMask) {
        for (int i = 0; i < damageShields.size(); i++) {
            DamageShield s = damageShields.get(i);
            if (s.spellId() == spellId && s.amount() == amount && s.schoolMask() == schoolMask) {
                damageShields.remove(i);
                return;
            }
        }
    }

    public boolean addStealthAura() {
        stealthAuraCount++;
        return stealthAuraCount == 1;
    }

    public boolean removeStealthAura() {
        if (stealthAuraCount > 0) {
            stealthAuraCount--;
        }
        return stealthAuraCount == 0;
    }

    public int invisAuraCount() {
        return invisAuraCount;
    }

    public boolean addInvisAura() {
        invisAuraCount++;
        return invisAuraCount == 1;
    }

    public boolean removeInvisAura() {
        if (invisAuraCount > 0) {
            invisAuraCount--;
        }
        return invisAuraCount == 0;
    }

    /**
     * CMaNGOS isVisibleForOrDetect (simplified): self always; stealth hidden unless observer
     * has SPELL_AURA_DETECT_STEALTH (Shadow Sight); no-detect still hidden.
     */
    public boolean isVisibleTo(Unit observer) {
        if (observer == null || observer.guid == guid) {
            return true;
        }
        if (separatedFrom(observer)) {
            return false;
        }
        return switch (visibility) {
            case GROUP_STEALTH -> observer.hasDetectStealth();
            case GROUP_INVISIBILITY -> invisAuraCount > 0;
            case GROUP_NO_DETECT, OFF -> false;
            case ON -> true;
        };
    }

    /** Invisibility keeps the two from seeing each other. */
    public boolean separatedFrom(Unit other) {
        return Invisibility.separates(this, other);
    }

    public void changeInvisibility(int type, int amount, boolean apply) {
        invisibility.change(type, amount, apply);
    }

    /**
     * CMaNGOS Unit::SendMoveRoot when not client-controlled: SMSG_SPLINE_MOVE_ROOT / UNROOT
     * packed guid via SendMessageToSet ({@link #messageToSet}). Players override with FORCE_*.
     */
    public BiConsumer<Integer, byte[]> messageToSet;

    public void sendMoveRoot(boolean root) {
        setRooted(root);
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(guid);
        messageToSet.accept(root ? Opcodes.SMSG_SPLINE_MOVE_ROOT : Opcodes.SMSG_SPLINE_MOVE_UNROOT, b.array());
    }

    /**
     * CMaNGOS Unit::SetWaterWalk when not client-controlled: SMSG_SPLINE_MOVE_WATER_WALK / LAND_WALK
     * packed guid via {@link #messageToSet}. Players override with SMSG_MOVE_WATER_WALK / LAND_WALK.
     */
    public void sendWaterWalk(boolean enable) {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(guid);
        messageToSet.accept(enable ? Opcodes.SMSG_SPLINE_MOVE_WATER_WALK : Opcodes.SMSG_SPLINE_MOVE_LAND_WALK,
                b.array());
    }

    /**
     * CMaNGOS Unit::SetFeatherFall when not client-controlled: SMSG_SPLINE_MOVE_FEATHER_FALL / NORMAL_FALL
     * packed guid via {@link #messageToSet}. Players override with SMSG_MOVE_FEATHER_FALL / NORMAL_FALL.
     */
    public void sendFeatherFall(boolean enable) {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(guid);
        messageToSet.accept(enable ? Opcodes.SMSG_SPLINE_MOVE_FEATHER_FALL : Opcodes.SMSG_SPLINE_MOVE_NORMAL_FALL,
                b.array());
    }

    /**
     * CMaNGOS Unit::SetHover when not client-controlled: SMSG_SPLINE_MOVE_SET_HOVER / UNSET_HOVER
     * packed guid via {@link #messageToSet}. Players override with SMSG_MOVE_SET_HOVER / UNSET_HOVER.
     */
    public void sendHover(boolean enable) {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(guid);
        messageToSet.accept(enable ? Opcodes.SMSG_SPLINE_MOVE_SET_HOVER : Opcodes.SMSG_SPLINE_MOVE_UNSET_HOVER,
                b.array());
    }

    /**
     * CMaNGOS Unit::SetCanFly when not client-controlled: SMSG_SPLINE_MOVE_SET_FLYING / UNSET_FLYING
     * packed guid via {@link #messageToSet}. Players override with SMSG_MOVE_SET_CAN_FLY / UNSET_CAN_FLY.
     */
    public void sendCanFly(boolean enable) {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(guid);
        messageToSet.accept(enable ? Opcodes.SMSG_SPLINE_MOVE_SET_FLYING : Opcodes.SMSG_SPLINE_MOVE_UNSET_FLYING,
                b.array());
    }

    /** Something makes it run slower. */
    public boolean slowed() {
        return decreaseSpeedPct != 0;
    }

    /**
     * CMaNGOS UpdateSpeed(MOVE_RUN) after MOD_DECREASE_SPEED — rate *= (100+slow)/100,
     * then SetSpeedRate → SMSG_SPLINE_SET_RUN_SPEED (non-player) / FORCE (Player override).
     */
    public void setDecreaseSpeedPct(int pct) {
        decreaseSpeedPct = pct;
        updateRunSpeed();
    }

    public void setIncreaseSpeedPct(int pct) {
        increaseSpeedPct = pct;
        updateRunSpeed();
    }

    public int increaseMountedSpeedPct() {
        return increaseMountedSpeedPct;
    }

    public void setIncreaseMountedSpeedPct(int pct) {
        increaseMountedSpeedPct = pct;
        updateRunSpeed();
    }

    /** CMaNGOS SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS apply/unapply. */
    public void applyMountedSpeedAlwaysMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            mountedSpeedAlwaysMods.add(amount);
        } else {
            mountedSpeedAlwaysMods.remove((Integer) amount);
        }
        updateRunSpeed();
    }

    /**
     * CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float mountedSpeedAlwaysMultiplier() {
        float mult = 1.0f;
        for (int amount : mountedSpeedAlwaysMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK apply/unapply. */
    public void setMountedSpeedNotStackPct(int pct) {
        mountedSpeedNotStackPct = pct;
        updateRunSpeed();
    }

    public int mountedSpeedNotStackPct() {
        return mountedSpeedNotStackPct;
    }

    public void setIncreaseSwimSpeedPct(int pct) {
        increaseSwimSpeedPct = pct;
        updateSwimSpeed();
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED apply/unapply → UpdateSpeed(MOVE_FLIGHT). */
    public void applyFlightSpeedMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        flightSpeedPct += apply ? amount : -amount;
        updateFlightSpeed();
    }

    public int flightSpeedPct() {
        return flightSpeedPct;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED → UpdateSpeed(MOVE_FLIGHT) when mounted. */
    public void setFlightSpeedMountedPct(int pct) {
        flightSpeedMountedPct = pct;
        updateFlightSpeed();
    }

    public int flightSpeedMountedPct() {
        return flightSpeedMountedPct;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED_STACKING apply/unapply. */
    public void applyFlightSpeedStackingMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            flightSpeedStackingMods.add(amount);
        } else {
            flightSpeedStackingMods.remove((Integer) amount);
        }
        updateFlightSpeed();
    }

    /** CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_FLIGHT_SPEED_STACKING). */
    public float flightSpeedStackingMultiplier() {
        float mult = 1.0f;
        for (int amount : flightSpeedStackingMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING apply/unapply. */
    public void applyFlightSpeedMountedStackingMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        if (apply) {
            flightSpeedMountedStackingMods.add(amount);
        } else {
            flightSpeedMountedStackingMods.remove((Integer) amount);
        }
        updateFlightSpeed();
    }

    /** CMaNGOS GetTotalAuraMultiplier(SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_STACKING). */
    public float flightSpeedMountedStackingMultiplier() {
        float mult = 1.0f;
        for (int amount : flightSpeedMountedStackingMods) {
            mult *= (100.0f + amount) / 100.0f;
        }
        return mult;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED_NOT_STACKING → non_stack_bonus unmounted. */
    public void setFlightSpeedNotStackingPct(int pct) {
        flightSpeedNotStackingPct = pct;
        updateFlightSpeed();
    }

    public int flightSpeedNotStackingPct() {
        return flightSpeedNotStackingPct;
    }

    /** CMaNGOS SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED_NOT_STACKING → non_stack_bonus mounted. */
    public void setFlightSpeedMountedNotStackingPct(int pct) {
        flightSpeedMountedNotStackingPct = pct;
        updateFlightSpeed();
    }

    public int flightSpeedMountedNotStackingPct() {
        return flightSpeedMountedNotStackingPct;
    }

    public void addSafeFall(int yards) {
        safeFallBonus += yards;
    }

    public int safeFall() {
        return safeFallBonus;
    }

    /** CMaNGOS Unit::GetHitChance(WeaponAttackType). */
    public float weaponHitChance(int attackType) {
        return modWeaponHitChance[attackType];
    }

    /** CMaNGOS HandleModHitChance creature path / UpdateWeaponHitChances EquippedItemClass −1. */
    public void adjustWeaponHitChance(int attackType, float delta) {
        modWeaponHitChance[attackType] += delta;
    }

    /** CMaNGOS Unit::GetHitChance(SpellSchoolMask) base — m_modSpellHitChance. */
    public float spellHitChance() {
        return modSpellHitChance;
    }

    /** CMaNGOS HandleModSpellHitChance creature path / UpdateSpellHitChances aura sum. */
    public void adjustSpellHitChance(float delta) {
        modSpellHitChance += delta;
    }

    /** Aura 52 on a creature: percent points of critical strikes on top of its own five. */
    public float critChanceBonus() {
        return critChanceBonus;
    }

    public void adjustCritChance(float delta) {
        critChanceBonus += delta;
    }

    /** Aura 49 on a creature. */
    public float dodgeBonus() {
        return dodgeBonus;
    }

    public void adjustDodge(float delta) {
        dodgeBonus += delta;
    }

    /** Aura 47 on a creature. */
    public float parryBonus() {
        return parryBonus;
    }

    public void adjustParry(float delta) {
        parryBonus += delta;
    }

    /** Aura 51 on a creature. */
    public float blockBonus() {
        return blockBonus;
    }

    public void adjustBlock(float delta) {
        blockBonus += delta;
    }

    /** CMaNGOS m_modSpellCritChance[school]. */
    public float spellCritChance(int school) {
        return modSpellCritChance[school];
    }

    /** CMaNGOS HandleModSpellCritChance creature path. */
    public void adjustSpellCritChance(int school, float delta) {
        modSpellCritChance[school] += delta;
    }

    /**
     * CMaNGOS Unit::SetFeignDeath — FLAGS_2 FEIGN_DEATH + DYNFLAG_DEAD on apply always.
     * PLAYER_CONTROLLED success → CombatStop; failed resist roll → SendFeignDeathResisted, keep combat.
     * NPC never CombatStop.
     */
    public void setFeignDeath(boolean apply) {
        setFeignDeath(apply, true);
    }

    public void setFeignDeath(boolean apply, boolean success) {
        int f2 = getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        int dyn = getInt(UpdateFields.UNIT_DYNAMIC_FLAGS);
        if (apply) {
            boolean playerControlled = playerControlled();
            if (playerControlled && success) {
                combatStop();
            }
            if (playerControlled && !success) {
                sendFeignDeathResisted();
            }
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 | UNIT_FLAG2_FEIGN_DEATH);
            setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn | UNIT_DYNFLAG_DEAD);
        } else {
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 & ~UNIT_FLAG2_FEIGN_DEATH);
            setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, dyn & ~UNIT_DYNFLAG_DEAD);
        }
    }

    /** A pet or a charmed creature carries the flag. A player does not send it, but always is one. */
    /** Unit::GetMasterGuid: who charmed it, else who summoned it. */
    public long masterGuid() {
        long charmer = getGuid(UpdateFields.UNIT_FIELD_CHARMEDBY);
        return charmer != 0L ? charmer : getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY);
    }

    public boolean playerControlled() {
        return (getInt(UpdateFields.UNIT_FIELD_FLAGS) & UNIT_FLAG_PLAYER_CONTROLLED) != 0;
    }

    public boolean isFeigningDeath() {
        return (getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & UNIT_FLAG2_FEIGN_DEATH) != 0;
    }

    /** CMaNGOS HandleForceMoveForward → SetFlag/RemoveFlag UNIT_FLAG2_FORCE_MOVE. */
    public void setForceMoveForward(boolean apply) {
        int f2 = getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        if (apply) {
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 | UNIT_FLAG2_FORCE_MOVE);
        } else {
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 & ~UNIT_FLAG2_FORCE_MOVE);
        }
    }

    /** CMaNGOS HandleComprehendLanguage → SetFlag/RemoveFlag UNIT_FLAG2_COMPREHEND_LANG. */
    public void setComprehendLanguage(boolean apply) {
        int f2 = getInt(UpdateFields.UNIT_FIELD_FLAGS_2);
        if (apply) {
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 | UNIT_FLAG2_COMPREHEND_LANG);
        } else {
            setInt(UpdateFields.UNIT_FIELD_FLAGS_2, f2 & ~UNIT_FLAG2_COMPREHEND_LANG);
        }
    }

    /** CMaNGOS Unit::setFaction → UNIT_FIELD_FACTIONTEMPLATE. */
    public void setFaction(int factionId) {
        this.faction = factionId;
        setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, factionId);
    }

    /** CMaNGOS Unit::RestoreOriginalFaction — overridden on Player / Creature. */
    public void restoreOriginalFaction() {
    }

    public float walkSpeed() {
        return walkSpeed;
    }

    /** Custom: docs/features/calm-pace.md. Nothing else changes how fast somebody walks (Unit::UpdateSpeed MOVE_WALK). */
    public void walkSpeed(float yardsPerSecond) {
        if (yardsPerSecond != walkSpeed) {
            walkSpeed = yardsPerSecond;
            sendWalkSpeedChange();
        }
    }

    public float runSpeed() {
        return runSpeedRate * BASE_RUN_SPEED;
    }

    public float swimSpeed() {
        return swimSpeedRate * BASE_SWIM_SPEED;
    }

    public float flightSpeed() {
        return flightSpeedRate * BASE_FLIGHT_SPEED;
    }

    /** Classless armor penalty: negative percent points summed from unproficient pieces. */
    public void setEquipmentSpeedPenaltyPct(float pct) {
        if (pct > 0f) {
            pct = 0f;
        }
        if (pct < -90f) {
            pct = -90f;
        }
        if (pct == equipmentSpeedPenaltyPct) {
            return;
        }
        equipmentSpeedPenaltyPct = pct;
        updateRunSpeed();
    }

    public float equipmentSpeedPenaltyPct() {
        return equipmentSpeedPenaltyPct;
    }

    /** Custom: docs/features/calm-pace.md. */
    public void footPace(float part) {
        if (part != footPace) {
            footPace = part;
            updateRunSpeed();
        }
    }

    /** It runs slower than it could, because nothing asks for hurry. */
    public boolean takesItEasy() {
        return footPace < 1f && !isMounted() && increaseSpeedPct < TRAVELS_FASTER;
    }

    private void updateRunSpeed() {
        // Unit::UpdateSpeed MOVE_RUN: mounted uses main MOUNTED_SPEED + max(ALWAYS, NOT_STACK);
        // else INCREASE_SPEED; then slow; USE_NORMAL_MOVEMENT_SPEED clamps rate.
        float rate;
        if (isMounted()) {
            float stackBonus = mountedSpeedAlwaysMultiplier();
            float nonStackBonus = mountedSpeedNotStackPct != 0
                    ? (100.0f + mountedSpeedNotStackPct) / 100.0f : 1.0f;
            float bonus = nonStackBonus > stackBonus ? nonStackBonus : stackBonus;
            rate = increaseMountedSpeedPct != 0
                    ? bonus * (100.0f + increaseMountedSpeedPct) / 100.0f : bonus;
        } else {
            int mainPct = increaseSpeedPct;
            rate = mainPct != 0 ? (100.0f + mainPct) / 100.0f : 1.0f;
            if (takesItEasy()) {
                rate *= footPace;
            }
        }
        if (decreaseSpeedPct != 0) {
            rate *= (100.0f + decreaseSpeedPct) / 100.0f;
        }
        if (equipmentSpeedPenaltyPct != 0f) {
            rate *= (100.0f + equipmentSpeedPenaltyPct) / 100.0f;
        }
        if (useNormalMovementSpeed > 0) {
            float maxRate = useNormalMovementSpeed / BASE_RUN_SPEED;
            if (rate > maxRate) {
                rate = maxRate;
            }
        }
        if (rate < 0.01f) {
            rate = 0.01f;
        }
        if (rate == runSpeedRate) {
            return;
        }
        runSpeedRate = rate;
        sendRunSpeedChange();
    }

    /** CMaNGOS SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED apply/unapply (max positive). */
    public void setUseNormalMovementSpeed(int amount) {
        useNormalMovementSpeed = Math.max(0, amount);
        updateRunSpeed();
    }

    public int useNormalMovementSpeed() {
        return useNormalMovementSpeed;
    }

    /** CMaNGOS Unit::IsMounted — Player.mounted / UNIT_FIELD_MOUNTDISPLAYID. */
    public boolean isMounted() {
        if (this instanceof Player player) {
            return player.mounted;
        }
        return getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID) != 0;
    }

    /**
     * CMaNGOS Unit::Mount / Unmount — MOUNTDISPLAYID + UNIT_FLAG_MOUNT; Player.mounted;
     * UpdateSpeed(MOVE_RUN).
     */
    public void mount(int displayId, boolean apply) {
        if (apply) {
            if (displayId == 0) {
                return;
            }
            setInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, displayId);
            setInt(UpdateFields.UNIT_FIELD_FLAGS,
                    getInt(UpdateFields.UNIT_FIELD_FLAGS) | UNIT_FLAG_MOUNT);
            if (this instanceof Player player) {
                player.mounted = true;
            }
            updateRunSpeed();
            updateFlightSpeed();
            return;
        }
        setInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, 0);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_MOUNT);
        if (this instanceof Player player) {
            player.mounted = false;
        }
        updateRunSpeed();
        updateFlightSpeed();
    }

    private void updateSwimSpeed() {
        // Unit::UpdateSpeed MOVE_SWIM: main_speed_mod = MOD_INCREASE_SWIM_SPEED.
        float rate = increaseSwimSpeedPct != 0 ? (100.0f + increaseSwimSpeedPct) / 100.0f : 1.0f;
        if (rate < 0.01f) {
            rate = 0.01f;
        }
        if (rate == swimSpeedRate) {
            return;
        }
        swimSpeedRate = rate;
        sendSwimSpeedChange();
    }

    private void updateFlightSpeed() {
        // Unit::UpdateSpeed MOVE_FLIGHT: mounted MaxPositive MOUNTED; else main + max(stack, non_stack).
        float rate = 1.0f;
        if (isMounted()) {
            float stackBonus = flightSpeedMountedStackingMultiplier();
            float nonStackBonus = (100.0f + flightSpeedMountedNotStackingPct) / 100.0f;
            float bonus = Math.max(stackBonus, nonStackBonus);
            if (flightSpeedMountedPct != 0) {
                rate = bonus * (100.0f + flightSpeedMountedPct) / 100.0f;
            } else {
                rate = bonus;
            }
        } else {
            float stackBonus = flightSpeedStackingMultiplier();
            float nonStackBonus = (100.0f + flightSpeedNotStackingPct) / 100.0f;
            float bonus = Math.max(stackBonus, nonStackBonus);
            if (flightSpeedPct != 0) {
                rate = bonus * (100.0f + flightSpeedPct) / 100.0f;
            } else {
                rate = bonus;
            }
        }
        if (rate < 0.01f) {
            rate = 0.01f;
        }
        if (rate == flightSpeedRate) {
            return;
        }
        flightSpeedRate = rate;
        sendFlightSpeedChange();
    }

    /** Non-player: SMSG_SPLINE_SET_RUN_SPEED packed guid + float speed. */
    protected void sendRunSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(runSpeed());
        messageToSet.accept(Opcodes.SMSG_SPLINE_SET_RUN_SPEED, b.array());
    }

    /** Only a player's client has to be told: a creature's path names its own pace. */
    protected void sendWalkSpeedChange() {
    }

    /** Non-player: SMSG_SPLINE_SET_SWIM_SPEED packed guid + float speed. */
    protected void sendSwimSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(swimSpeed());
        messageToSet.accept(Opcodes.SMSG_SPLINE_SET_SWIM_SPEED, b.array());
    }

    /** Non-player: SMSG_SPLINE_SET_FLIGHT_SPEED packed guid + float speed. */
    protected void sendFlightSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(flightSpeed());
        messageToSet.accept(Opcodes.SMSG_SPLINE_SET_FLIGHT_SPEED, b.array());
    }

    /**
     * CMaNGOS Unit::KnockBackFrom — angle from {@code from} to this (self: o+π).
     * Speeds are what SMSG_MOVE_KNOCK_BACK carries (vert is inverted on the wire).
     */
    public void knockBackFrom(Unit from, float horiz, float vert) {
        if (rooted || from == null) {
            return;
        }
        float angle = from == this
                ? o + (float) Math.PI
                : (float) Math.atan2(y - from.y, x - from.x);
        knockBackWithAngle(angle, horiz, vert);
    }

    /** CMaNGOS Unit::KnockBackWithAngle — SMSG_MOVE_KNOCK_BACK direction. */
    public void knockBackWithAngle(float angle, float horiz, float vert) {
        knockBackVcos = (float) Math.cos(angle);
        knockBackVsin = (float) Math.sin(angle);
        knockBackHoriz = horiz;
        knockBackVert = vert;
        knockBackPending = true;
    }

    public boolean hasKnockBack() {
        return knockBackPending;
    }

    public float knockBackVcos() {
        return knockBackVcos;
    }

    public float knockBackVsin() {
        return knockBackVsin;
    }

    public float knockBackHoriz() {
        return knockBackHoriz;
    }

    public float knockBackVert() {
        return knockBackVert;
    }

    private boolean canDualWield;

    public boolean canDualWield() {
        return canDualWield;
    }

    /** CMaNGOS Unit::SetCanDualWield. Dual Wield 674. */
    public void setCanDualWield(boolean value) {
        canDualWield = value;
    }

    private boolean canParry;

    public boolean canParry() {
        return canParry;
    }

    /** CMaNGOS Unit::SetCanParry. Parry 3127. */
    public void setCanParry(boolean value) {
        canParry = value;
    }

    private boolean canBlock;

    public boolean canBlock() {
        return canBlock;
    }

    /** CMaNGOS Unit::SetCanBlock. Block 107. */
    public void setCanBlock(boolean value) {
        canBlock = value;
    }

    /** CMaNGOS m_ObjectSlotGuid — trap/totem GO slots (MAX_TOTEM_SLOT 4). */
    public static final int MAX_OBJECT_SLOT = 4;
    private final GameObject[] objectSlots = new GameObject[MAX_OBJECT_SLOT];

    public GameObject objectSlot(int slot) {
        if (slot < 0 || slot >= MAX_OBJECT_SLOT) {
            return null;
        }
        return objectSlots[slot];
    }

    public void setObjectSlot(int slot, GameObject go) {
        if (slot < 0 || slot >= MAX_OBJECT_SLOT) {
            return;
        }
        objectSlots[slot] = go;
    }

    /** CMaNGOS EffectSummonObjectWild — GO has no owner / object slot. */
    private GameObject lastWildObject;

    public GameObject lastWildObject() {
        return lastWildObject;
    }

    public void setLastWildObject(GameObject go) {
        lastWildObject = go;
    }

    /** CMaNGOS EffectTransmitted — summoned GO at caster (portals / Lightwell). */
    private GameObject lastTransmittedObject;

    public GameObject lastTransmittedObject() {
        return lastTransmittedObject;
    }

    public void setLastTransmittedObject(GameObject go) {
        lastTransmittedObject = go;
    }

    /** CMaNGOS EffectSummonType — summoned creature at caster (dest stand-in). */
    private Creature lastSummon;

    public Creature lastSummon() {
        return lastSummon;
    }

    public void setLastSummon(Creature summoned) {
        lastSummon = summoned;
    }

    /** CMaNGOS EffectPersistentAA — dynobject at dest. */
    private DynamicObject lastDynObject;

    public DynamicObject lastDynObject() {
        return lastDynObject;
    }

    public void setLastDynObject(DynamicObject dyn) {
        lastDynObject = dyn;
    }

    /** CMaNGOS HostileRefManager m_redirectionTargetGuid — 2.x redirects full threat. */
    private long threatRedirectionGuid;

    public long threatRedirectionGuid() {
        return threatRedirectionGuid;
    }

    public void setThreatRedirection(long guid) {
        threatRedirectionGuid = guid;
    }

    /** CMaNGOS StartEvents_Event — dbscripts_on_event id from EffectSendEvent. */
    private int lastSendEvent;

    public int lastSendEvent() {
        return lastSendEvent;
    }

    public void setLastSendEvent(int eventId) {
        lastSendEvent = eventId;
    }

    /** CMaNGOS Unit::SetStunned — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_STUNNED, apply). */
    public void setStunned(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_STUNNED : flags & ~UNIT_FLAG_STUNNED);
    }

    /** CMaNGOS HandleAuraModSilence — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_SILENCED). */
    public void setSilenced(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_SILENCED : flags & ~UNIT_FLAG_SILENCED);
    }

    /** CMaNGOS HandleAuraModPacify — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_PACIFIED). */
    public void setPacified(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_PACIFIED : flags & ~UNIT_FLAG_PACIFIED);
    }

    /** CMaNGOS Unit::SetFleeing — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_FLEEING). */
    public void setFleeing(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_FLEEING : flags & ~UNIT_FLAG_FLEEING);
    }

    /** CMaNGOS Unit::SetConfused — SetFlag/RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_CONFUSED). */
    public void setConfused(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_CONFUSED : flags & ~UNIT_FLAG_CONFUSED);
    }

    /** CMaNGOS HandleAuraModDisarm — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_DISARMED, apply). */
    public void setDisarmed(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_DISARMED : flags & ~UNIT_FLAG_DISARMED);
    }

    /** CMaNGOS HandleModUnattackable — ApplyModFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_UNTARGETABLE, apply). */
    public void setUntargetable(boolean apply) {
        int flags = getInt(UpdateFields.UNIT_FIELD_FLAGS);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                apply ? flags | UNIT_FLAG_UNTARGETABLE : flags & ~UNIT_FLAG_UNTARGETABLE);
    }

    /** CMaNGOS RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_SPAWNING). EffectSpawn. */
    public void clearSpawningFlag() {
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_SPAWNING);
    }

    /** CMaNGOS RemoveFlag(UNIT_FIELD_FLAGS, UNIT_FLAG_SKINNABLE). EffectSkinning. */
    public void clearSkinnableFlag() {
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_SKINNABLE);
    }

    /** CMaNGOS Unit::CombatStop — leave combat, clear victim. The flag goes too, or the client keeps showing it. */
    public void combatStop() {
        inCombat = false;
        victim = 0;
        setInt(UpdateFields.UNIT_FIELD_FLAGS, getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_IN_COMBAT);
    }

    /**
     * CMaNGOS Unit::RemoveUnattackableTargets — after faction flip, drop creature
     * attackers (and their threat toward this) that {@link org.tbc.world.combat.Relations#canAttack}
     * no longer allows.
     */
    public void removeUnattackableTargets(org.tbc.world.combat.Factions factions) {
        if (factions == null) {
            return;
        }
        List<Unit> drop = new ArrayList<>();
        for (Unit attacker : List.copyOf(attackers)) {
            if (!(attacker instanceof Creature)) {
                continue;
            }
            if (!org.tbc.world.combat.Relations.canAttack(this, attacker, factions)) {
                drop.add(attacker);
            }
        }
        for (Unit other : drop) {
            attackers.remove(other);
            other.combatStop();
            if (other.victim == guid) {
                other.victim = 0;
            }
            if (victim == other.guid) {
                victim = 0;
                inCombat = false;
            }
            if (other instanceof Creature oc) {
                oc.threatManager.modifyThreatPercent(this, -101);
            }
            if (this instanceof Creature self) {
                self.threatManager.modifyThreatPercent(other, -101);
            }
        }
    }

    public int extraAttacks() {
        return extraAttacks;
    }

    /** Unit::DoExtraAttacks: main-hand swings at once, until {@code swing} finds nobody left to hit. */
    public void useExtraAttacks(java.util.function.BooleanSupplier swing) {
        while (extraAttacks > 0) {
            extraAttacks = swing.getAsBoolean() ? extraAttacks - 1 : 0;
        }
    }

    /** CMaNGOS m_extraAttacks += damage, cap 5. */
    public void addExtraAttacks(int count) {
        if (!alive() || count <= 0) {
            return;
        }
        extraAttacks += count;
        if (extraAttacks > 5) {
            extraAttacks = 5;
        }
    }

    public int level = 1;
    public String name = "";
    public int faction;
    public int entry;
    /** Object.h m_phaseMask — default 1; SPELL_AURA_PHASE. */
    private int phaseMask = 1;
    public String scriptName = "";
    public final List<Aura> auras = new AuraList();
    private final List<Unit> attackers = new ArrayList<>();

    /** CMaNGOS getAttackers — units currently attacking this one. */
    public void addAttacker(Unit attacker) {
        attackers.add(attacker);
    }

    public List<Unit> attackers() {
        return attackers;
    }

    /** CMaNGOS Player::SendFeignDeathResisted — empty SMSG_FEIGN_DEATH_RESISTED. */
    public void sendFeignDeathResisted() {
    }

    /** CMaNGOS ProcessDispelList — remove up to max auras; 0 means 1. */
    public int dispelAuras(int max) {
        int n = Math.max(1, max);
        int removed = 0;
        while (removed < n && !auras.isEmpty()) {
            auras.remove(auras.size() - 1);
            removed++;
        }
        return removed;
    }

    public long lastMeleeMs;
    public long lastOffhandMeleeMs;
    /** Ranged swing clock for Auto Shot. 0 means the next shot is ready. */
    public long lastRangedMs;
    public int lastSwingError;
    public int threat;

    public Unit(int valueCount, int typeId) {
        super(valueCount, typeId);
        updateFlags = UPDATEFLAG_HIGHGUID | UPDATEFLAG_LIVING | UPDATEFLAG_HAS_POSITION;
        setFloat(UpdateFields.OBJECT_FIELD_SCALE_X, 1.0f);
        setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, 1.0f);
        setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 1.0f);
        setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 3.0f);
    }

    @Override
    public void relocate(float x, float y, float z, float o) {
        super.relocate(x, y, z, o);
        movement.x = x;
        movement.y = y;
        movement.z = z;
        movement.o = o;
    }

    /** CMaNGOS Unit::GetAngle + SetFacingTo / SetOrientation. EffectDistract. */
    public void setFacingTo(float destX, float destY) {
        relocate(x, y, z, (float) Math.atan2(destY - y, destX - x));
    }

    public int health() {
        return getInt(UpdateFields.UNIT_FIELD_HEALTH);
    }

    public int maxHealth() {
        return getInt(UpdateFields.UNIT_FIELD_MAXHEALTH);
    }

    public ChargeProc chargeProc;
    public Seed seed;

    /** Unit::IsNonMeleeSpellCasted: behind a cast bar or in a channel. */
    public boolean busyCasting() {
        return false;
    }

    /** Whose weapons it strikes with: a player, or the character of a companion. Null for anyone else. */
    public Player holder() {
        return null;
    }

    /** The price of an ability. Nobody hurts the unit, so nothing answers. */
    public void payHealth(int cost) {
        ChargeProc waiting = chargeProc;
        Seed planted = seed;
        chargeProc = null;
        seed = null;
        setHealth(health() - cost);
        chargeProc = waiting;
        seed = planted;
    }

    public void setHealth(int h) {
        int before = health();
        int next = Math.max(0, Math.min(h, maxHealth() == 0 ? h : maxHealth()));
        setInt(UpdateFields.UNIT_FIELD_HEALTH, next);
        if (chargeProc != null && next < before) {
            chargeProc.hurt(before - next);
        }
        if (seed != null && next < before) {
            seed.hurt(before - next);
        }
        refreshHealthAuraStates();
        if (before > 0 && next == 0) {
            dropComboHolders();
        }
    }

    /** SpellAuraDefines.h AuraState. State n is bit n-1 of UNIT_FIELD_AURASTATE; the client greys spells by it. */
    public static final int AURA_STATE_HEALTHLESS_20_PERCENT = 2;
    public static final int AURA_STATE_HEALTHLESS_35_PERCENT = 13;
    public static final int AURA_STATE_FORBEARANCE = 17;
    public static final int AURA_STATE_WEAKENED_SOUL = 18;
    private static final int MECHANIC_SHIELD = 19;
    private static final int MECHANIC_INVULNERABILITY = 25;

    /** Aura amount a script chose at cast time, by spell id. The catalog row does not hold it. */
    public final Map<Integer, Integer> scriptedAuraAmounts = new HashMap<>();
    /** What the blows of a pet are worth by how happy it is. */
    public float mood = 1f;

    /** The aura modifiers that hold now, so that a recast or an expiry takes off exactly what was put on. */
    public final AppliedAuras applied = new AppliedAuras();

    /** The auras that Conflagrate, Swiftmend and Envenom need, with the AuraState each one gives. */
    public final Map<Integer, Integer> statesByAura = new HashMap<>();

    /** What each shield took of the last damage. */
    public final Map<Integer, Integer> soaked = new HashMap<>();

    /** What heals were worth, so that the combat log can show overhealing. */
    public final HealsTaken heals = new HealsTaken();

    public boolean hasAuraState(int state) {
        return (getInt(UpdateFields.UNIT_FIELD_AURASTATE) & (1 << (state - 1))) != 0;
    }

    /** Unit::Update: under 20% (Execute, Hammer of Wrath) and under 35%. A corpse has neither. */
    private void refreshHealthAuraStates() {
        int hp = health();
        int bits = getInt(UpdateFields.UNIT_FIELD_AURASTATE);
        int low20 = 1 << (AURA_STATE_HEALTHLESS_20_PERCENT - 1);
        int low35 = 1 << (AURA_STATE_HEALTHLESS_35_PERCENT - 1);
        bits = hp > 0 && hp < maxHealth() * 0.20f ? bits | low20 : bits & ~low20;
        bits = hp > 0 && hp < maxHealth() * 0.35f ? bits | low35 : bits & ~low35;
        setInt(UpdateFields.UNIT_FIELD_AURASTATE, bits);
    }

    private final List<Player> comboHolders = new ArrayList<>();

    void addComboHolder(Player player) {
        if (player != null && !comboHolders.contains(player)) {
            comboHolders.add(player);
        }
    }

    void removeComboHolder(Player player) {
        comboHolders.remove(player);
    }

    /** CMaNGOS Unit::ClearComboPointHolders — death drops every rogue's points on this unit. */
    private void dropComboHolders() {
        if (comboHolders.isEmpty()) {
            return;
        }
        List<Player> held = new ArrayList<>(comboHolders);
        comboHolders.clear();
        for (Player player : held) {
            player.clearComboPoints();
        }
    }

    public int power() {
        return getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    public int maxPower() {
        return getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
    }

    public void setPower(int v) {
        setInt(UpdateFields.UNIT_FIELD_POWER1, Math.max(0, Math.min(v, maxPower() == 0 ? v : maxPower())));
    }

    public boolean alive() {
        return health() > 0;
    }

    /**
     * CMaNGOS Unit::SetStandState → RemoveAurasWithInterruptFlags(STANDING_CANCELS) when leaving
     * a seated state. Wired by WorldSession to SpellEngine.
     */
    public java.util.function.Consumer<Unit> leaveSeatedAuras;

    public void sit() {
        setStandState(UNIT_STAND_STATE_SIT);
    }

    public void stand() {
        setStandState(UNIT_STAND_STATE_STAND);
    }

    public boolean isStanding() {
        return standState() == UNIT_STAND_STATE_STAND;
    }

    /** CMaNGOS Unit::IsSitState — sit / chair (v1: UNIT_STAND_STATE_SIT). */
    public boolean isSitState() {
        return standState() == UNIT_STAND_STATE_SIT;
    }

    /** CMaNGOS Unit::IsSeatedState — anything but stand or sleep. */
    public boolean isSeatedState() {
        int s = standState();
        return s != UNIT_STAND_STATE_SLEEP && s != UNIT_STAND_STATE_STAND;
    }

    public int standState() {
        return getInt(UpdateFields.UNIT_FIELD_BYTES_1) & 0xFF;
    }

    /**
     * Client-requested anim (CMSG_STANDSTATECHANGE). The client already played it, so
     * CMaNGOS SetStandState(state, acknowledge=true) does not echo SMSG_STANDSTATE_UPDATE.
     */
    public void applyStandState(int state) {
        setStandState(state, true);
    }

    private void setStandState(int state) {
        setStandState(state, false);
    }

    private void setStandState(int state, boolean acknowledge) {
        int next = state & 0xFF;
        if (standState() == next) {
            return;
        }
        int bytes = getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        setInt(UpdateFields.UNIT_FIELD_BYTES_1, (bytes & ~0xFF) | next);
        if (!isSeatedState() && leaveSeatedAuras != null) {
            leaveSeatedAuras.accept(this);
        }
        if (!acknowledge && this instanceof Player player && player.session != null) {
            WowBuffer stand = new WowBuffer(1);
            stand.putU8(next);
            player.session.send(Opcodes.SMSG_STANDSTATE_UPDATE, stand.array());
        }
    }

    /** UNIT_FIELD_BYTES_1 byte 3 (UNIT_BYTES_1_OFFSET_MISC_FLAGS). */
    public void setBytes1MiscFlags(int flags) {
        int bytes = getInt(UpdateFields.UNIT_FIELD_BYTES_1);
        setInt(UpdateFields.UNIT_FIELD_BYTES_1, (bytes & 0x00FFFFFF) | ((flags & 0xFF) << 24));
    }

    /** UNIT_FIELD_BYTES_2 byte 3 — CMaNGOS SetShapeshiftForm. */
    public int shapeshiftForm() {
        return (getInt(UpdateFields.UNIT_FIELD_BYTES_2) >>> 24) & 0xFF;
    }

    public void setShapeshiftForm(int form) {
        int bytes = getInt(UpdateFields.UNIT_FIELD_BYTES_2);
        setInt(UpdateFields.UNIT_FIELD_BYTES_2, (bytes & 0x00FFFFFF) | ((form & 0xFF) << 24));
    }

    public boolean hasAura(int spellId) {
        for (Aura a : auras) {
            if (a.spellId() == spellId) {
                return true;
            }
        }
        return false;
    }

    /** Blows that the aura which ends at {@code expireAtMs} still lasts. */
    public record Charges(long expireAtMs, int count) {
    }

    /** By spell id, for auras that lost a charge. */
    public final java.util.Map<Integer, Charges> charges = new java.util.HashMap<>();
    /** Who carries the Polymorph, Fear or Hunter's Mark of this unit, by spell id. */
    public final java.util.Map<Integer, Unit> oneTarget = new java.util.HashMap<>();
    /** A charge went, and the icons that others and the player see do not say so yet. */
    public boolean chargesStale;
    /** When the hidden cooldown of a proc ends, by the spell of its aura or item. */
    public final java.util.Map<Integer, Long> procReadyAt = new java.util.HashMap<>();

    public record Aura(int spellId, int durationMs, int stacks, int mechanic, long expireAtMs,
                       int amplitudeMs, long nextTickAtMs, long casterGuid) {
        public Aura(int spellId, int durationMs, int stacks) {
            this(spellId, durationMs, stacks, 0, 0, 0, 0, 0);
        }

        public Aura(int spellId, int durationMs, int stacks, int mechanic) {
            this(spellId, durationMs, stacks, mechanic, 0, 0, 0, 0);
        }

        public Aura(int spellId, int durationMs, int stacks, int mechanic, long expireAtMs) {
            this(spellId, durationMs, stacks, mechanic, expireAtMs, 0, 0, 0);
        }

        public Aura withNextTick(long nextTickAtMs) {
            return new Aura(spellId, durationMs, stacks, mechanic, expireAtMs, amplitudeMs, nextTickAtMs, casterGuid);
        }
    }
}
