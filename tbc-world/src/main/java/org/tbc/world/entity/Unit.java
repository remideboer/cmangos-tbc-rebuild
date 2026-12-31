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
 * health, power, faction and auras.
 *
 * <p>The pairs of {@code applyX} and {@code xBonus} in the classes for auras follow one pattern: an aura calls the first
 * when it lands and when it ends, and the calculation of a blow, a heal or a speed asks for the second.
 *
 * <p>Changes when: every unit gets something new to remember. What auras change is kept in a class for each subject,
 * such as {@link Speeds}, {@link Shields} and {@link DamageTaken}; a new kind of aura belongs there.
 * <p>Works with: {@code AuraEngine} (applies the auras), {@code Combat} (asks for the bonuses), {@link AppliedAuras}
 * (what each aura brought, to take it back), {@link Player} and {@link Creature} (add what only they have).
 */
public class Unit extends Entity {
    public final Immunities immunities = new Immunities(this);
    public final Shields shields = new Shields(this);
    public final AuraAnswers answers = new AuraAnswers();
    public final Speeds speeds = new Speeds(this);
    public final Concealment concealment = new Concealment(this);
    public final HitChances chances = new HitChances(this);
    public final DamageDone damageDone = new DamageDone(this);
    public final DamageTaken damageTaken = new DamageTaken(this);
    public final HealingMods healing = new HealingMods(this);
    public final AuraResistance resistance = new AuraResistance(this);
    public final RegenMods regeneration = new RegenMods();
    public final ThreatMods threatMods = new ThreatMods();
    public final KnockBack knockBack = new KnockBack();
    public final Control control = new Control(this);
    public final Posture posture = new Posture(this);
    public final Appearance looks = new Appearance(this);
    public final AuraStates states = new AuraStates(this);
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
    /** SharedDefines.h WeaponAttackType. */
    public static final int BASE_ATTACK = 0;
    public static final int OFF_ATTACK = 1;
    public static final int RANGED_ATTACK = 2;
    public static final int MAX_ATTACK = 3;

    public MovementInfo movement = new MovementInfo();
    public long victim;
    public boolean inCombat;
    private int extraAttacks;
    boolean rooted;
    final Invisibility invisibility = new Invisibility();
    /** SPELL_AURA_SPIRIT_OF_REDEMPTION active. */
    private boolean spiritOfRedemption;
    /** SPELL_AURA_AOE_CHARM — caster guid + spell id + misc radius. */
    private long aoeCharmCasterGuid;
    private int aoeCharmSpellId;
    private int aoeCharmRadius;
    /** SPELL_AURA_POWER_BURN_MANA — [amount, powerType] periodic burn. */
    private final java.util.ArrayList<int[]> powerBurnManaMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_LANGUAGE — HandleMessagechatOpcode overwrites lang (oldest first). */
    private final java.util.ArrayList<Integer> modLanguages = new java.util.ArrayList<>();

    /** CMaNGOS UNIT_STAT_ROOT — EffectKnockBack returns early. */
    public boolean rooted() {
        return rooted;
    }

    public void setRooted(boolean rooted) {
        this.rooted = rooted;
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

    /** A stat with everything that counts for it. A companion has it in two parts: its character and the buffs on its body. */
    public int statWorth(int stat) {
        return getInt(UpdateFields.UNIT_FIELD_STAT0 + stat);
    }

    /** The same for attack power. */
    protected float powerWorth() {
        return totalAttackPowerValue();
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

    /**
     * CMaNGOS HandleSpiritOfRedemption — IMMUNITY_DAMAGE 255 + full mana on apply;
     * suicide (health 0) at aura end.
     */
    public void applySpiritOfRedemption(boolean apply) {
        if (apply) {
            spiritOfRedemption = true;
            immunities.applyDamageImmunity(255, true);
            if (maxPower() > 0) {
                setPower(maxPower());
            }
            return;
        }
        spiritOfRedemption = false;
        immunities.applyDamageImmunity(255, false);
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

    public final ManaAuras manaAuras = new ManaAuras();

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

    /** CMaNGOS Unit::GetHitChance(WeaponAttackType). */
    public float weaponHitChance(int attackType) {
        return chances.modWeaponHitChance[attackType];
    }

    /** CMaNGOS Unit::GetHitChance(SpellSchoolMask) base — m_modSpellHitChance. */
    public float spellHitChance() {
        return chances.modSpellHitChance;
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

    public float runSpeed() {
        return speeds.runSpeedRate * Speeds.BASE_RUN_SPEED;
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
            speeds.updateRunSpeed();
            speeds.updateFlightSpeed();
            return;
        }
        setInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, 0);
        setInt(UpdateFields.UNIT_FIELD_FLAGS,
                getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~UNIT_FLAG_MOUNT);
        if (this instanceof Player player) {
            player.mounted = false;
        }
        speeds.updateRunSpeed();
        speeds.updateFlightSpeed();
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

    /** A creature's path names its own pace; the walking speed decides whether the client shows a walk or a run. */
    protected void sendWalkSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(speeds.shownWalkSpeed());
        messageToSet.accept(Opcodes.SMSG_SPLINE_SET_WALK_SPEED, b.array());
    }

    /** Non-player: SMSG_SPLINE_SET_SWIM_SPEED packed guid + float speed. */
    protected void sendSwimSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(speeds.swimSpeed());
        messageToSet.accept(Opcodes.SMSG_SPLINE_SET_SWIM_SPEED, b.array());
    }

    /** Non-player: SMSG_SPLINE_SET_FLIGHT_SPEED packed guid + float speed. */
    protected void sendFlightSpeedChange() {
        if (messageToSet == null) {
            return;
        }
        WowBuffer b = new WowBuffer(13);
        b.putPackedGuid(guid);
        b.putFloat(speeds.flightSpeed());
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
        knockBack.knockBackVcos = (float) Math.cos(angle);
        knockBack.knockBackVsin = (float) Math.sin(angle);
        knockBack.knockBackHoriz = horiz;
        knockBack.knockBackVert = vert;
        knockBack.knockBackPending = true;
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
        states.refreshHealthAuraStates();
        if (before > 0 && next == 0) {
            dropComboHolders();
        }
    }

    /** Aura amount a script chose at cast time, by spell id. The catalog row does not hold it. */
    public final Map<Integer, Integer> scriptedAuraAmounts = new HashMap<>();
    /** What the blows of a pet are worth by how happy it is. */
    public float mood = 1f;

    /** The aura modifiers that hold now, so that a recast or an expiry takes off exactly what was put on. */
    public final AppliedAuras applied = new AppliedAuras();

    /** What each shield took of the last damage. */
    public final Map<Integer, Integer> soaked = new HashMap<>();

    /** What heals were worth, so that the combat log can show overhealing. */
    public final HealsTaken heals = new HealsTaken();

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
            player.combo.clearComboPoints();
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

    /** Everything that raises its spell damage; the auras are only a part of it. */
    public int spellBaseDamageBonusDone(int schoolMask) {
        return damageDone.spellBaseDamageBonusDone(schoolMask);
    }

    /** The same for healing. */
    public int spellBaseHealingBonusDone(int schoolMask) {
        return healing.spellBaseHealingBonusDone(schoolMask);
    }

    public int spellBaseHealingBonusDone() {
        return spellBaseHealingBonusDone(~0);
    }

    public float healingDonePctMultiplier() {
        return healing.healingDonePctMultiplier();
    }
}
