package org.tbc.world.spell;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.classless.ClasslessPowerAddon;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Rage;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Player::RewardRage for the one who is hurt: a warrior or bear gets angry from every blow, spell and tick of somebody
 * else. What a shield absorbs gives nothing, what a shield blocks does.
 */
public final class DamageRage {
    private static final int BERSERKER_RAGE = 18499;
    private static final float BERSERKER_FACTOR = 1.3f;
    /** Rage is stored in tenths. */
    private static final int STORED = 10;

    private DamageRage() {
    }

    /** {@code damage} of {@code dealer} hurt {@code victim}. Returns the damage. */
    public static int taken(Unit dealer, Unit victim, int damage) {
        Player character = victim.holder();
        if (damage <= 0 || dealer == null || dealer == victim || character == null || !victim.alive()) {
            return damage;
        }
        boolean hero = ClasslessCharacterPolicy.isClassless(character);
        if (!hero && character.powerType != Player.POWER_RAGE) {
            return damage;
        }
        float rage = damage / Rage.rageConversion(victim.level) * 2.5f * (victim.hasAura(BERSERKER_RAGE) ? BERSERKER_FACTOR : 1f);
        int before = victim.getInt(UpdateFields.UNIT_FIELD_POWER2);
        int after = Math.min(before + (int) (rage * STORED), Player.POWER_RAGE_MAX);
        // The next tick of a companion shows its rage.
        victim.setInt(UpdateFields.UNIT_FIELD_POWER2, after);
        if (after != before && victim instanceof Player p && p.session != null) {
            var bar = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_POWER2));
            p.session.send(bar.opcode(), bar.payload());
            if (hero) {
                ClasslessPowerAddon.pushIfPowerFields(p.session, new int[] {UpdateFields.UNIT_FIELD_POWER2});
            }
        }
        return damage;
    }
}
