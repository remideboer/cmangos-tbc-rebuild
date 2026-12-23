package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * CMaNGOS UnitAI::AttackStart on a new victim after a taunt or a threat change: the creature runs to that
 * victim, and clients get its new target.
 */
final class VictimFollow {
    private VictimFollow() {
    }

    static void tick(GameMap m, Creature c, Unit victim) {
        if (!c.inCombat || victim == null || !victim.alive()) {
            c.shownVictim = 0L;
            return;
        }
        if (c.motion.type() == MotionMaster.CHASE && c.motion.target() != victim) {
            c.motion.moveChase(victim);
        }
        if (c.shownVictim == victim.guid) {
            return;
        }
        boolean switched = c.shownVictim != 0L;
        c.shownVictim = victim.guid;
        if (!switched) {
            return;
        }
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, victim.guid);
        if (c.meleeEnabled) {
            Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTART,
                    new Combat().encodeAttackStart(c.guid, victim.guid));
        }
        var target = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, target.opcode(), target.payload());
    }
}
