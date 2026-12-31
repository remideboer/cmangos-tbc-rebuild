package org.tbc.world.spell;

import org.tbc.world.combat.AttackEnd;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Unit::TakeCharmOf by a creature: the unit takes the side of its charmer and its player loses control. Rebuild: it
 * stands still meanwhile, where CMaNGOS lets PetAI fight for the charmer.
 */
public final class CreatureCharm {
    /** Threat of the charmed unit, in percent, that takes it off the list. */
    private static final int FORGET = -101;

    private CreatureCharm() {
    }

    public static boolean charmed(Unit unit) {
        return unit.getGuid(UpdateFields.UNIT_FIELD_CHARMEDBY) != 0L;
    }

    static void take(Creature charmer, Unit target) {
        if (charmer.guid == target.guid || charmed(target)) {
            return;
        }
        target.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, charmer.guid);
        target.setFaction(charmer.faction);
        flag(target, false);
        charmer.threatManager.modifyThreatPercent(target, FORGET);
        if (target instanceof Player p) {
            p.charms.updateClientControl(p, false);
            AttackEnd.force(p, charmer.messageToSet);
            p.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0L);
        }
    }

    static void release(Unit target) {
        if (!charmed(target)) {
            return;
        }
        target.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, 0L);
        target.restoreOriginalFaction();
        flag(target, target instanceof Player || target instanceof Creature c && c.playerControlledPet);
        if (target instanceof Player p) {
            AttackEnd.force(p, null);
            p.charms.updateClientControl(p, true);
        }
    }

    private static void flag(Unit target, boolean on) {
        int flags = target.getInt(UpdateFields.UNIT_FIELD_FLAGS);
        target.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                on ? flags | Unit.UNIT_FLAG_PLAYER_CONTROLLED : flags & ~Unit.UNIT_FLAG_PLAYER_CONTROLLED);
    }
}
