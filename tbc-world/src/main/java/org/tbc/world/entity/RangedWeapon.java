package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What one shot of a player does with the bow, gun, crossbow, thrown weapon or wand in the ranged slot, and the range
 * of it on the character sheet. CMaNGOS Player::CalculateMinMaxDamage(RANGED_ATTACK).
 */
public final class RangedWeapon {
    private static final int PHYSICAL = 1;
    /** Unit::GetAPMultiplier: Aimed Shot and Multi-Shot count every ranged weapon as this fast. */
    static final float NORMALIZED_SECONDS = 2.8f;

    private final Player player;
    private float min;
    private float max;
    private float arrowMin;
    private float arrowMax;
    private int school = PHYSICAL;
    private int flat;
    private float percent = 1f;

    RangedWeapon(Player player) {
        this.player = player;
    }

    /** The damage line of the weapon, all 0 with an empty slot. {@code arrow}: damage per second of the ammunition. */
    public void arm(float min, float max, int school, float arrowMin, float arrowMax) {
        this.min = min;
        this.max = Math.max(min, max);
        this.school = school;
        this.arrowMin = arrowMin;
        this.arrowMax = Math.max(arrowMin, arrowMax);
        show();
    }

    /** School mask of the weapon: a wand shoots fire, frost, shadow and so on. */
    public int school() {
        return school;
    }

    /** Auras that add damage to every physical blow. */
    void addFlat(int delta) {
        flat += delta;
        show();
    }

    float percent() {
        return percent;
    }

    void scale(float factor) {
        percent *= factor;
        show();
    }

    /** {@code roll} from 0 to 1 picks between the lowest and the highest shot. */
    public float damage(boolean normalized, double roll) {
        float seconds = normalized ? NORMALIZED_SECONDS : player.attackTimes.weapon(Unit.RANGED_ATTACK) / 1000f;
        float low = total(min + arrowMin * seconds, seconds);
        return low + (float) ((total(max + arrowMax * seconds, seconds) - low) * roll);
    }

    /** Steady Shot: the weapon alone, as if it had the speed of the average bow. */
    public int averagedWeapon(double roll) {
        float blow = (int) (min + (max - min) * roll);
        return (int) (blow / player.attackTimes.weapon(Unit.RANGED_ATTACK) * 2_800);
    }

    private float total(float weapon, float seconds) {
        return Math.max(0f, weapon + player.totalRangedAttackPowerValue() / 14f * seconds + flat
                + player.gear.weaponDamage(Player.EQUIPMENT_SLOT_RANGED)) * percent;
    }

    void show() {
        boolean empty = max <= 0f;
        player.setFloat(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE, empty ? 0f : damage(false, 0));
        player.setFloat(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE, empty ? 0f : damage(false, 1));
    }
}
