package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.content.ReputationGains;
import org.tbc.world.dbscript.DbScripts;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.XpFormulas;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.ChannelDeathItems;

/**
 * What follows when a creature dies: experience and reputation, shared by the group, quest progress, the corpse with
 * loot, and what scripts do at a death (CMaNGOS Unit::Kill). In this package and not in {@code combat}, because it
 * touches everybody around (ADR-0002).
 *
 * <p>Changes when: a kill has to give something else, or to somebody else.
 * <p>Works with: {@link XpFormulas} (how much), {@link ReputationGains} (standing), {@link PetExperience} (the beast
 * of a hunter), {@link DbScripts} and {@link CreatureCasts} (scripts at a death), {@link EvadeService} (others who
 * lose their enemy).
 */
public final class KillRewardService {
    private KillRewardService() {}

    /** Unit::Kill (creature victim) after health hit 0. */
    public static void onCreatureKilled(World world, Player p, Creature c) {
        GameMap m = world.map(c.mapId, p.instanceId);
        Player tagged = c.taggedBy != 0 ? world.maps.playerByGuid(c.taggedBy) : null;
        Player tapper = tagged != null ? tagged : p;
        stopAttackers(world, m, c);
        sendPartyKillLog(p, c);
        rewardKill(world, p, c);
        p.reactives.killed(c, world.nowMs());
        if (org.tbc.world.combat.XpFormulas.worth(p.level, c.level)) {
            world.spells.rules.procs.fire(world.spells, m, org.tbc.world.spell.Procs.kill(p, c), world.nowMs());
        }
        java.util.Set<Player> credits = sharers(tapper, c);
        credits.add(tapper);
        for (Player credited : credits) {
            world.content.killedMonsterCredit(credited, m, c, Broadcaster.sink(credited));
        }
        world.companions.afterCreatureKilled(world, c, tapper);
        org.tbc.world.session.LivingPresence.struck(world, tapper);
        ChannelDeathItems.grantOnDeath(c, world.spells);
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
        DbScripts.start(world, m, DbScriptStore.CREATURE_DEATH, c.entry, c, p);
        EvadeService.hatersMoveOn(world, m, c, new CreatureCasts(world, m));
        if (p.mapId == 30 && world.av.onGeneralKilled(c.entry)) {
            byte[] log = world.av.endedPvpLogPayload();
            for (Player pl : m.players()) {
                Broadcaster.toPlayer(pl, Opcodes.MSG_PVP_LOG_DATA, log);
            }
        }
    }

    /**
     * The death of a creature that no player has claimed: same decay timer and MonsterMoveStop as a melee kill,
     * without XP. A second call (death script that dies again) is ignored.
     */
    public static void finishEffectDeath(World world, GameMap m, Creature c, Unit killer) {
        if (c.corpseExpireAtMs > 0 || c.corpseRemoved) {
            return;
        }
        stopAttackers(world, m, c);
        sendPartyKillLog(responsiblePlayer(world, killer), c);
        byte[] stop = world.combat.creatureDied(c, killer, world.nowMs(),
                new CreatureCasts(world, m));
        Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
        if (killer instanceof Player p) {
            Broadcaster.toPlayer(p, Opcodes.SMSG_MONSTER_MOVE, stop);
        }
        DbScripts.start(world, m, DbScriptStore.CREATURE_DEATH, c.entry, c, killer);
        world.companions.onWorldBodyDied(world, c);
        EvadeService.hatersMoveOn(world, m, c, new CreatureCasts(world, m));
    }

    /** Non-melee kill: Combat death bookkeeping, then {@link #onCreatureKilled}. */
    public static void onCreatureKilledBySpell(World world, Player p, Creature c) {
        GameMap m = world.map(c.mapId, p.instanceId);
        stopAttackers(world, m, c);
        world.combat.creatureDied(c, p, world.nowMs(), new CreatureCasts(world, m));
        onCreatureKilled(world, p, c);
    }

    /** Unit::RemoveAllAttackers: whoever swings at the dead one stops, and its client hears so whatever did the killing. */
    static void stopAttackers(World world, GameMap m, Creature dead) {
        for (Player p : m.players()) {
            if (p != null && p.victim == dead.guid) {
                world.combat.attackStop(p);
                Broadcaster.nearbyAndSelf(m, p, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP,
                        CombatPackets.encodeAttackStop(p.guid, dead.guid, !p.alive()));
            }
        }
    }

