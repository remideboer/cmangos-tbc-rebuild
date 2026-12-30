package org.tbc.world.entity;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The rage that a character gets from the blows it gives and takes.
 *
 * <p>Changes when: a blow is worth more or less rage. How rage runs down is in {@link Recovery}.
 */
public final class Rage {
    private final Player player;
    /** SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT — GetTotalAuraModifier in RewardRage. */
    private int rageFromDamageDealtBonus;

    Rage(Player player) {
        this.player = player;
    }

    /** UNIT_FIELD_POWER2 in tenths (client shows rage / 10). */
    public int rage() {
        return player.getInt(UpdateFields.UNIT_FIELD_POWER2);
    }

    public void setRage(int rage10) {
        player.setInt(UpdateFields.UNIT_FIELD_POWER2, Math.max(0, Math.min(rage10, Player.POWER_RAGE_MAX)));
    }

    /** The damage that is worth 7.5 rage to the one who deals it, at this level. */
    public static float rageConversion(int level) {
        return 0.0091107836f * level * level + 3.225598133f * level + 4.2652911f;
    }

    /** CMaNGOS Player::RewardRage; stored rage is display×10 (max 1000). */
    public void rewardRageFromHit(int damage, boolean crit) {
        rewardRageFromHit(damage, crit, false);
    }

    /** A blow with the off hand counts its own speed, and half as much. */
    public void rewardRageFromHit(int damage, boolean crit, boolean offhand) {
        boolean classless = org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(player);
        if ((!classless && player.powerType != Player.POWER_RAGE) || damage <= 0) {
            return;
        }
        float conv = rageConversion(player.level);
        float speed = player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + (offhand ? 1 : 0)) / 1000.0f;
        float hitFactor = (int) (speed * (crit ? 7f : 3.5f) / (offhand ? 2 : 1));
        float addRage = (damage / conv * 7.5f + hitFactor) / 2.0f * (1f + rageFromDamageDealtBonus / 100f);
        int add = (int) (addRage * 10);
        if (classless) {
            setRage(rage() + add);
        } else {
            player.setPower(player.power() + add);
        }
    }

    /** CMaNGOS SPELL_AURA_MOD_RAGE_FROM_DAMAGE_DEALT apply/unapply for RewardRage. */
    public void applyRageFromDamageDealtMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        rageFromDamageDealtBonus += apply ? amount : -amount;
    }

    public int rageFromDamageDealtBonus() {
        return rageFromDamageDealtBonus;
    }
}
