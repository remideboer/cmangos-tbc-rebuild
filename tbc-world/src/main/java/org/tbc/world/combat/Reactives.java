package org.tbc.world.combat;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Buttons that light up after something happened in combat. The client enables them by UNIT_FIELD_AURASTATE, and
 * Overpower by a combo point on the target that dodged. Control flow from CMaNGOS Unit::ProcSkillsAndReactives and
 * Unit::UpdateReactives. A Hero has no class of its own and gets every reaction.
 */
public final class Reactives {
    /** SpellAuraDefines.h AuraState. */
    public static final int DEFENSE = 1;
    public static final int HUNTER_PARRY = 7;
    /** Hunter crit and Victory Rush share a number. */
    public static final int HUNTER_CRIT = 10;
    public static final int VICTORY = 10;
    public static final int CRIT = 11;

    private static final int WINDOW_MS = 4_000;
    /** DurationIndex 18 of Victorious 32216. */
    private static final int VICTORY_MS = 20_000;
    private static final int LAST_STATE = CRIT;

    private final Player owner;
    /** When each state goes out, by state number; 0 is not lit by this class. */
    private final long[] until = new long[LAST_STATE + 1];
    private long overpowerUntil;

    public Reactives(Player owner) {
        this.owner = owner;
    }

    /** States that this class switches on and off, so a spell may be refused without them. */
    public static boolean tracks(int state) {
        return state == DEFENSE || state == HUNTER_PARRY || state == HUNTER_CRIT || state == CRIT;
    }

    /** The owner avoided or blocked a swing. */
    public void defended(MeleeTable.Outcome outcome, long nowMs) {
        switch (outcome) {
            case DODGE -> {
                if (owner.clazz != Player.CLASS_ROGUE) {
                    light(DEFENSE, nowMs + WINDOW_MS);
                }
            }
            case PARRY -> {
                if (is(Player.CLASS_HUNTER)) {
                    light(HUNTER_PARRY, nowMs + WINDOW_MS);
                }
                if (owner.clazz != Player.CLASS_HUNTER) {
                    light(DEFENSE, nowMs + WINDOW_MS);
                }
            }
            case BLOCK -> light(DEFENSE, nowMs + WINDOW_MS);
            default -> {
            }
        }
    }

    /** The target of the owner's swing or weapon ability dodged. */
    public void targetDodged(Unit target, long nowMs) {
        if (is(Player.CLASS_WARRIOR)) {
            owner.combo.addComboPoints(target, 1);
            overpowerUntil = nowMs + WINDOW_MS;
        }
    }

    public void landedCrit(long nowMs) {
        light(CRIT, nowMs + WINDOW_MS);
        if (is(Player.CLASS_HUNTER)) {
            light(HUNTER_CRIT, nowMs + WINDOW_MS);
        }
    }

    /** Victorious State 32215: a kill that was worth something. */
    public void killed(Unit victim, long nowMs) {
        if (is(Player.CLASS_WARRIOR) && victim.level > XpFormulas.grayLevel(owner.level)) {
            light(VICTORY, nowMs + VICTORY_MS);
        }
    }

    /** The button was used. */
    public void spend(int state) {
        until[state] = 0;
        set(state, false);
    }

    /** Unit::UpdateReactives, and ClearAllReactives for a corpse. */
    public void update(long nowMs) {
        boolean dead = !owner.alive();
        for (int state = 1; state <= LAST_STATE; state++) {
            if (until[state] != 0 && (dead || until[state] <= nowMs)) {
                spend(state);
            }
        }
        if (overpowerUntil != 0 && (dead || overpowerUntil <= nowMs)) {
            overpowerUntil = 0;
            if (owner.clazz == Player.CLASS_WARRIOR) {
                owner.combo.clearComboPoints();
            }
        }
    }

    private boolean is(int clazz) {
        return owner.clazz == clazz || ClasslessCharacterPolicy.isClassless(owner);
    }

    private void light(int state, long untilMs) {
        until[state] = Math.max(until[state], untilMs);
        set(state, true);
    }

    private void set(int state, boolean on) {
        int bits = owner.getInt(UpdateFields.UNIT_FIELD_AURASTATE);
        int next = on ? bits | 1 << state - 1 : bits & ~(1 << state - 1);
        if (next == bits) {
            return;
        }
        owner.setInt(UpdateFields.UNIT_FIELD_AURASTATE, next);
        if (owner.session != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(owner, UpdateFields.UNIT_FIELD_AURASTATE));
            owner.session.send(upd.opcode(), upd.payload());
        }
    }
}
