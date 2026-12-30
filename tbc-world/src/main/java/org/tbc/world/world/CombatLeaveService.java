package org.tbc.world.world;

import org.tbc.world.combat.Combat;
import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.companion.CompanionRetreat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Collection;

/** When a player is out of the fight: nobody hates them any more, and the flag goes off (CMaNGOS CombatManager). */
public final class CombatLeaveService {
    private CombatLeaveService() {}

    public static void dropWithoutHostiles(World world, Collection<GameMap> maps, Combat combat) {
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                if (p == null) {
                    continue;
                }
                showCombat(m, p);
                if (!p.inCombat || p.duel.duelOpponent != null) {
                    continue;
                }
                var nearby = m.nearbyCreatures(p, GameMap.VISIBILITY);
                // Hold while companion tanks — leaveIfStillFighting only after shouldLeaveCombat.
                boolean over = combat.shouldLeaveCombat(p, nearby);
                // Unit::SetDeathState ends with CombatStop. The companions of the dead fight on.
                if (!over && p.alive()) {
                    continue;
                }
                if (over) {
                    org.tbc.world.companion.CompanionRetreat.leaveIfStillFighting(world, p);
                }
                long victim = p.victim;
                combat.stopAttack(p);
                byte[] stop = victim != 0 ? CombatPackets.encodeAttackStop(p.guid, victim, !p.alive()) : null;
                if (stop != null) {
                    Broadcaster.nearbyAndSelf(m, p, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP, stop);
                }
                showCombat(m, p);
            }
        }
    }

    /**
     * CMaNGOS SetFlag(UNIT_FLAG_IN_COMBAT) reaches the client with the next field update. Many places put a player
     * in combat, so the change goes out from here, once.
     */
    private static void showCombat(GameMap m, Player p) {
        boolean fighting = (p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
        if (fighting == p.combatShown) {
            return;
        }
        p.combatShown = fighting;
        var flags = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_FLAGS));
        Broadcaster.nearbyAndSelf(m, p, GameMap.VISIBILITY, flags.opcode(), flags.payload());
    }

    /**
     * LogoutPlayer: CombatStopWithPets. Enemies far from every player do not tick, so without this they would go on
     * with the same character when it comes back.
     */
    static void leaveWorld(World world, Player p) {
        GameMap m = world.map(p.mapId, p.instanceId);
        SpiritOfRedemption.leaveWorld(world, p);
        world.combat.stopAttack(p);
        p.combatShown = false;
        forget(world, p);
        StockPets.leaveWorld(world, p);
    }

    /** HostileRefManager::deleteReferences: every enemy of {@code p} turns to somebody else or goes home. */
    public static void forget(World world, Player p) {
        forget(world, world.map(p.mapId, p.instanceId), p);
    }

    /** The same for a companion that left {@code m}. */
    public static void forget(World world, GameMap m, Unit p) {
        EventAi.SpellCast sink = new CreatureCasts(world, m);
        for (Creature c : m.creatures.values()) {
            if (c.alive() && c.inCombat && (c.victim == p.guid || c.threatManager.threatOf(p) > 0f
                    || world.maps.unitByGuid(m, c.victim) == null)) {
                world.retargetOrEvadeAfterLostUnit(m, c, p, sink);
            }
        }
    }
}
