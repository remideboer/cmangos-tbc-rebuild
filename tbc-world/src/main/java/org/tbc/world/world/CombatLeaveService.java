package org.tbc.world.world;

import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Collection;

/**
 * CMaNGOS CombatManager leave path: IN_COMBAT with empty hostiles → CombatStop + flag VALUES.
 */
public final class CombatLeaveService {
    private CombatLeaveService() {}

    public static void dropWithoutHostiles(World world, Collection<GameMap> maps, Combat combat) {
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                if (p == null || !p.inCombat || p.duelOpponent != null) {
                    continue;
                }
                var nearby = m.nearbyCreatures(p, GameMap.VISIBILITY);
                // Hold while companion tanks — leaveIfStillFighting only after shouldLeaveCombat.
                if (!combat.shouldLeaveCombat(p, nearby)) {
                    continue;
                }
                org.tbc.world.companion.CompanionBehavior.leaveIfStillFighting(world, p);
                long victim = p.victim;
                combat.stopAttack(p);
                byte[] stop = victim != 0 ? combat.encodeAttackStop(p.guid, victim, !p.alive()) : null;
                var flags = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_FLAGS));
                if (stop != null) {
                    Broadcaster.nearbyAndSelf(m, p, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP, stop);
                }
                Broadcaster.nearbyAndSelf(m, p, GameMap.VISIBILITY, flags.opcode(), flags.payload());
            }
        }
    }
}
