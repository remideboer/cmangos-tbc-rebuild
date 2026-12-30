package org.tbc.world.ai;

import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * A caster or shooter keeps its distance as long as its main spell works, and otherwise walks up to its victim to
 * fight there. CMaNGOS UnitAI, ACTION_T_SET_RANGED_MODE.
 *
 * <p>Changes when: the reasons to come closer or to step back change.
 * <p>Works with: {@link EventAi} (turns it on and tells how casts go), {@link MotionMaster} (keeps the distance).
 */
public final class RangedMode {
    /** RangeModeType. */
    public static final int NONE = 0;
    public static final int FULL_CASTER = 1;
    public static final int PROXIMITY = 2;
    static final int NO_MELEE = 3;
    static final int DISTANCER = 4;
    /** A victim must be this far out of reach before the creature shoots again. */
    private static final float OUT_OF_REACH = 3f;
    private static final float DISTANCING_CONSTANT = 1f;

    private final Set<Integer> mainSpells = new LinkedHashSet<>();
    private boolean on;
    private boolean atRange;
    private float distance;
    private int type;

    public void clear() {
        mainSpells.clear();
        on = false;
        atRange = false;
    }

    public void addMainSpell(int spell) {
        mainSpells.add(spell);
    }

    /** The mode the creature fights in now: decides over events for one of both modes only. */
    public boolean atRange() {
        return atRange;
    }

    /** @return false when it has no main spell to keep a distance for */
    public boolean set(Creature c, Unit victim, int newType, int newDistance) {
        if (mainSpells.isEmpty()) {
            return false;
        }
        boolean state = newType != NONE;
        if (on == state) {
            return true;
        }
        on = state;
        type = newType;
        distance = newDistance;
        if (c.inCombat) {
            fightAtRange(c, victim, state);
        } else {
            reset(c);
        }
        return true;
    }

    /** CreatureEventAI::Reset. */
    public void reset(Creature c) {
        atRange = on;
        c.motion.keepDistance(on ? distance : 0f);
    }

    /** UnitAI::UpdateAI, before the events. */
    public void update(Creature c, Unit victim, EventAi.SpellCast cast) {
        if (!on || victim == null || !c.inCombat || type != PROXIMITY && type != DISTANCER) {
            return;
        }
        if (c.motion.steppingBack()) {
            return;
        }
        if (atRange) {
            if (MeleeReach.canReachWithMeleeAttack(c, victim)) {
                fightAtRange(c, victim, false);
            }
            return;
        }
        if (!canShootAgain(c, cast)) {
            return;
        }
        if (c.distance2d(victim) > MeleeReach.meleeRange(c, victim) + OUT_OF_REACH) {
            fightAtRange(c, victim, true);
        } else if (victim.rooted() && c.combatMovement && !c.rooted()) {
            float reach = MeleeReach.meleeRange(c, victim);
            fightAtRange(c, victim, true);
            c.motion.stepBack(DISTANCING_CONSTANT + Math.max(reach * 1.5f, reach + cast.minRange(mainSpell())));
        }
    }

    /** UnitAI::HandleSpellCastResult and OnSpellCooldownAdded. */
    public void casted(Creature c, Unit victim, int spell, EventAi.CastResult result) {
        if (!on || !mainSpells.contains(spell)) {
            return;
        }
        if (atRange && (result == EventAi.CastResult.NO_POWER || result == EventAi.CastResult.TOO_CLOSE
                || result == EventAi.CastResult.PREVENTED)) {
            fightAtRange(c, victim, false);
        } else if (!atRange && result == EventAi.CastResult.OK && type == FULL_CASTER) {
            fightAtRange(c, victim, true);
        }
    }

    /** OnSpellInterrupt: without any main spell left it comes over to hit. */
    void interrupted(Creature c, Unit victim, int spell, EventAi.SpellCast cast) {
        if (on && atRange && mainSpells.contains(spell)
                && mainSpells.stream().allMatch(main -> cast.prevented(c, main))) {
            fightAtRange(c, victim, false);
        }
    }

    private int mainSpell() {
        return mainSpells.iterator().next();
    }

    /** IsEligibleForDistancing and IsMainSpellPrevented. */
    private boolean canShootAgain(Creature c, EventAi.SpellCast cast) {
        return !cast.prevented(c, mainSpell())
                && (c.maxPower() <= 0 || cast.manaCost(c, mainSpell()) * 2 < c.power());
    }

    private void fightAtRange(Creature c, Unit victim, boolean state) {
        if (!state && type == NO_MELEE) {
            return;
        }
        atRange = state;
        c.motion.keepDistance(state ? distance : 0f);
        if (victim != null && c.combatMovement && c.motion.type() == MotionMaster.CHASE) {
            c.motion.moveChase(victim);
        }
    }
}
