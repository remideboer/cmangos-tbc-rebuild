package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * How fast a unit walks, runs, swims and flies, with everything that speeds it up or slows it down, and how far it can
 * fall unharmed. It tells the unit when a speed has changed, so that the client hears of it.
 *
 * <p>Changes when: something new works on speed, or the auras for it add up in another way.
 */
public final class Speeds {
    /** Unit.cpp baseMoveSpeed[MOVE_RUN]. */
    public static final float BASE_RUN_SPEED = 7.0f;
    /** Unit.cpp baseMoveSpeed[MOVE_SWIM]. */
    public static final float BASE_SWIM_SPEED = 4.722222f;
    /** Unit.cpp baseMoveSpeed[MOVE_FLIGHT]. */
    public static final float BASE_FLIGHT_SPEED = 7.0f;
    public static final float BASE_WALK_SPEED = 2.5f;
    /** Percent from which something is meant to get along faster: Aspect of the Cheetah, Ghost Wolf, Travel Form, Sprint. */
    private static final int TRAVELS_FASTER = 30;
    private final Unit unit;
    /** SPELL_AURA_MOD_MOUNTED_SPEED_ALWAYS — GetTotalAuraMultiplier when mounted. */
    private final java.util.ArrayList<Integer> mountedSpeedAlwaysMods = new java.util.ArrayList<>();
    /** SPELL_AURA_MOD_MOUNTED_SPEED_NOT_STACK — GetMaxPositiveAuraModifier non_stack when mounted. */
    private int mountedSpeedNotStackPct;
    /** SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED — GetMaxPositiveAuraModifier clamp. */
    private int useNormalMovementSpeed;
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
    float runSpeedRate = 1.0f;
    private float walkSpeed = BASE_WALK_SPEED;
    /** Custom: the part of the running speed that is left on foot at peace; 1 = all of it. */
    private float footPace = 1.0f;
    /** CMaNGOS m_speed_rate[MOVE_SWIM]; default 1.0. */
    private float swimSpeedRate = 1.0f;
    private float flightSpeedRate = 1.0f;
    /** Classless unproficient-armor move-speed penalty (negative percent points, e.g. -15). */
    private float equipmentSpeedPenaltyPct;

    Speeds(Unit unit) {
        this.unit = unit;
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

    public float walkSpeed() {
        return walkSpeed;
    }

    /** Custom: docs/features/calm-pace.md. Nothing else changes how fast somebody walks (Unit::UpdateSpeed MOVE_WALK). */
    public void walkSpeed(float yardsPerSecond) {
        if (yardsPerSecond != walkSpeed) {
            walkSpeed = yardsPerSecond;
            unit.sendWalkSpeedChange();
        }
    }

    /**
     * Custom: the client shows a run only above twice the walking speed, and a fast walk below it (Wow.exe 006068c0).
     * So who runs keeps the proportion of 2.4.3, whatever speeds were chosen.
     */
    public float walkSpeedOfARunner() {
        return takesItEasy() ? BASE_WALK_SPEED * footPace : BASE_WALK_SPEED;
    }

    /** What clients are told of a creature that walks along: at up to 5 they show a walk, and a run when it catches up. */
    public float shownWalkSpeed() {
        return Math.min(walkSpeed, BASE_WALK_SPEED);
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
        return footPace < 1f && !unit.isMounted() && increaseSpeedPct < TRAVELS_FASTER;
    }

    void updateRunSpeed() {
        // Unit::UpdateSpeed MOVE_RUN: mounted uses main MOUNTED_SPEED + max(ALWAYS, NOT_STACK);
        // else INCREASE_SPEED; then slow; USE_NORMAL_MOVEMENT_SPEED clamps rate.
        float rate;
        if (unit.isMounted()) {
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
        unit.sendRunSpeedChange();
    }

    /** CMaNGOS SPELL_AURA_USE_NORMAL_MOVEMENT_SPEED apply/unapply (max positive). */
    public void setUseNormalMovementSpeed(int amount) {
        useNormalMovementSpeed = Math.max(0, amount);
        updateRunSpeed();
    }

    public int useNormalMovementSpeed() {
        return useNormalMovementSpeed;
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
        unit.sendSwimSpeedChange();
    }

    void updateFlightSpeed() {
        // Unit::UpdateSpeed MOVE_FLIGHT: mounted MaxPositive MOUNTED; else main + max(stack, non_stack).
        float rate = 1.0f;
        if (unit.isMounted()) {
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
        unit.sendFlightSpeedChange();
    }
}
