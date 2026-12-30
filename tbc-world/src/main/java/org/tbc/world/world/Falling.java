package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.spell.AuraEngine;

/** Player::HandleFall: a landing hurts from about fourteen and a half yards, by a share of the full health. */
public final class Falling {
    private static final float HARMLESS_YARDS = 14.57f;
    private static final float SHARE_PER_YARD = 0.018f;
    private static final float SHARE_BASE = 0.2426f;
    private static final int PHYSICAL = 0x1;

    private Falling() {
    }

    /** One movement packet: where the player was, and what the client says now. */
    public record Step(float fromX, float fromY, float fromZ, MovementInfo now, boolean landed) {
    }

    public static void moved(World world, Player p, Step step) {
        MovementInfo m = step.now();
        float drop = p.fall.drop(step.fromX(), step.fromY(), step.fromZ(), m.z);
        p.fall.moved(m.x, m.y, m.z, m.fallTime, step.landed() || (m.moveFlags & MovementInfo.MOVEFLAG_FLYING2) != 0);
        if (step.landed() && drop >= HARMLESS_YARDS && hurts(p, m)) {
            int damage = damage(drop - p.speeds.safeFall(), p.maxHealth());
            if (damage > 0) {
                EnvironmentalDamage.deal(world, p, EnvironmentalDamage.FALL, damage);
            }
        }
    }

    private static boolean hurts(Player p, MovementInfo m) {
        return p.session != null && (m.moveFlags & MovementInfo.MOVEFLAG_ONTRANSPORT) == 0
                && !p.applied.has(AuraEngine.SPELL_AURA_FEATHER_FALL) && !p.applied.has(AuraEngine.SPELL_AURA_HOVER)
                && !p.applied.has(AuraEngine.SPELL_AURA_FLY) && !p.immunities.isImmuneToDamage(PHYSICAL);
    }

    private static int damage(float yards, int maxHealth) {
        return Math.min(maxHealth, (int) ((SHARE_PER_YARD * yards - SHARE_BASE) * maxHealth));
    }
}
