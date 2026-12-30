package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Codes;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.effects.EffectHandler;
import org.tbc.world.spell.effects.EffectTable;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntSupplier;

/**
 * The course of a cast: checks whether it may start, shows the cast bar, and lets every effect land on its target.
 * Also knows every {@code SpellInfo}. The rules live in classes of their own around it, which {@link SpellRules} and
 * {@link SpellWiring} hold. SMSG_CAST_RESULT with 0xFF, a cast without a problem, is never
 * sent.
 *
 * <p>Changes when: the course of a cast changes. What an effect does is in {@code spell/effects}; how an aura comes and
 * goes is in {@link AuraLanding}, {@link PeriodicAuraTicks} and {@link AuraRemoval}. A rule for some spells belongs in a
 * class of its own.
 * <p>Works with: {@link SpellCastBar} and {@link SpellCastFinish} (the rest of the course), {@link EffectTable} (who
 * carries out an effect), {@link SpellRules} (all the rules around it), {@link SpellTemplateLoader} (fills it).
 */
public final class SpellEngine {
    private static final Logger log = LoggerFactory.getLogger(SpellEngine.class);

    public static final int SPELL_FAILED_BAD_TARGETS = 0x0B;
    public static final int SPELL_FAILED_NOT_KNOWN = 0x3B;
    public static final int SPELL_FAILED_NOT_READY = 0x3F;
    public static final int SPELL_FAILED_NO_POWER = 0x50;
    public static final int SPELL_FAILED_OUT_OF_RANGE = 0x5C;
    /** SpellDefines.h SPELL_FAILED_REQUIRES_SPELL_FOCUS — extra: RequiredSpellFocus u32. */
    public static final int SPELL_FAILED_REQUIRES_SPELL_FOCUS = 0x61;
    /** SpellDefines.h SPELL_FAILED_REAGENTS — extra: missing item id u32. */
    public static final int SPELL_FAILED_REAGENTS = 0x5F;
    public static final int SPELL_FAILED_ERROR = 0x1E;
    /** Holy Light rank 1. TBC: 35 mana, 2.5 s, heal 42–51, 40 yd. */
    public static final int HOLY_LIGHT = 635;
    /** Seal of Righteousness rank 1. TBC stock 30 s; lab DurationIndex 30 → 30 min dummy aura. */
    public static final int SEAL_OF_RIGHTEOUSNESS = 20154;
    public static final int SPELL_CAST_OK = 0xFF;
    public static final int EFFECT_INSTAKILL = 1;
    public static final int EFFECT_SCHOOL_DAMAGE = 2;
    public static final int EFFECT_TELEPORT_UNITS = 5;
    public static final int EFFECT_TELEPORT_UNITS_FACE_CASTER = 43;
    public static final int EFFECT_POWER_DRAIN = 8;
    public static final int EFFECT_HEALTH_LEECH = 9;
    public static final int EFFECT_HEAL = 10;
    public static final int EFFECT_BIND = 11;
    public static final int EFFECT_QUEST_COMPLETE = 16;
    public static final int EFFECT_WEAPON_DAMAGE_NOSCHOOL = 17;
    public static final int EFFECT_WEAPON_PERCENT_DAMAGE = 31;
    public static final int EFFECT_TRIGGER_MISSILE = 32;
    public static final int EFFECT_NORMALIZED_WEAPON_DMG = 121;
    public static final int EFFECT_DISTRACT = 69;
    public static final int EFFECT_SKINNING = 95;
    public static final int EFFECT_SKIN_PLAYER_CORPSE = 116;
    public static final int EFFECT_TELEPORT_GRAVEYARD = 120;
    public static final int EFFECT_CHARGE = 96;
    public static final int EFFECT_CHARGE_DEST = 149;
    public static final int EFFECT_PARRY = 22;
    public static final int EFFECT_BLOCK = 23;
    public static final int EFFECT_SPAWN = 46;
    public static final int EFFECT_PROFICIENCY = 60;
    public static final int EFFECT_SEND_EVENT = 61;
    public static final int EFFECT_RESURRECT = 18;
    public static final int EFFECT_RESURRECT_NEW = 113;
    public static final int EFFECT_SPIRIT_HEAL = 117;
    public static final int EFFECT_HEAL_MAX_HEALTH = 67;
    public static final int EFFECT_APPLY_AURA = 6;
    public static final int EFFECT_PERSISTENT_AREA_AURA = 27;
    public static final int EFFECT_APPLY_AREA_AURA_PARTY = 35;
    public static final int EFFECT_APPLY_AREA_AURA_PET = 119;
    public static final int EFFECT_APPLY_AREA_AURA_FRIEND = 128;
    public static final int EFFECT_APPLY_AREA_AURA_ENEMY = 129;
    public static final int EFFECT_APPLY_AREA_AURA_OWNER = 143;
    public static final int EFFECT_REDIRECT_THREAT = 130;
    public static final int EFFECT_LANGUAGE = 39;
    public static final int EFFECT_DODGE = 20;
    public static final int EFFECT_TRADE_SKILL = 47;
    public static final int EFFECT_SKILL = 118;
    public static final int EFFECT_WEAPON = 25;
    public static final int EFFECT_DEFENSE = 26;
    public static final int EFFECT_EVADE = 21;
    public static final int EFFECT_CALL_PET = 135;
    public static final int EFFECT_PULL = 70;
    public static final int EFFECT_SPELL_DEFENSE = 37;
    public static final int EFFECT_BIND_SIGHT = 82;
    public static final int EFFECT_STEALTH = 48;
    public static final int EFFECT_DETECT = 49;
    public static final int EFFECT_CREATE_HOUSE = 81;
    public static final int EFFECT_ENVIRONMENTAL_DAMAGE = 7;
    public static final int EFFECT_WEAPON_DAMAGE = 58;
    public static final int EFFECT_ENERGIZE = 30;
    public static final int EFFECT_ADD_HONOR = 45;
    public static final int EFFECT_LEARN_SPELL = 36;
    public static final int EFFECT_TAME_CREATURE = 55;
    public static final int EFFECT_SUMMON_PET = 56;
    public static final int EFFECT_LEARN_PET_SPELL = 57;
    public static final int EFFECT_DISPEL = 38;
    public static final int EFFECT_DISPEL_MECHANIC = 108;
    public static final int EFFECT_SUMMON_DEAD_PET = 109;
    public static final int EFFECT_SEND_TAXI = 123;
    public static final int EFFECT_PULL_TOWARDS = 124;
    public static final int EFFECT_PULL_TOWARDS_DEST = 145;
    public static final int EFFECT_STEAL_BENEFICIAL_BUFF = 126;
    public static final int EFFECT_PROSPECTING = 127;
    public static final int EFFECT_LEAP = 29;
    public static final int EFFECT_LEAP_BACK = 138;
    public static final int EFFECT_KILL_CREDIT_GROUP = 134;
    public static final int EFFECT_PLAY_SOUND = 131;
    public static final int EFFECT_PLAY_MUSIC = 132;
    public static final int EFFECT_UNLEARN_SPECIALIZATION = 133;
    public static final int EFFECT_ADD_EXTRA_ATTACKS = 19;
    public static final int EFFECT_CREATE_ITEM = 24;
    public static final int EFFECT_DUAL_WIELD = 40;
    public static final int EFFECT_SKILL_STEP = 44;
    public static final int EFFECT_OPEN_LOCK = 33;
    public static final int EFFECT_SUMMON_CHANGE_ITEM = 34;
    public static final int EFFECT_OPEN_LOCK_ITEM = 59;
    public static final int EFFECT_ENCHANT_ITEM = 53;
    public static final int EFFECT_ENCHANT_ITEM_TEMPORARY = 54;
    public static final int EFFECT_ENCHANT_HELD_ITEM = 92;
    public static final int EFFECT_CREATE_PET = 153;
    public static final int EFFECT_TRIGGER_SPELL = 64;
    public static final int EFFECT_TRIGGER_SPELL_2 = 151;
    public static final int EFFECT_SUMMON_RAF_FRIEND = 152;
    public static final int EFFECT_FORCE_CAST = 140;
    public static final int EFFECT_FORCE_CAST_WITH_VALUE = 141;
    public static final int EFFECT_TRIGGER_SPELL_WITH_VALUE = 142;
    public static final int EFFECT_POWER_BURN = 62;
    public static final int EFFECT_THREAT = 63;
    public static final int EFFECT_INTERRUPT_CAST = 68;
    public static final int EFFECT_PICKPOCKET = 71;
    public static final int EFFECT_ADD_FARSIGHT = 72;
    public static final int EFFECT_HEAL_MECHANICAL = 75;
    public static final int EFFECT_ADD_COMBO_POINTS = 80;
    public static final int EFFECT_SANCTUARY = 79;
    public static final int EFFECT_DUEL = 83;
    public static final int EFFECT_STUCK = 84;
    public static final int EFFECT_SUMMON_PLAYER = 85;
    public static final int EFFECT_ACTIVATE_OBJECT = 86;
    /** CMaNGOS MAX_PLAYER_SUMMON_DELAY (2*MINUTE) in milliseconds. */
    public static final int MAX_PLAYER_SUMMON_DELAY_MS = 120_000;
    public static final int EFFECT_INEBRIATE = 100;
    public static final int EFFECT_DISENCHANT = 99;
    public static final int EFFECT_FEED_PET = 101;
    public static final int EFFECT_DISMISS_PET = 102;
    public static final int EFFECT_REPUTATION = 103;
    public static final int EFFECT_SUMMON_OBJECT_SLOT1 = 104;
    public static final int EFFECT_SUMMON_OBJECT_SLOT2 = 105;
    public static final int EFFECT_KNOCK_BACK = 98;
    public static final int EFFECT_KNOCKBACK_FROM_POSITION = 144;
    public static final int EFFECT_DESTROY_ALL_TOTEMS = 110;
    public static final int EFFECT_DURABILITY_DAMAGE = 111;
    public static final int EFFECT_DURABILITY_DAMAGE_PCT = 115;
    public static final int EFFECT_ATTACK_ME = 114;
    public static final int EFFECT_MODIFY_THREAT_PERCENT = 125;
    public static final int EFFECT_HEAL_PCT = 136;
    public static final int EFFECT_ENERGIZE_PCT = 137;
    public static final int EFFECT_QUEST_FAIL = 147;
    public static final int EFFECT_DUMMY = 3;
    public static final int EFFECT_TRANS_DOOR = 50;
    public static final int EFFECT_SUMMON = 28;
    public static final int EFFECT_SUMMON_OBJECT_WILD = 76;
    public static final int EFFECT_SCRIPT = 77;
    public static final int EFFECT_SELF_RESURRECT = 94;
    public static final int CAST_FLAG_UNKNOWN2 = 0x2;
    public static final int CAST_FLAG_UNKNOWN9 = 0x100;
    public static final int FIREBALL = 133;
    /** Frost Nova rank 1: Spell.dbc RecoveryTime 25000, StartRecoveryTime 1500. */
    public static final int FROST_NOVA = 122;
    /** Spell.dbc 339 Entangling Roots — SPELL_AURA_MOD_ROOT. */
    public static final int ENTANGLING_ROOTS = 339;
    /** Hammer of Justice — Spell.dbc 853; EFFECT_APPLY_AURA + SPELL_AURA_MOD_STUN. */
    public static final int HAMMER_OF_JUSTICE = 853;
    /** Cheap Shot — Spell.dbc 1833; EFFECT_APPLY_AURA + SPELL_AURA_MOD_STUN (stack with HoJ). */
    public static final int CHEAP_SHOT = 1833;
    /** Counterspell — Spell.dbc 2139; EFFECT_APPLY_AURA + SPELL_AURA_MOD_SILENCE. */
    public static final int COUNTERSPELL = 2139;
    /** Pacify — Spell.dbc 10730; EFFECT_APPLY_AURA + SPELL_AURA_MOD_PACIFY. */
    public static final int SPELL_PACIFY = 10730;
    /** Frostbolt rank 1 — Spell.dbc 116; effect0 APPLY_AURA MOD_DECREASE_SPEED −40%. */
    public static final int FROSTBOLT = 116;
    /** Sprint — Spell.dbc 2983; APPLY_AURA MOD_INCREASE_SPEED +50%. */
    public static final int SPRINT = 2983;
    /** Pet Hardiness — Spell.dbc 6280; APPLY_AURA MOD_INCREASE_HEALTH +20. */
    public static final int PET_HARDINESS = 6280;
    /** Vigor — Spell.dbc 14983; APPLY_AURA MOD_INCREASE_ENERGY +10 (POWER_ENERGY). */
    public static final int VIGOR = 14983;
    /** The Black Sleep — Spell.dbc 17446; APPLY_AURA MOD_PACIFY_SILENCE. */
    public static final int THE_BLACK_SLEEP = 17446;
    /** Fear — Spell.dbc 5782; APPLY_AURA MOD_FEAR. */
    public static final int SPELL_FEAR = 5782;
    /** Polymorph — Spell.dbc 118; APPLY_AURA MOD_CONFUSE. */
    public static final int SPELL_POLYMORPH = 118;
    /** Disarm — Spell.dbc 676; APPLY_AURA MOD_DISARM. */
    public static final int SPELL_DISARM = 676;
    /** Stealth — Spell.dbc 1784 effect1 MOD_STEALTH (effect0 is shapeshift FORM_STEALTH). */
    public static final int SPELL_STEALTH = 1784;
    /** SpellDefines.h AuraInterruptFlags — removed by any damage. */
    public static final int AURA_INTERRUPT_FLAG_DAMAGE = 0x00000002;
    /** SpellDefines.h — removed by melee attack (AttackerStateUpdate). */
    public static final int AURA_INTERRUPT_FLAG_ATTACKING = 0x00001000;
    /** SpellDefines.h — removed by standing up (food/drink/sleep). */
    public static final int AURA_INTERRUPT_FLAG_STANDING_CANCELS = 0x00040000;
    /** spell_template.AuraInterruptFlags for Stealth 1784 (includes DAMAGE|ATTACKING). */
    public static final int STEALTH_AURA_INTERRUPT_FLAGS = 15366;
    /** Invisibility — Spell.dbc 11392; APPLY_AURA MOD_INVISIBILITY. */
    public static final int SPELL_INVISIBILITY = 11392;
    /** Spirit of Runn Tum — Spell.dbc 22735; APPLY_AURA MOD_SCALE +300%. */
    public static final int SPIRIT_OF_RUNN_TUM = 22735;
    /** Water Walking — Spell.dbc 546; APPLY_AURA WATER_WALK. */
    public static final int WATER_WALKING = 546;
    /** Slow Fall — Spell.dbc 130; APPLY_AURA FEATHER_FALL. */
    public static final int SLOW_FALL = 130;
    /** Hover — Spell.dbc 11010; APPLY_AURA HOVER. */
    public static final int SPELL_HOVER = 11010;
    /** Swim Speed — Spell.dbc 7840; APPLY_AURA MOD_INCREASE_SWIM_SPEED +100%. */
    public static final int SWIM_SPEED = 7840;
    /** Find Minerals — Spell.dbc 2580; APPLY_AURA TRACK_RESOURCES misc 3. */
    public static final int FIND_MINERALS = 2580;
    /** Track Beasts — Spell.dbc 1494; APPLY_AURA TRACK_CREATURES misc 1. */
    public static final int TRACK_BEASTS = 1494;
    /** Icy Veins — Spell.dbc 12472; APPLY_AURA MOD_CASTING_SPEED_NOT_STACK +20%. */
    public static final int ICY_VEINS = 12472;
    /** Unending Breath — Spell.dbc 5697; APPLY_AURA WATER_BREATHING. */
    public static final int UNENDING_BREATH = 5697;
    /** Blade Flurry — Spell.dbc 13877; APPLY_AURA MOD_MELEE_HASTE +20%. */
    public static final int BLADE_FLURRY = 13877;
    /** Rapid Fire — Spell.dbc 3045; APPLY_AURA MOD_RANGED_HASTE +40%. */
    public static final int RAPID_FIRE = 3045;
    /** Battle Shout rank 7 — Spell.dbc 2048; APPLY_AURA MOD_ATTACK_POWER +305. */
    public static final int BATTLE_SHOUT = 2048;
    /** Attack Power Ranged 60 — Spell.dbc 21013; APPLY_AURA MOD_RANGED_ATTACK_POWER +60. */
    public static final int ATTACK_POWER_RANGED_60 = 21013;
    /** Ghost — Spell.dbc 9036; APPLY_AURA GHOST (pure; death path uses 8326 multi-effect). */
    public static final int SPELL_GHOST = 9036;
    /** Safe Fall — Spell.dbc 1860; APPLY_AURA SAFE_FALL +17 yards. */
    public static final int SAFE_FALL = 1860;
    /** Feign Death — Spell.dbc 5384; APPLY_AURA FEIGN_DEATH. */
    public static final int FEIGN_DEATH = 5384;
    /** Permanent Feign Death — Spell.dbc 29266; corpse NPCs (Slain Outrunner, etc.). */
    public static final int PERMANENT_FEIGN_DEATH = 29266;
    /** Sayge's Dark Fortune of Strength — Spell.dbc 23735; MOD_PERCENT_STAT +10% strength. */
    public static final int SAYGES_STRENGTH = 23735;
    /** Recklessness — Spell.dbc 1719 Effect 1; MOD_CRIT_PERCENT +100% (EquippedItemClass −1). */
    public static final int RECKLESSNESS = 1719;
    /** Evasion — Spell.dbc 5277; MOD_DODGE_PERCENT +50%. */
    public static final int EVASION = 5277;
    /** Nimble Reflexes — Spell.dbc 3238; MOD_PARRY_PERCENT +50%. */
    public static final int NIMBLE_REFLEXES = 3238;
    /** Shield Block — Spell.dbc 2565; MOD_BLOCK_PERCENT +75%. */
    public static final int SHIELD_BLOCK = 2565;
    /** Spell.dbc 6562 Heroic Presence — SPELL_AURA_MOD_HIT_CHANCE +1% (EffectBasePoints 0 + 1). */
    public static final int HEROIC_PRESENCE = 6562;
    /** Spell.dbc 28878 Inspiring Presence — SPELL_AURA_MOD_SPELL_HIT_CHANCE +1% (EffectBasePoints 0 + 1). */
    public static final int INSPIRING_PRESENCE = 28878;
    /** Spell.dbc 24907 Moonkin Aura — SPELL_AURA_MOD_SPELL_CRIT_CHANCE +5% (EffectBasePoints 4 + 1). */
    public static final int MOONKIN_AURA = 24907;
    /** Spell.dbc 1130 Hunter's Mark — SPELL_AURA_MOD_STALKED. */
    public static final int HUNTERS_MARK = 1130;
    /** Spell.dbc 5923 Holy Power rank 1 — SPELL_AURA_MOD_SPELL_CRIT_CHANCE_SCHOOL +1% holy. */
    public static final int HOLY_POWER = 5923;
    /** Spell.dbc 12292 Death Wish — SPELL_AURA_MOD_DAMAGE_PERCENT_DONE +20% physical. */
    public static final int DEATH_WISH = 12292;
    /** Spell.dbc 11068 Frost Focus — SPELL_AURA_MOD_POWER_COST_SCHOOL −1 frost mana. */
    public static final int FROST_FOCUS = 11068;
    /** Spell.dbc 30422 Nether Portal - Serenity effect1 — MOD_POWER_COST_SCHOOL_PCT. */
    public static final int NETHER_PORTAL_SERENITY = 30422;
    /** Spell.dbc RecoveryTime for Frost Nova 122. */
    public static final int FROST_NOVA_RECOVERY_MS = 25_000;
    /** Frost Armor rank 1. Spell.dbc mana 60, DurationIndex 30 → 1_800_000 ms, aura 22. */
    public static final int FROST_ARMOR = 168;
    public static final int FROST_ARMOR_DURATION_MS = 1_800_000;
    /** Power Word: Fortitude Rank 1 — Spell.dbc 1243, +3 stamina, 30 min. */
    public static final int POWER_WORD_FORTITUDE = 1243;
    /** Devotion Aura — Spell.dbc 465; APPLY_AREA_AURA_PARTY + MOD_RESISTANCE, permanent. */
    public static final int DEVOTION_AURA = 465;
    public static final int SPELL_AURA_MOD_RESISTANCE = 22;
    /** SpellAuraNames SPELL_AURA_DUMMY — Seal of Righteousness rank 1. */
    public static final int SPELL_AURA_DUMMY = 4;
    /** SpellAuraDefines.h SPELL_AURA_PROC_TRIGGER_SPELL. */
    public static final int SPELL_AURA_PROC_TRIGGER_SPELL = 42;
    /** SpellMgr.h PROC_FLAG_DEAL_MELEE_SWING — successful melee auto attack. */
    public static final int PROC_FLAG_DEAL_MELEE_SWING = 0x4;
    /** SharedDefines.h SPELL_ID_PASSIVE_BATTLE_STANCE. Effect APPLY_AURA, aura 36, misc FORM_BATTLESTANCE 17. */
    public static final int SPELL_BATTLE_STANCE = 2457;
    /** Beg — Spell.dbc 7267; DuelHandler forfeit CastSpell TRIGGERED. */
    public static final int SPELL_BEG = 7267;
    public static final int HEROIC_STRIKE = 78;
    /** ItemPrototype.h INVTYPE_2HWEAPON — Seal of Righteousness 2H formula branch. */
    public static final int INVTYPE_2HWEAPON = 17;
    /** ON_NEXT_SWING starter ranks: HS / Cleave / Raptor Strike / Maul. */
    public static final int CLASS_WARRIOR = 1;
    /** Spell.dbc EffectAmplitude1 for Unstable Affliction rank 1. */
    public static final int UA_AMPLITUDE_MS = 3000;
    /** Hearthstone. Spell.dbc CastingTimeIndex 7 → SpellCastTimes.dbc 10000 ms, StartRecoveryTime 1500. */
    public static final int HEARTHSTONE = 8690;
    public static final int HEARTHSTONE_CAST_MS = 10_000;
    /** Food — Spell.dbc 433 APPLY_AURA MOD_REGEN +17 / 5 s. DurationIndex 85 → 18 s (61.2 health). */
    public static final int SPELL_FOOD = 433;
    public static final int FOOD_DURATION_MS = 18_000;
    public static final int FOOD_AMPLITUDE_MS = 5_000;
    /** Drink — Spell.dbc 430 APPLY_AURA MOD_POWER_REGEN (Refreshing Spring Water). */
    public static final int SPELL_DRINK = 430;
    public static final int DRINK_AMPLITUDE_MS = 2_000;
    /** Drain Life rank 1. Spell.dbc AttributesEx SPELL_ATTR_EX_IS_CHANNELED, DurationIndex 28 → 5000 ms. */
    public static final int DRAIN_LIFE = 689;
    public static final int DRAIN_LIFE_DURATION_MS = 5000;
    public static final int LOGINEFFECT = 836;
    public static final int SPELL_MISS_MISS = 1;
    public static final int SPELL_MISS_RESIST = 2;
    public static final int SPELL_MISS_IMMUNE = 7;

