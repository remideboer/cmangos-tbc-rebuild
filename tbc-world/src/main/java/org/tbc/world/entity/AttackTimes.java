package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Milliseconds between two swings of the main hand, the off hand and the ranged weapon of a player: the speed of the
 * weapon, the haste and slow auras on the player, and the haste of the gear. Each can change without losing the others.
 */
public final class AttackTimes {
    private static final int UNARMED = 2000;

    private final Player player;
    private final int[] weapon = {UNARMED, UNARMED, UNARMED};
    /** The claws of a cat or a bear; 0 when the weapons count. */
    private int claws;
    private final float[] auras = {1f, 1f, 1f};
    private final float[] gear = new float[3];

    AttackTimes(Player player) {
        this.player = player;
    }

    public int weapon(int hand) {
        return claws > 0 && hand != Unit.RANGED_ATTACK ? claws : weapon[hand];
    }

    /** Whether the player fights as an animal, which its weapons do not help. */
    public boolean claws() {
        return claws > 0;
    }

    /** {@code ms} 0: out of the form. */
    public void form(int ms) {
        claws = ms;
        show(Unit.BASE_ATTACK);
        show(Unit.OFF_ATTACK);
    }

    /** {@code ms} 0 is an empty hand. */
    public void arm(int hand, int ms) {
        weapon[hand] = ms > 0 ? ms : UNARMED;
        show(hand);
    }

    /** Unit::ApplyAttackTimePercentMod: a positive amount is haste. */
    public void aura(int hand, int amount, boolean apply) {
        if (player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand) <= 0) {
            return;
        }
        float factor = (100f + Math.abs(amount)) / 100f;
        auras[hand] *= apply == amount > 0 ? 1f / factor : factor;
        show(hand);
    }

    /** Percent haste of ratings and quiver. True when it changed. */
    public boolean haste(int hand, float percent) {
        if (gear[hand] == percent) {
            return false;
        }
        gear[hand] = percent;
        show(hand);
        return true;
    }

    /** What haste and slows leave of the time of a shot. */
    public float factor(int hand) {
        return auras[hand] / (1f + gear[hand] / 100f);
    }

    private void show(int hand) {
        player.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand,
                Math.max(1, Math.round(weapon(hand) * factor(hand))));
    }
}
