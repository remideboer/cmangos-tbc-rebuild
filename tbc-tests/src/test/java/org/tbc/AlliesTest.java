package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.CreatureLinks;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.SpawnGroupRotation;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-845..851: enemies that stand together fight, go home and come back together. */
class AlliesTest extends NpcScriptFixture {
    private static final int FIRST = 880_001;
    private static final int RESPAWN_SECS = 300;
    private static final int AFTER_CALL = 2_300;
    private static final int FAR = 45;
    private static final int FRIENDLY = 35;

    /** TP-SL34-845: a friend beside the enemy joins two seconds after the pull; one further away does not. */
    @Test
    void theOneNextToItComesToHelp() {
        Creature pulled = still(PACK, 3);
        Creature beside = still(PACK, 9);
        Creature away = still(PACK, 25);
        hit(pulled);
        run(1_500);
        assertFalse(beside.inCombat, "it takes two seconds before anybody comes");
        run(1_000);
        assertTrue(attacksMe(beside));
        assertFalse(away.inCombat);
    }

    /** TP-SL34-846: creature_template.CallForHelp reaches further; an enemy of the enemy and a loner stay out of it. */
    @Test
    void aLoudOneIsHeardFurtherAway() {
        Creature pulled = still(PACK, 3);
        Creature hearing = still(PACK, 20);
        Creature other = still(MONSTER, 20);
        world.objectMgr.spawnGroups.links.callRange(pulled.entry, 18);
        hit(pulled);
        run(AFTER_CALL);
        assertTrue(attacksMe(hearing));
        assertFalse(other.inCombat);
    }

    @Test
    void aLonerDoesNotCall() {
        Creature pulled = still(PACK, 3);
        Creature beside = still(PACK, 9);
        pulled.extraFlags |= 0x800;
        hit(pulled);
        run(5_000);
        assertFalse(beside.inCombat);
    }