    public record SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange,
                            int misc, int equippedItemClass, int castTimeMs, int gcdMs, int recoveryMs, int durationMs,
                            int amplitudeMs, int powerType, int miscB, int costPercent,
                            float bonusCoefficient, float attackPowerCoefficient, int maxLevel, int spellLevel) {
        public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange,
                         int misc, int equippedItemClass) {
            this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                    0, 0, 0, 0, 0, 0, 0, 0, 0f, 0f, 0, 0);
        }

        public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange, int misc) {
            this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, 0);
        }

        public SpellInfo(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float maxRange) {
            this(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, 0);
        }

        /** Spell.dbc CastingTimeIndex → SpellCastTimes.dbc base (ms). */
        public SpellInfo withCastTime(int ms) { return copy(ms, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB); }

        /** Spell.dbc StartRecoveryTime (StartRecoveryCategory 133). */
        public SpellInfo withGcd(int ms) { return copy(castTimeMs, ms, recoveryMs, durationMs, amplitudeMs, powerType, miscB); }

        /** Spell.dbc RecoveryTime (ms). Applied at Spell::cast, not at prepare. */
        public SpellInfo withRecovery(int ms) { return copy(castTimeMs, gcdMs, ms, durationMs, amplitudeMs, powerType, miscB); }

        /** Spell.dbc DurationIndex → SpellDuration.dbc (ms). */
        public SpellInfo withDuration(int ms) { return copy(castTimeMs, gcdMs, recoveryMs, ms, amplitudeMs, powerType, miscB); }

        /** Spell.dbc EffectAmplitude (ms) for periodic auras. */
        public SpellInfo withAmplitude(int ms) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, ms, powerType, miscB); }

        /** Spell.dbc powerType (0 mana, 1 rage, 3 energy). */
        public SpellInfo withPowerType(int pt) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, pt, miscB); }

        /** Spell.dbc EffectMiscValueB (e.g. stat index for aura 174/182). */
        public SpellInfo withMiscB(int b) { return copy(castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, b); }

        /** CMaNGOS spell_template effect coefficients and down-ranking levels. */
        public SpellInfo withBonusScaling(float coefficient, float apCoefficient, int maximumLevel, int requiredSpellLevel) {
            return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                    castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB, costPercent,
                    coefficient, apCoefficient, maximumLevel, requiredSpellLevel);
        }

        /** Spell.dbc ManaCostPercentage: a part of the base mana or health, on top of {@code mana}. */
        public SpellInfo withCostPercent(int percent) {
            return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                    castTimeMs, gcdMs, recoveryMs, durationMs, amplitudeMs, powerType, miscB, percent, bonusCoefficient, attackPowerCoefficient, maxLevel, spellLevel);
        }

        private SpellInfo copy(int cast, int gcd, int recovery, int duration, int amplitude, int power, int otherMisc) {
            return new SpellInfo(id, effect, aura, school, mana, minDmg, maxDmg, maxRange, misc, equippedItemClass,
                    cast, gcd, recovery, duration, amplitude, power, otherMisc, costPercent, bonusCoefficient, attackPowerCoefficient, maxLevel, spellLevel);
        }
    }

    public static final int SPELL_FAILED_INTERRUPTED = 0x25;

    final SpellCastBar castBar = new SpellCastBar();
    /** Unit::m_currentSpells[CURRENT_AUTOREPEAT_SPELL] — guid of a caster with an armed auto-repeat. */
    private final Set<Long> autoRepeat = new HashSet<>();
    /** Fireball 133 / Lesser Heal 2050 rank 1: CastingTimeIndex 16 = 1500 ms. */
    static final int CAST_TIME_INDEX_16_MS = 1500;

    private final Map<Integer, SpellInfo> spells = new HashMap<>();
    /** Spell.dbc AuraInterruptFlags by spell id (CMaNGOS RemoveAurasWithInterruptFlags). */
    final Map<Integer, Integer> auraInterruptFlags = new HashMap<>();
    /** Spell.dbc RequiresSpellFocus (SpellFocusObject.dbc); 0 = none. */
    private final Map<Integer, Integer> requiresSpellFocus = new HashMap<>();
    final SpellReagents reagents = new SpellReagents();
    /** Navmesh for {@link ChargeMove}; the world sets it. */
    public java.util.function.Supplier<org.tbc.world.ai.PathFinder> chargePaths = () -> null;
    public final DoubleSupplier missRoll; // magic miss + PeriodicDummyTick chances
    private final AuraEngine auras = new AuraEngine();
    /** What each effect does when it lands. */
    private static final EffectTable EFFECTS = EffectTable.standard();
    /** Wire sink while {@link #finishCast} runs effects (dispel VALUES). Null outside cast. */
    BiConsumer<Integer, byte[]> effectSend;
    /** Map for the active cast finish — TRANS_DOOR / summons place GOs here. */
    GameMap effectMap;
    CastWire scriptWire; // packets of DummySpells, sent after SPELL_GO
    /** Last school/weapon absorb (CalculateAbsorbAndResist); reset in finishCast. */
    int lastAbsorb;
    /** True when this cast's STANDING_CANCELS aura moved the target from stand to sit. */
    boolean satFromStandingCancel;
    /** World-wired collaborators (visibility updater, skill bands, item templates, skill rolls). */
    private final SpellWiring wiring;

    public SpellEngine() {
        this(() -> ThreadLocalRandom.current().nextDouble());
    }

    public SpellEngine(DoubleSupplier missRoll) {
        this(missRoll, SpellWiring.defaults());
    }

    public SpellEngine(SpellWiring wiring) {
        this(() -> ThreadLocalRandom.current().nextDouble(), wiring);
    }

    public SpellEngine(DoubleSupplier missRoll, SpellWiring wiring) {
        this.missRoll = missRoll;
        this.wiring = wiring;
        SpellBuiltinSeed.catalog(spells, auraInterruptFlags, requiresSpellFocus, reagents, combo, extraEffects);
        HunterTame.seed(this);
        if (wiring.objectMgr() != null) {
            wiring.objectMgr().readEquipSpellsWith(this);
        }
    }

    /** SpellFocusObject.dbc id required to cast, or 0. */
    public int requiresSpellFocus(int spellId) {
        return requiresSpellFocus.getOrDefault(spellId, 0);
    }

    /** Consume spell reagents (CMaNGOS TakeReagents); optional sink updates the 8606 bag. */
    public void takeReagents(Player player, int spellId) {
        takeReagents(player, spellId, null);
    }

    /** Spell.dbc Reagent / ReagentCount of a spell that is not in the loaded spell_template. */
    public void putReagent(int spellId, int itemId, int count) { reagents.put(spellId, itemId, count); }
    public void putScaling(int spell, float share, int spellLevel) { spells.computeIfPresent(spell, (id, sp) -> sp.withBonusScaling(share, 0f, 0, spellLevel)); }
    public void putCostPercent(int spell, int pct) { spells.computeIfPresent(spell, (id, sp) -> sp.withCostPercent(pct)); }

    /** The item that {@code player} lacks for the spell, or 0. */
    public int missingReagent(Player player, int spellId) {
        return reagents.missing(player, spellId);
    }

    public void takeReagents(Player player, int spellId, BiConsumer<Integer, byte[]> send) {
        reagents.take(player, spellId, send);
    }

    public static SpellEngine alwaysHit() {
        return alwaysHit(SpellWiring.defaults());
    }

    /** Deterministic engine: every miss roll hits and every skill roll succeeds. */
    public static SpellEngine alwaysHit(SpellWiring wiring) {
        return new SpellEngine(() -> 1.0, wiring.alwaysSucceedSkillRolls());
    }

    public org.tbc.world.content.ObjectMgr objectMgr() { return wiring.objectMgr(); }

    public SpellInfo info(int id) {
        return spells.get(id);
    }

    /** EffectTriggerSpell id for {@code spellId}, or 0 when unset (PROC / PERIODIC_TRIGGER). */
    public int triggerSpellId(int spellId) {
        return triggerSpells.getOrDefault(spellId, 0);
    }

    /** SpellMgr procFlags bitmask for {@code spellId}, or 0 when unset. */
    int procFlags(int spellId) {
        return procFlags.getOrDefault(spellId, 0);
    }

    private final Map<Integer, List<SpellInfo>> extraEffects = new HashMap<>();
    final ComboPoints combo = new ComboPoints();
    /** Spell.dbc Category / CategoryRecoveryTime (spell_template) for shared cooldowns. */
    public final SpellCategories categories = new SpellCategories();
    public final SpellRules rules = new SpellRules();
    private final Map<Integer, Integer> procFlags = new HashMap<>();
    private final Map<Integer, Integer> triggerSpells = new HashMap<>();

    /**
     * One spell_template row. Replaces a hand-seeded id. Effects 2 and 3 apply after effect 1
     * when their effect id is not 0.
     * <p>
     * Food ({@link AuraEngine#SPELL_AURA_MOD_REGEN}): EffectAmplitude 0 → 5000 ms (HandleModRegen).
     * Drink ({@link AuraEngine#SPELL_AURA_MOD_POWER_REGEN} amount 0 + PERIODIC_DUMMY): copy dummy
     * amount onto the primary (spell_scripts {@code Drink} OnApply).
     */
    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell, 0, 0, 0, 0, 0, 0, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell,
                misc1, misc2, misc3, 0, 0, 0, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                            int amp1, int amp2, int amp3) {
        putTemplate(id, effect, aura, school, mana, minDmg, maxDmg, range, castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3, procFlag, triggerSpell,
                misc1, misc2, misc3, amp1, amp2, amp3, -1);
    }

    public void putTemplate(int id, int effect, int aura, int school, int mana, int minDmg, int maxDmg, float range,
                            int castMs, int gcdMs, int recoveryMs, int durationMs,
                            int effect2, int aura2, int min2, int max2,
                            int effect3, int aura3, int min3, int max3,
                            int procFlag, int triggerSpell, int misc1, int misc2, int misc3,
                            int amp1, int amp2, int amp3, int powerType) {
        SpellTemplatePut.apply(spells, extraEffects, procFlags, triggerSpells, this,
                id, effect, aura, school, mana, minDmg, maxDmg, range,
                castMs, gcdMs, recoveryMs, durationMs,
                effect2, aura2, min2, max2, effect3, aura3, min3, max3,
                procFlag, triggerSpell, misc1, misc2, misc3, amp1, amp2, amp3, powerType);
    }

    void putTemplate(SpellTemplateRow row) {
        SpellTemplatePut.apply(spells, extraEffects, procFlags, triggerSpells, this, row);
    }

    /** Prefer SQL powerType when provided (≥0); else keep a prior seed's powerType. */
    int powerTypeForTemplate(int spellId, int powerTypeFromSql) {
        if (powerTypeFromSql >= 0 || powerTypeFromSql == SpellPowerCost.POWER_HEALTH) {
            return powerTypeFromSql;
        }
        SpellInfo prev = spells.get(spellId);
        return prev != null ? prev.powerType() : 0;
    }

    /** SPELL_AURA_* modifier catalog applied by EFFECT_APPLY_AURA. */
    public AuraEngine auras() {
        return auras;
    }

    /** Effects 2 and 3 from the spell template. Companion casts apply these after the hit. */
    public List<SpellInfo> extraEffectsOf(int spellId) {
        return extraEffects.get(spellId);
    }

    public void catalogDummy(int effectId) {
        log.debug("spell effect {} dummy/script has no plugin", effectId);
    }

    /** Sheet packet sink for effect handlers (dispel). Null when apply has no wire. */
    public BiConsumer<Integer, byte[]> effectPackets() {
        return effectSend;
    }

    public SkillLineAbility skillLineAbilities() {
        return wiring.skillLineAbilities();
    }

    public IntSupplier craftSkillRoll() {
        return wiring.craftSkillRoll();
    }

    public void sendFail(BiConsumer<Integer, byte[]> send, int spellId, int result, int castCount) {
        SpellCastFail.send(send, spellId, result, castCount);
    }

    public static int opcodeCastResult() {
        return Codes.SMSG_CAST_RESULT;
    }

    public boolean cast(Player caster, GameMap map, long nowMs, int spellId, int castCount, WowBuffer rest,
                     BiConsumer<Integer, byte[]> send) {
        return cast(caster, map, nowMs, spellId, castCount, rest, send, () -> { });
    }

    /**
     * Spell::prepare: CheckCast, SMSG_SPELL_START with the cast timer; instant spells run cast() now,
     * timed spells wait in {@link #update}. {@code onFinished} runs right after the effects land (either path).
     * Returns true when the cast was accepted (START sent).
     */
    public boolean cast(Player caster, GameMap map, long nowMs, int spellId, int castCount, WowBuffer rest,
                     BiConsumer<Integer, byte[]> send, Runnable onFinished) {
        return cast(caster, map, nowMs, spellId, castCount, rest, send, onFinished, false);
    }

    /**
     * Player::CastItemUseSpell — item ON_USE is not a known-spell check (spell.md).
     * {@code onFinished} runs after effects land (TakeCastItem / NearTeleportTo from the caller).
     */
    public boolean castFromItem(Player caster, GameMap map, long nowMs, int spellId, int castCount, WowBuffer rest,
                                BiConsumer<Integer, byte[]> send, Runnable onFinished) {
        return cast(caster, map, nowMs, spellId, castCount, rest, send,
                onFinished != null ? onFinished : () -> { }, true);
    }

    /** @deprecated prefer {@link #castFromItem(Player, GameMap, long, int, int, WowBuffer, BiConsumer, Runnable)} */
    public boolean castFromItem(Player caster, GameMap map, long nowMs, int spellId, int castCount, WowBuffer rest,
                                BiConsumer<Integer, byte[]> send) {
        return castFromItem(caster, map, nowMs, spellId, castCount, rest, send, () -> { });
    }

    boolean cast(Player caster, GameMap map, long nowMs, int spellId, int castCount, WowBuffer rest,
                     BiConsumer<Integer, byte[]> send, Runnable onFinished, boolean fromItem) {
        if (spellId == 0) {
            return false;
        }
        SpellInfo sp = info(spellId);
        if (sp == null) {
            sendFail(send, spellId, SPELL_FAILED_ERROR, castCount);
            return false;
        }
        int unready = CastReadiness.error(this, caster, sp, castCount, fromItem, nowMs);
        if (unready != 0) {
            sendFail(send, spellId, unready, castCount);
            return false;
        }
        SpellCastTargets targets = SpellCastTargets.read(rest, fromItem ? caster.castItemGuid : 0L);
        Unit target = PetSpells.aim(this, caster, sp, rules.scriptTargets.aim(map, caster, sp, resolve(caster, map, targets.unitGuid)));
        if (target == null || target == caster && rules.auraTargets.needsEnemy(spellId)) {
            sendFail(send, spellId, SPELL_FAILED_BAD_TARGETS, castCount);
            return false;
        }
        if (outOfRange(caster, target, sp)) {
            sendFail(send, spellId, SPELL_FAILED_OUT_OF_RANGE, castCount);
            return false;
        }
        if (SpellFocusCheck.refuse(caster, map, requiresSpellFocus.getOrDefault(spellId, 0),
                spellId, castCount, send)
                || reagents.refuse(caster, sp, target, castCount, send, wiring.objectMgr())
                || Harvest.refuse(this, caster, target, sp, targets, castCount, send, false) || rules.mounts.refuse(this, caster, sp, castCount, send)
                || rules.petCare.refuse(this, caster, sp, targets, castCount, send)) {
            return false;
        }
        int gate = rules.stanceError(caster, target, sp, targets, fromItem, send);
        gate = gate != 0 ? gate : SpellPowerCost.castError(caster, sp);
        gate = gate != 0 ? gate : DummySpells.castError(this, caster, map, target, sp);
        gate = gate != 0 ? gate : rules.enchants.castError(this, caster, sp, targets);
        gate = gate != 0 ? gate : rules.shots.castError(this, caster, sp);
        gate = gate != 0 ? gate : rules.locks.castError(this, caster, map, sp, targets, rules.traits.castMs(caster, sp) <= 0);
        if (gate != 0) {
            sendFail(send, spellId, gate, castCount); return false;
        }
        if (HunterTame.refuseCast(this, caster, target, sp, castCount, send)) {
            return false;
        }
        rules.endings.castBegins(this, caster, sp, fromItem, send);
        if (org.tbc.world.combat.AutoShot.begin(this, caster, map, sp, castCount, targets, send, onFinished)) {
            return true;
        }
        // Spell::prepare → AddGCD at cast start; nothing is sent (client runs its own GCD timer).
        caster.cooldowns.addGcd(SpellCooldowns.GCD_CATEGORY_NORMAL, rules.traits.gcdMs(caster, sp), nowMs);
        BiConsumer<Integer, byte[]> startToSet = SpellCleu.sink(map, caster, target, send);
        // ON_NEXT_SWING: SetCurrentCastedSpell(CURRENT_MELEE_SPELL); cast() waits for the next mainhand swing.
        if (rules.nextSwing(spellId)) {
            int bonus = Math.max(1, SpellMods.value(this, caster, sp, 0, (sp.minDmg + sp.maxDmg) / 2));
            caster.queueNextMeleeSpell(spellId, castCount, bonus);
            startToSet.accept(Opcodes.SMSG_SPELL_START, SpellCastPackets.encodeStart(caster.guid, sp.id, castCount, 0, targets));
            return true;
        }
        rules.channels.interrupt(this, caster);
        rules.shots.interruptWand(this, caster, send);
        rules.shots.aim(this, caster, sp, targets);
        int castMs = rules.traits.castMs(caster, sp);
        startToSet.accept(Opcodes.SMSG_SPELL_START, SpellCastPackets.encodeStart(caster.guid, sp.id, castCount, castMs, targets));
        if (castMs > 0) {
            castBar.arm(new SpellCastBar.PendingCast(caster, map, target, sp, castCount, targets, send,
                    onFinished, new int[]{castMs, 0, castMs}, caster.x, caster.y, caster.z));
            return true;
        }
        finishCast(caster, map, target, sp, castCount, targets, nowMs, send);
        onFinished.run();
        return true;
    }

    /** Spell::update while SPELL_STATE_PREPARING: count the timer down, then cast(). */
    public void update(int diff, long nowMs) {
        castBar.update(this, diff, nowMs);
    }

    /** Unit::IsNonMeleeSpellCasted. */
    public boolean busy(Player caster) {
        return castBar.busy(caster);
    }

    /**
     * HandleCancelCastOpcode → InterruptNonMeleeSpells. spellId 0 matches any preparing cast.
     */
    public void cancelCast(Player caster, int spellId) {
        castBar.cancelCast(this, caster, spellId);
    }

    /** Unit::SetCurrentCastedSpell(CURRENT_AUTOREPEAT_SPELL). */
    public void armAutoRepeat(long casterGuid) {
        autoRepeat.add(casterGuid);
    }

    public boolean hasAutoRepeat(long casterGuid) {
        return autoRepeat.contains(casterGuid);
    }

    /**
     * HandleCancelAutoRepeatSpellOpcode → InterruptSpell(CURRENT_AUTOREPEAT_SPELL).
     * Do not send SMSG_CANCEL_AUTO_REPEAT (client loop).
     */
    public void interruptAutoRepeat(long casterGuid) {
        autoRepeat.remove(casterGuid);
    }

    /** Spell::cast: TakePower, effects, SMSG_SPELL_GO (+ miss / damage log via SendMessageToSet). */
    void finishCast(Player caster, GameMap map, Unit target, SpellInfo sp, int castCount,
            SpellCastTargets targets, long nowMs, BiConsumer<Integer, byte[]> send) {
        reagents.take(caster, sp.id(), send);
        SpellCastFinish.finish(this, caster, map, target, sp, castCount, targets, nowMs, send);
    }

    /** The channels of an engine without spell_template: Drain Life 689, Tame Beast 1515. */
    static boolean isChanneled(SpellInfo sp) {
        return sp != null && (sp.id == DRAIN_LIFE || sp.id == HunterTame.TAME_BEAST);
    }

    /** Spell::SendChannelUpdate(0) on InterruptSpell(CURRENT_CHANNELED_SPELL). */
    public void cancelChannel(Player p, BiConsumer<Integer, byte[]> send) {
        if (p == null || !p.channeling) {
            return;
        }
        p.channeling = false;
        p.channelGuid = 0L;
        rules.channels.stopped(this, p);
        if (send == null) {
            return;
        }
        WowBuffer upd = new WowBuffer(16);
        upd.putPackedGuid(p.guid);
        upd.putU32(0);
        send.accept(Opcodes.MSG_CHANNEL_UPDATE, upd.array());
    }

    public int auraInterruptFlags(int spellId) {
        return auraInterruptFlags.getOrDefault(spellId, 0);
    }

    public int apply(Unit caster, Unit target, SpellInfo sp) {
        return apply(caster, target, sp, 0L);
    }

    public int apply(Unit caster, Unit target, SpellInfo sp, long nowMs) {
        if (sp == null || target == null || EffectTable.doesNothing(sp.effect)
                || rules.immunity.stops(this, caster, target, sp)) {
            return 0;
        }
        rules.sheets.beforeEffect(caster, target, sp);
        EffectHandler handler = EFFECTS.get(sp.effect);
        if (handler != null) {
            return handler.apply(this, caster, target, rules.consumed.spent(this, caster, target, sp), nowMs);
        }
        return 0;
    }

    /** The spell behind the cast bar, or the one that is channeled; 0 = none. */
    public int castingSpell(Player p) {
        return castBar.spellOf(p);
    }

    public static final int SPELL_AURA_PERIODIC_DAMAGE = 3;

    /** What the world wired in. */
    public SpellWiring wiring() {
        return wiring;
    }

    /** The map of the cast that is landing; null outside of one. */
    public GameMap effectMap() {
        return effectMap;
    }

    /** Pulse bind so 13481 ForcedDespawn can drop the beast from the map. */
    public void bindEffectMap(GameMap map) {
        this.effectMap = map;
    }

    static boolean outOfRange(Unit caster, Unit target, SpellInfo sp) {
        return target != caster && sp.maxRange > 0 && caster.distance2d(target) > SpellMods.range(caster, sp);
    }

    public static Unit resolve(Player caster, GameMap map, long guid) {
        if (guid == 0 || guid == caster.guid) {
            return caster;
        }
        Creature c = map.creatures.get(guid);
        if (c != null) {
            return c;
        }
        return map.players.get(guid);
    }

}