    /** Creature::Kill without a player tapper — StopMoving + corpse VALUES, no XP. */
    public static void onCreatureKilledByNpc(World world, Creature killer, Creature victim, GameMap m) {
        world.companions.onWorldBodyDied(world, victim);
        byte[] stop = victim.motion.stop(victim);
        if (stop != null) {
            Broadcaster.nearby(m, victim, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
        }
        byte[] atkStop = CombatPackets.encodeAttackStop(killer.guid, victim.guid, false);
        Broadcaster.nearby(m, victim, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP, atkStop);
        sendCorpseValues(m, victim);
        DbScripts.start(world, m, DbScriptStore.CREATURE_DEATH, victim.entry, victim, null);
        org.tbc.world.ai.EventAi.SpellCast sink = new CreatureCasts(world, m);
        if (killer.victim == 0) {
            EvadeService.retargetOrEvadeAfterLostUnit(world, m, killer, victim, sink);
        }
        EvadeService.hatersMoveOn(world, m, victim, sink);
    }

    /** Unit::Kill — SMSG_PARTYKILLLOG raw responsible player + raw victim. */
    static void sendPartyKillLog(Player responsible, Creature victim) {
        if (responsible == null || victim == null || responsible.guid == victim.guid) {
            return;
        }
        WowBuffer data = new WowBuffer(16);
        data.putU64(responsible.guid);
        data.putU64(victim.guid);
        byte[] log = data.array();
        Broadcaster.toPlayer(responsible, Opcodes.SMSG_PARTYKILLLOG, log);
        if (responsible.group == null) {
            return;
        }
        for (Player m : responsible.group.members) {
            if (m != null && m.guid != responsible.guid && m.isAtGroupRewardDistance(victim)) {
                Broadcaster.toPlayer(m, Opcodes.SMSG_PARTYKILLLOG, log);
            }
        }
    }

    static Player responsiblePlayer(World world, Unit killer) {
        if (killer instanceof Player p) {
            return p;
        }
        if (killer instanceof Creature c) {
            long owner = c.masterGuid();
            if (owner == 0) {
                owner = c.getGuid(UpdateFields.UNIT_FIELD_CREATEDBY);
            }
            return owner == 0 || world == null ? null : world.maps.playerByGuid(owner);
        }
        return null;
    }

    static void sendCorpseValues(GameMap m, Creature c) {
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session == null) {
                continue;
            }
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                    i -> i == UpdateFields.UNIT_DYNAMIC_FLAGS ? CorpseLoot.dynamicFlagsFor(c, pl) : c.values[i],
                    UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_DYNAMIC_FLAGS,
                    UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1,
                    UpdateFields.UNIT_FIELD_FLAGS));
            pl.session.send(upd.opcode(), upd.payload());
        }
    }

    private static void rewardKill(World world, Player killer, Creature victim) {
        Player tapper = victim.taggedBy != 0 ? world.maps.playerByGuid(victim.taggedBy) : null;
        if (tapper == null) {
            tapper = killer;
        }
        if (tapper.group != null) {
            rewardGroupAtKill(world, victim, tapper);
            return;
        }
        if (org.tbc.world.companion.CompanionService.companionCount(tapper) > 0) {
            rewardCompanionPair(world, tapper, victim);
            return;
        }
        giveXp(tapper, XpFormulas.gain(tapper, victim), victim, 1.0f);
        applyReputation(tapper, victim, 1);
        PetExperience.kill(world, tapper, victim);
    }

    private static void rewardCompanionPair(World world, Player owner, Creature victim) {
        giveXp(owner, XpFormulas.gain(owner, victim), victim, 1.0f);
        applyReputation(owner, victim, 1);
        companionXp(world, owner, victim);
        PetExperience.kill(world, owner, victim);
    }

    /** Companions learn from a kill as their player does, alone or in a group with other players. */
    private static void companionXp(World world, Player owner, Creature victim) {
        for (var c : owner.companions) {
            if (c == null || c.snapshot() == null) {
                continue;
            }
            int xp = XpFormulas.gain(c.snapshot(), victim);
            if (xp > 0) {
                world.companions.awardXp(world, owner, c, xp);
            }
        }
    }

    /** Group::RewardGroupAtKill: who lives and is near. */
    private static java.util.Set<Player> sharers(Player tapper, Creature victim) {
        java.util.LinkedHashSet<Player> near = new java.util.LinkedHashSet<>();
        if (tapper.group == null) {
            near.add(tapper);
            return near;
        }
        for (Player m : tapper.group.members) {
            if (m != null && m.alive() && m.isAtGroupRewardDistance(victim)) {
                near.add(m);
            }
        }
        if (tapper.alive() && tapper.isAtGroupRewardDistance(victim)) {
            near.add(tapper);
        }
        return near;
    }

    private static void rewardGroupAtKill(World world, Creature victim, Player tapper) {
        java.util.Set<Player> near = sharers(tapper, victim);
        for (Player m : near) {
            giveXp(m, XpFormulas.gain(m, victim), victim, 1.0f);
            applyReputation(m, victim, tapper.instanceId != 0 ? 1 : 1f / near.size());
            PetExperience.kill(world, m, victim);
            companionXp(world, m, victim);
        }
    }

    /** Player::RewardReputation. Companions stay out of it: they earn experience only. */
    private static void applyReputation(Player p, Creature victim, float share) {
        ReputationGains.kill(p, victim.entry, victim.level, share, Broadcaster.sink(p));
    }

    /** Player::GiveXP with what the client has to see of it; {@code victim} is null when it was not a kill. */
    public static void giveXp(Player p, int amount, Creature victim, float groupRate) {
        int[] changed = p.experience.giveXp(amount, victim, groupRate);
        if (changed.length > 0 && p.session != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, changed));
            p.session.send(upd.opcode(), upd.payload());
            org.tbc.world.classless.ClasslessPowerAddon.pushIfPowerFields(p.session, changed);
            org.tbc.world.classless.ClasslessPowerAddon.pushStatsIfDinged(p.session, changed);
        }
    }
}
