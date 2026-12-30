package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;

/**
 * The end of a duel: somebody lost, or gave up; both stop fighting and the clients hear who won (CMaNGOS
 * Player::DuelComplete; inspect-duel.md).
 */
public final class DuelService {
    private DuelService() {}

    /** HandleDuelCancelledOpcode after startTime: Beg 7267 then the canceller forfeits. */
    public static void forfeit(World world, Player forfeiter) {
        if (forfeiter != null && forfeiter.session != null) {
            GameMap m = world.map(forfeiter.mapId, forfeiter.instanceId);
            world.spells.cast(forfeiter, m, world.nowMs(), SpellEngine.SPELL_BEG, 0, new WowBuffer(0),
                    forfeiter.session::send);
        }
        completeWon(world, world.combat, forfeiter);
    }

    /** DuelComplete(DUEL_INTERRUPTED): it ends without a winner. */
    public static void interrupt(Player p) {
        Player opponent = p.duel.duelOpponent;
        if (opponent == null) {
            return;
        }
        byte[] complete = {0};
        Broadcaster.toPlayer(p, Opcodes.SMSG_DUEL_COMPLETE, complete);
        Broadcaster.toPlayer(opponent, Opcodes.SMSG_DUEL_COMPLETE, complete);
        p.duel.completeDuel();
    }

    /** Player::DuelComplete(DUEL_WON) — COMPLETE 1, WINNER 0 + names. */
    public static void completeWon(World world, Combat combat, Player loser) {
        if (loser == null) {
            return;
        }
        Player winner = loser.duel.duelOpponent;
        if (winner == null) {
            return;
        }
        byte[] complete = new byte[]{1};
        Broadcaster.toPlayer(loser, Opcodes.SMSG_DUEL_COMPLETE, complete);
        Broadcaster.toPlayer(winner, Opcodes.SMSG_DUEL_COMPLETE, complete);
        WowBuffer names = new WowBuffer(64);
        names.putU8(0);
        names.putCString(winner.name);
        names.putCString(loser.name);
        byte[] winPkt = names.array();
        java.util.LinkedHashSet<WorldSession> sinks = new java.util.LinkedHashSet<>();
        if (loser.session != null) {
            sinks.add(loser.session);
        }
        if (winner.session != null) {
            sinks.add(winner.session);
        }
        GameMap m = world.map(loser.mapId, loser.instanceId);
        for (Player pl : m.nearbyPlayers(loser, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                sinks.add(pl.session);
            }
        }
        for (Player pl : m.nearbyPlayers(winner, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                sinks.add(pl.session);
            }
        }
        for (WorldSession s : sinks) {
            s.send(Opcodes.SMSG_DUEL_WINNER, winPkt);
        }
        combat.stopAttack(loser);
        combat.stopAttack(winner);
        loser.duel.completeDuel();
    }
}
