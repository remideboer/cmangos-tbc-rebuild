package org.tbc.world.world;

import org.tbc.world.ai.NpcEvents;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The first moment of a fight: sets the target and the flags on both sides and tells the clients (CMaNGOS
 * Unit::Attack, SMSG_ATTACKSTART).
 *
 * <p>Changes when: a fight starts in another way for the client. Who may attack whom is in {@code Combat}, who else
 * joins in {@link Allies}.
 * <p>Works with: {@link Broadcaster} and {@link UpdateBuilder} (tell the clients), {@link NpcEvents} (what a creature
 * says at the start), {@link CreatureCasts} (what its AI does at the start).
 */
public final class EngageService {
    private EngageService() {}

    /** A creature that joins the fight by itself does not take over the enemy the player is already busy with. */
    public static void creatureStarts(World world, Creature c, Player p) {
        if (c.react == Creature.REACT_PASSIVE) {
            return;
        }
        Creature current = p == null ? null : foe(world, p);
        boolean busy = current != null && current != c;
        start(world, c, p, false, !busy);
    }

    /**
     * Whom companions help {@code p} against, while there is a fight with it. Null once it is dead or went home: then
     * another enemy counts (D-118).
     */
    public static Creature foe(World world, Player p) {
        Creature c = world.map(p.mapId, p.instanceId).creatures.get(p.foeGuid());
        boolean fights = c != null && c.alive() && !c.evading && !c.playsDead && (p.victim != 0 || c.inCombat);
        return fights ? c : null;
    }

    /** CMaNGOS AttackStart + SMSG_ATTACKSTART to nearby (combat-log.md). The player does not start to swing. */
    public static void creatureVsPlayer(World world, Creature c, Player p) {
        start(world, c, p, false, true);
    }

    /** CMSG_ATTACKSWING, or what does the same: the player goes for a creature that was not in a fight. */
    public static void playerStarts(World world, Creature c, Player p) {
        start(world, c, p, true, true);
    }

    /** An ability such as Sinister Strike turns on the auto-attack; a Fireball does not. */
    static void abilityStarts(World world, Creature c, Player p, int spellId) {
        start(world, c, p, world.spells.rules.enablesAutoAttack(spellId), true);
    }

    /** A hostile spell without damage starts the fight and nothing else: companions keep off a Polymorph. */
    static void spellStarts(World world, Creature c, Player p) {
        start(world, c, p, false, false);
    }

    /**
     * @param swing  the player auto-attacks {@code c} from now on; else it goes on with what it was hitting, or nothing
     * @param assist companions help against {@code c}
     */
    private static void start(World world, Creature c, Player p, boolean swing, boolean assist) {
        if (c == null || p == null || !c.alive() || !p.alive() || p.taxiRide != null) {
            return;
        }
        boolean fresh = !c.inCombat;
        GameMap m = world.map(p.mapId, p.instanceId);
        float ox = c.x;
        float oy = c.y;
        long swingsAt = p.victim;
        long target = p.getGuid(UpdateFields.UNIT_FIELD_TARGET);
        byte[] stopMove = world.combat.startAttack(p, c, world.nowMs());
        if (!swing) {
            p.victim = swingsAt;
            p.setGuid(UpdateFields.UNIT_FIELD_TARGET, target);
        }
        if (assist) {
            p.engagedGuid = c.guid;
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
        begins(world, m, c, p);
        byte[] you = CombatPackets.encodeAttackStart(p.guid, c.guid);
        byte[] them = CombatPackets.encodeAttackStart(c.guid, p.guid);
        var vis = UpdateBuilder.maybeCompress(UpdateBuilder.values(c,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        boolean hunterShot = world.spells.hasAutoRepeat(p.guid);
        for (Player pl : m.nearbyPlayers(c, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                if (swing && !hunterShot) {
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
        GameMap m = world.maps.mapContaining(attacker);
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
        begins(world, m, attacker, victim);
        byte[] atk = CombatPackets.encodeAttackStart(attacker.guid, victim.guid);
        byte[] def = CombatPackets.encodeAttackStart(victim.guid, attacker.guid);
        var visAtk = UpdateBuilder.maybeCompress(UpdateBuilder.values(attacker,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        var visVic = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim,
                UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FLAGS));
        if (attacker.meleeEnabled) {
            Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                    Opcodes.SMSG_ATTACKSTART, atk, world.maps::playerByGuid);
        }
        // Same rule as creatureVsPlayer hunterShot: a companion hunter in Auto Shot keeps its ranged pose.
        if (!victim.rangedAutoShot && victim.strikes()) {
            Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                    Opcodes.SMSG_ATTACKSTART, def, world.maps::playerByGuid);
        }
        Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                visAtk.opcode(), visAtk.payload(), world.maps::playerByGuid);
        Broadcaster.messageToSet(m, attacker, victim, GameMap.VISIBILITY,
                visVic.opcode(), visVic.payload(), world.maps::playerByGuid);
    }

    /** The scripts of {@code c} hear of the enemy, whether that is a player, a companion or another NPC. */
    private static void begins(World world, GameMap m, Creature c, Unit enemy) {
        NpcEvents.aggro(c, enemy, new CreatureCasts(world, m));
        if (c.script != null) {
            c.script.aggro();
        }
    }
}
