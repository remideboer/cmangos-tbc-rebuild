package org.tbc.world.instance;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.UnitAI;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;

import java.util.concurrent.ThreadLocalRandom;

/**
 * mob_arugal_voidwalker: gives its own health to the friend that needs it most. Their walk as a group is in
 * {@link ShadowfangKeepInstance}.
 */
final class ArugalVoidwalkerAI implements UnitAI {
    static final int SPELL_DARK_OFFERING = 7154;
    /** ManaCost of the spell, with PowerType health. */
    static final int OFFERED_HEALTH = 180;
    private static final int MISSING_HEALTH = 290;
    private static final double RANGE = 10;

    private int offeringMs = random(4_400, 12_500);

    private static int random(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    @Override
    public String aiName() {
        return "ScriptedAI";
    }

    @Override
    public void update(Creature c, Unit victim, int diffMs, EventAi.SpellCast cast, Runnable evade) {
        if (!c.inCombat) {
            offeringMs = random(4_400, 12_500);
            return;
        }
        offeringMs -= diffMs;
        if (offeringMs > 0 || c.health() <= OFFERED_HEALTH) {
            return;
        }
        Unit friend = cast.woundedFriend(c, RANGE, MISSING_HEALTH, false, false);
        if (friend != null && cast.tryCast(c, friend, SPELL_DARK_OFFERING) == EventAi.CastResult.OK) {
            offeringMs = random(4_000, 12_000);
            c.setHealth(c.health() - OFFERED_HEALTH);
            if (cast instanceof CreatureCasts act) {
                act.show(c, UpdateFields.UNIT_FIELD_HEALTH);
            }
        }
    }
}