    /** TP-SL34-847: whoever fights next to an idle friend brings it in later on, but not while it is stunned. */
    @Test
    void aFightThatComesNearDrawsTheNextOneIn() {
        Creature pulled = still(PACK, 3);
        hit(pulled);
        run(3_000);
        Creature late = still(PACK, 9);
        pulled.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                pulled.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        run(1_500);
        assertFalse(late.inCombat, "a stunned one does not call");
        pulled.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                pulled.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_STUNNED);
        run(1_500);
        assertTrue(attacksMe(late));
    }

    /** TP-SL34-848: a group fights together however far apart, and its fallen are back when the last one goes home. */
    @Test
    void aGroupFightsTogetherAndIsWholeAgainAfterwards() {
        Creature one = spawn(FIRST, PACK, 3);
        Creature two = spawn(FIRST + 1, PACK, FAR);
        group(0x3, FIRST, FIRST + 1);
        hit(one);
        run(AFTER_CALL);
        assertTrue(attacksMe(two));
        kill(one);
        assertFalse(one.alive());
        world.enterEvadeMode(map, two, new CreatureCasts(world, map));
        run(20_000);
        assertEquals(one.corpseExpireAtMs, one.respawnAtMs, "it waits until the body is gone");
        one.corpseExpireAtMs = world.nowMs();
        one.respawnAtMs = world.nowMs();
        run(200);
        assertTrue(one.alive());
    }

    @Test
    void aMemberThatIsHeldBackDoesNotReturnWithTheGroup() {
        Creature one = spawn(FIRST, PACK, 3);
        Creature reserve = spawn(FIRST + 1, PACK, 6);
        group(0x3, FIRST, FIRST + 1);
        SpawnGroupRotation.makeDormant(reserve);
        hit(one);
        run(500);
        world.enterEvadeMode(map, one, new CreatureCasts(world, map));
        run(1_000);
        assertFalse(reserve.alive());
    }

    /** TP-SL34-849: linked creatures call their master and the other way round, whatever the distance. */
    @Test
    void aMasterAndItsGuardsShareAFight() {
        Creature master = spawn(FIRST, PACK, FAR);
        Creature guard = spawn(FIRST + 1, PACK, 3);
        Creature second = spawn(FIRST + 2, PACK, FAR + 20);
        link(guard, master, CreatureLinks.AGGRO_WITH_MASTER | CreatureLinks.MASTER_AGGRO_TOO);
        link(second, master, CreatureLinks.AGGRO_WITH_MASTER);
        hit(guard);
        run(AFTER_CALL);
        assertTrue(attacksMe(master));
        run(AFTER_CALL);
        assertTrue(attacksMe(second), "the master brings its other guard");
    }

    /** TP-SL34-850: what happens to the followers when their master goes home, dies or comes back. */
    @Test
    void theFollowersShareTheFateOfTheirMaster() {
        Creature master = spawn(FIRST, PACK, 3);
        Creature mortal = spawn(FIRST + 1, PACK, FAR);
        Creature leaving = spawn(FIRST + 2, PACK, FAR);
        Creature fallen = spawn(FIRST + 3, PACK, FAR);
        link(mortal, master, CreatureLinks.DIE_ON_DEATH);
        link(leaving, master, CreatureLinks.DESPAWN_ON_DEATH | CreatureLinks.RESPAWN_ON_RESPAWN);
        link(fallen, master, CreatureLinks.RESPAWN_ON_EVADE);
        run(200);
        kill(fallen);
        fallen.corpseExpireAtMs = world.nowMs();
        run(200);
        hit(master);
        run(500);
        world.enterEvadeMode(map, master, new CreatureCasts(world, map));
        run(200);
        assertTrue(fallen.alive());
        client.clear();
        kill(master);
        assertFalse(mortal.alive());
        assertFalse(mortal.corpseRemoved, "it lies there dead");
        assertTrue(leaving.corpseRemoved, "it is gone");
        assertTrue(packets(Opcodes.SMSG_DESTROY_OBJECT).size() > 0);
        master.corpseExpireAtMs = world.nowMs();
        master.respawnAtMs = world.nowMs();
        run(500);
        assertTrue(master.alive());
        assertTrue(leaving.alive(), "it is back with its master, long before its own time");
    }

    /** TP-SL34-851: a replacement appears only when its master is dead, a guard only when it lives. */
    @Test
    void aMasterDecidesWhoIsThere() {
        Creature master = spawn(FIRST, PACK, 3);
        Creature guard = spawn(FIRST + 1, PACK, FAR);
        link(guard, master, CreatureLinks.ONLY_WITH_LIVING_MASTER);
        Creature heir = spawn(FIRST + 2, PACK, FAR);
        link(heir, master, CreatureLinks.ONLY_WITH_DEAD_MASTER);
        kill(heir);
        due(heir);
        run(300);
        assertFalse(heir.alive());
        kill(guard);
        kill(master);
        due(guard);
        run(300);
        assertTrue(heir.alive());
        assertFalse(guard.alive());
        due(master);
        run(500);
        assertTrue(guard.alive());
    }

    /** TP-SL34-852: a bodyguard walks beside its master, stays out there after a fight and leaves with it. */
    @Test
    void aBodyguardWalksWithItsMaster() {
        Creature master = spawn(FIRST, FRIENDLY, 10);
        Creature guard = spawn(FIRST + 1, FRIENDLY, 13);
        link(guard, master, CreatureLinks.FOLLOWS | CreatureLinks.DESPAWN_ON_DESPAWN);
        run(3_000);
        assertEquals(p.x + 13, guard.x, 0.1, "nobody walks yet");
        client.clear();
        master.motion.moveWaypointOnce(List.of(new WaypointNode(p.x + 10, p.y + 1, p.z, 100f, 0, 0),
                new WaypointNode(p.x + 10, p.y + 30, p.z, 100f, 60_000, 0)));
        run(18_000);
        assertEquals(p.y + 30, master.y, 0.5);
        assertEquals(3, guard.distance2d(master), 1, "it keeps its distance");
        assertTrue(guard.y < master.y - 2, "and its place behind the master, who looked west before and north now: "
                + guard.y);
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).size() > 5);
        kill(master);
        master.corpseExpireAtMs = world.nowMs();
        run(300);
        assertTrue(guard.corpseRemoved);
    }

    /** TP-SL34-1117: a bodyguard who is spoken to stays behind, and catches up with its master afterwards. */
    @Test
    void aBodyguardWhoIsSpokenToCatchesUpLater() {
        Creature master = spawn(FIRST, FRIENDLY, 10);
        Creature guard = spawn(FIRST + 1, FRIENDLY, 13);
        guard.npcFlags = 1;
        link(guard, master, CreatureLinks.FOLLOWS);
        run(2_000);
        master.motion.moveWaypointOnce(List.of(new WaypointNode(p.x + 10, p.y + 1, p.z, 100f, 0, 0),
                new WaypointNode(p.x + 10, p.y + 40, p.z, 100f, 60_000, 0)));
        run(6_000);
        client.heartbeat(world, guard.x + 2, guard.y, guard.z, 0);
        client.gossipHello(world, guard.guid);
        float there = guard.y;
        run(6_000);
        assertEquals(there, guard.y, 0.01);
        assertTrue(master.y > there + 10);
        client.heartbeat(world, guard.x + 20, guard.y, guard.z, 0);
        run(15_000);
        assertEquals(3, guard.distance2d(master), 1);
    }

    private void due(Creature c) {
        c.corpseExpireAtMs = world.nowMs();
        c.respawnAtMs = world.nowMs();
    }

    private void kill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
    }

    private boolean attacksMe(Creature c) {
        return c.inCombat && c.victim == p.guid;
    }

    /** It does not start a fight by itself: it does not see further than its own nose. */
    private Creature still(int faction, float away) {
        Creature c = npc(faction, away);
        c.detectionRange = 0;
        return c;
    }

    private Creature spawn(int guid, int faction, float away) {
        int entry = guid - 800_000;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Ally " + entry, 1, faction, HEALTH, 1, 0,
                "", "", 0));
        Creature c = world.objectMgr.spawnCreature(new Spawn(guid, entry, p.mapId, p.x + away, p.y, p.z,
                (float) Math.PI, 0, 0, RESPAWN_SECS, RESPAWN_SECS), world.scripts);
        map.add(c);
        client.session().revealCreature(c, 0);
        return c;
    }

    private void link(Creature slave, Creature master, int flags) {
        world.objectMgr.spawnGroups.links.linkSpawn(slave.spawnId, master.spawnId, flags);
    }

    private void group(int flags, int... guids) {
        SpawnGroups groups = world.objectMgr.spawnGroups;
        SpawnGroups.Group g = groups.add(7_700, SpawnGroups.TYPE_CREATURE, 0);
        g.flags = flags;
        for (int guid : guids) {
            groups.addMember(g, guid, guid - 800_000, List.of());
        }
    }
}
