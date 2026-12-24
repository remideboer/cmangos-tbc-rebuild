package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/** CMaNGOS AttackStart / DetectOrAttack — SMSG_ATTACKSTART + TARGET/FLAGS VALUES. */
public final class EngageService {
    private EngageService() {}

    /** A creature that joins the fight by itself does not take over the target the player is already hitting. */
    public static void creatureStarts(World world, Creature c, Player p) {
        if (c.react == Creature.REACT_PASSIVE) {
            return;
        }
        Creature current = p == null ? null : world.map(p.mapId, p.instanceId).creatures.get(p.victim);
        boolean busy = current != null && current != c && current.alive();
        creatureVsPlayer(world, c, p, busy);
    }

    /** CMaNGOS AttackStart + SMSG_ATTACKSTART to nearby (combat-log.md). */
    public static void creatureVsPlayer(World world, Creature c, Player p) {
        creatureVsPlayer(world, c, p, false);
    }

    /** A hostile spell starts the fight, not the auto-attack: that would break the Polymorph it just put on. */
    static void spellStarts(World world, Creature c, Player p) {
        creatureVsPlayer(world, c, p, true);
    }

    /** @param keepTarget the player goes on hitting what it was hitting, or nothing */
    private static void creatureVsPlayer(World world, Creature c, Player p, boolean keepTarget) {
        if (c == null || p == null || !c.alive() || !p.alive() || p.taxiRide != null) {
            return;
        }
        boolean fresh = !c.inCombat;
        GameMap m = world.map(p.mapId, p.instanceId);
        float ox = c.x;
        float oy = c.y;
        long swingsAt = p.victim;
        byte[] stopMove = world.combat.startAttack(p, c, world.nowMs());
        if (keepTarget) {
            p.victim = swingsAt;
            if (swingsAt != 0) {
                p.setGuid(UpdateFields.UNIT_FIELD_TARGET, swingsAt);
            }
        }
        if (c.x != ox || c.y != oy) {
            m.reindex(c, ox, oy);
        }
        if (stopMove != null) {
            Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stopMove);
        }
        if (!fresh) {
            return;
        }
        if (c.eventAi != null) {
            c.eventAi.onAggro(c, p, new CreatureCasts(world, m));
        }
        if (c.script != null) {
            c.script.aggro();
        }
        byte[] you = world.combat.encodeAttackStart(p.guid, c.guid);
        byte[] them = world.combat.encodeAttackStart(c.guid, p.guid);
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        boolean hunterShot = world.spells.hasAutoRepeat(p.guid);
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                if (!hunterShot && !keepTarget) {
                    pl.session.send(Opcodes.SMSG_ATTACKSTART, you);
                }
                if (c.strikes()) {
                    pl.session.send(Opcodes.SMSG_ATTACKSTART, them);
                }
                pl.session.send(vis.opcode(), vis.payload());
            }
        }
    }

    /** Guard / faction NPC DetectOrAttack a hostile creature (CMaNGOS AttackStart). */
    public static void creatureVsCreature(World world, Creature attacker, Creature victim) {
        if (attacker == null || victim == null || attacker == victim || !attacker.alive() || !victim.alive()
                || attacker.react == Creature.REACT_PASSIVE) {
            return;
        }
        if (attacker.isCritter() || victim.isCritter()) {
            return;
        }
        if (attacker.inCombat && attacker.victim == victim.guid) {
            return;
        }
        boolean fresh = !attacker.inCombat;
        GameMap m = world.mapContaining(attacker);
        float ox = attacker.x;
        float oy = attacker.y;
        byte[] stopMove = world.combat.startAttack(attacker, victim, world.nowMs());
        if (attacker.x != ox || attacker.y != oy) {
            m.reindex(attacker, ox, oy);
        }
        if (stopMove != null) {
            Broadcaster.nearby(m, attacker, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stopMove);
        }
        if (!fresh) {
            return;
        }
        if (attacker.eventAi != null) {
            attacker.eventAi.onAggro(attacker, victim, new CreatureCasts(world, m));
        }
        byte[] atk = world.combat.encodeAttackStart(attacker.guid, victim.guid);
        byte[] def = world.combat.encodeAttackStart(victim.guid, attacker.guid);
        var visAtk = UpdateBuilder.maybeCompress(UpdateBuilder.values(attacker,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        var visVic = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        if (attacker.meleeEnabled) {
            Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                    Opcodes.SMSG_ATTACKSTART, atk, world::playerByGuid);
        }
        // Same rule as creatureVsPlayer hunterShot: a companion hunter in Auto Shot keeps its ranged pose.
        if (!victim.rangedAutoShot && victim.strikes()) {
            Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                    Opcodes.SMSG_ATTACKSTART, def, world::playerByGuid);
        }
        Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                visAtk.opcode(), visAtk.payload(), world::playerByGuid);
        Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                visVic.opcode(), visVic.payload(), world::playerByGuid);
    }
}
