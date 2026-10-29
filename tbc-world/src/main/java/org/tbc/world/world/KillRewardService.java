package org.tbc.world.world;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Unit::Kill aftermath for a creature victim: XP/group share, quest credit, corpse VALUES,
 * death scripts, AV. Owned by the {@code world} package (ADR-0002); not a combat math type.
 */
public final class KillRewardService {
    private KillRewardService() {}

    /** Unit::Kill (creature victim) after health hit 0. */
    public static void onCreatureKilled(World world, Player p, Creature c) {
        GameMap m = world.map(c.mapId, p.instanceId);
        Player tagged = c.taggedBy != 0 ? world.playerByGuid(c.taggedBy) : null;
        Player tapper = tagged != null ? tagged : p;
        rewardKill(world, p, c);
        world.content.killedMonsterCredit(tapper, m, c, Broadcaster.sink(tapper));
        world.companions.afterCreatureKilled(world, c, tapper);
        world.spells.grantChannelDeathItems(c);
        byte[] stop = c.motion.stop(c);
        if (stop != null) {
            Broadcaster.toPlayer(p, Opcodes.SMSG_MONSTER_MOVE, stop);
            for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
                if (pl.session != null && pl.guid != p.guid) {
                    pl.session.send(Opcodes.SMSG_MONSTER_MOVE, stop);
                }
            }
        }
        sendCorpseValues(m, c);
        m.dbScripts.start(world.objectMgr.dbScriptStore, DbScriptStore.CREATURE_DEATH, c.entry, c, p,
                (src, tgt, spell) -> world.sendDbScriptCast(m, src, tgt, spell));
        if (p.mapId == 30 && world.av.onGeneralKilled(c.entry)) {
            byte[] log = world.av.endedPvpLogPayload();
            for (Player pl : m.players()) {
                Broadcaster.toPlayer(pl, Opcodes.MSG_PVP_LOG_DATA, log);
            }
        }
    }

    /** Non-melee kill: Combat death bookkeeping, then {@link #onCreatureKilled}. */
    public static void onCreatureKilledBySpell(World world, Player p, Creature c) {
        GameMap m = world.map(c.mapId, p.instanceId);
        world.combat.creatureDied(c, p, world.nowMs(), (cr, t, spell) -> world.sendEventAiCast(m, cr, t, spell));
        onCreatureKilled(world, p, c);
    }

    /** Creature::Kill without a player tapper — StopMoving + corpse VALUES, no XP. */
    public static void onCreatureKilledByNpc(World world, Creature killer, Creature victim, GameMap m) {
        world.companions.onWorldBodyDied(world, victim);
        byte[] stop = victim.motion.stop(victim);
        if (stop != null) {
            Broadcaster.nearby(m, victim, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
        }
        byte[] atkStop = world.combat.encodeAttackStop(killer.guid, victim.guid, false);
        Broadcaster.nearby(m, victim, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP, atkStop);
        sendCorpseValues(m, victim);
        m.dbScripts.start(world.objectMgr.dbScriptStore, DbScriptStore.CREATURE_DEATH, victim.entry, victim, null,
                (src, tgt, spell) -> world.sendDbScriptCast(m, src, tgt, spell));
        org.tbc.world.ai.EventAi.SpellCast sink = (cr, t, spell) -> world.sendEventAiCast(m, cr, t, spell);
        EvadeService.enterEvadeMode(world, m, killer, sink);
        for (Creature other : m.creatures.values()) {
            if (other == killer || !other.alive()) {
                continue;
            }
            if (other.victim == victim.guid || other.threatManager.threatOf(victim) > 0f) {
                EvadeService.enterEvadeMode(world, m, other, sink);
            }
        }
    }

    static void sendCorpseValues(GameMap m, Creature c) {
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session == null) {
                continue;
            }
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                    i -> i == UpdateFields.UNIT_DYNAMIC_FLAGS ? Combat.dynamicFlagsFor(c, pl) : c.values[i],
                    UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_DYNAMIC_FLAGS,
                    UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                    UpdateFields.UNIT_FIELD_FLAGS));
            pl.session.send(upd.opcode(), upd.payload());
        }
    }

    private static void rewardKill(World world, Player killer, Creature victim) {
        Player tapper = victim.taggedBy != 0 ? world.playerByGuid(victim.taggedBy) : null;
        if (tapper == null) {
            tapper = killer;
        }
        if (tapper.group != null) {
            rewardGroupAtKill(world, tapper.group, victim, tapper);
            return;
        }
        if (org.tbc.world.companion.CompanionService.companionCount(tapper) > 0) {
            rewardCompanionPair(world, tapper, victim);
            return;
        }
        applyKillXp(tapper, XpFormulas.gain(tapper, victim), victim, 1.0f);
    }

    private static void rewardCompanionPair(World world, Player owner, Creature victim) {
        var snaps = new java.util.ArrayList<Player>();
        for (var c : owner.companions) {
            if (c != null && c.snapshot() != null) {
                snaps.add(c.snapshot());
            }
        }
        if (snaps.isEmpty()) {
            return;
        }
        int sumLevel = owner.level;
        Player notGrayMax = owner;
        boolean anyNotGray = !XpFormulas.isTrivialLevelDifference(owner.level, victim.level);
        for (Player snap : snaps) {
            sumLevel += snap.level;
            if (!XpFormulas.isTrivialLevelDifference(snap.level, victim.level)) {
                anyNotGray = true;
                if (snap.level > notGrayMax.level) {
                    notGrayMax = snap;
                }
            }
        }
        if (!anyNotGray) {
            return;
        }
        float groupRate = XpFormulas.xpInGroupRate(1 + snaps.size());
        int xp = XpFormulas.gain(notGrayMax, victim);
        applyKillXp(owner, Math.round(xp * groupRate * owner.level / (float) sumLevel), victim, groupRate);
        for (var c : owner.companions) {
            if (c == null || c.snapshot() == null) {
                continue;
            }
            int share = Math.round(xp * groupRate * c.snapshot().level / (float) sumLevel);
            if (share > 0) {
                world.companions.awardXp(world, owner, c, share);
            }
        }
    }

    private static void rewardGroupAtKill(World world, Group group, Creature victim, Player tapper) {
        java.util.LinkedHashSet<Player> near = new java.util.LinkedHashSet<>();
        for (Player m : group.members) {
            if (m != null && m.alive() && m.isAtGroupRewardDistance(victim)) {
                near.add(m);
            }
        }
        if (tapper.alive() && tapper.isAtGroupRewardDistance(victim)) {
            near.add(tapper);
        }
        if (near.isEmpty()) {
            return;
        }
        int sumLevel = 0;
        Player max = null;
        Player notGrayMax = null;
        for (Player m : near) {
            sumLevel += m.level;
            if (max == null || m.level > max.level) {
                max = m;
            }
            if (!XpFormulas.isTrivialLevelDifference(m.level, victim.level)
                    && (notGrayMax == null || m.level > notGrayMax.level)) {
                notGrayMax = m;
            }
        }
        float groupRate = XpFormulas.xpInGroupRate(near.size());
        int xp = notGrayMax == null ? 0 : XpFormulas.gain(notGrayMax, victim);
        for (Player m : near) {
            if (!m.alive() || notGrayMax == null || m.level > notGrayMax.level) {
                continue;
            }
            float rate = groupRate * (float) m.level / (float) sumLevel;
            float itr = max == notGrayMax ? xp * rate : xp * rate * 0.5f + 1.0f;
            applyKillXp(m, Math.round(itr), victim, groupRate);
        }
    }

    private static void applyKillXp(Player p, int amount, Creature victim, float groupRate) {
        int[] changed = p.giveXp(amount, victim, groupRate);
        if (changed.length > 0 && p.session != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, changed));
            p.session.send(upd.opcode(), upd.payload());
            org.tbc.world.classless.ClasslessPowerAddon.pushIfPowerFields(p.session, changed);
            org.tbc.world.classless.ClasslessPowerAddon.pushStatsIfDinged(p.session, changed);
        }
    }
}
