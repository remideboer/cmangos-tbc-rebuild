package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.Companion;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.TaxiNode;
import org.tbc.world.content.TaxiRoutes;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.TaxiFlight;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1030 to 1035: companions are there when a flight path ends. docs/features/companions-flight-paths.md */
class CompanionFlightTest extends NpcScriptFixture {
    private static final int BIRD = 900_100;
    private static final int FIRST = 901;
    private static final int SECOND = 902;
    private static final int KALIMDOR = 1;
    private static final int LEG = 640;
    private static final int LEG_MS = 20_000;
    private static final double BESIDE = 6;

    private Companion helper;
    private Companion second;

    @BeforeEach
    void setUp() {
        for (String name : List.of("Helper", "Second")) {
            world.characters.save(world.characters.create(client.session().account().id(), name, 1, 1, 0, 1, 1, 1, 1, 0,
                    world.objectMgr));
        }
        world.addSession(client.session());
        helper = companion("Helper");
        second = companion("Second");
        world.objectMgr.creatures.put(BIRD, new CreatureTemplate(BIRD, "Gryphon", 1147, 35, 1, 1, 0, "", "", 0));
        world.objectMgr.taxiRoutes.mounts(41, BIRD, BIRD);
        node(41, p.mapId, 0);
        node(42, p.mapId, LEG);
        node(43, p.mapId, 2 * LEG);
        leg(FIRST, 41, 42, 0);
        leg(SECOND, 42, 43, LEG);
    }

    private Companion companion(String name) {
        assertEquals("Companion summoned.", world.companions.summon(world, p, name));
        return Arrays.stream(p.companions).filter(Objects::nonNull).filter(c -> name.equals(c.snapshot().name)).findFirst()
                .orElseThrow();
    }

    private void node(int id, int mapId, float east) {
        world.objectMgr.taxiNodes.put(id, new TaxiNode(id, mapId, p.x + east, p.y, p.z, true, true));
    }

    private void leg(int path, int from, int to, float start) {
        world.objectMgr.taxiRoutes.put(new TaxiRoutes.Route(path, from, to, 0), List.of(
                new TaxiRoutes.Point(0, p.mapId, p.x + start, p.y, p.z),
                new TaxiRoutes.Point(1, p.mapId, p.x + start + LEG, p.y, p.z)));
    }

    private Creature body(Companion c) {
        return c.worldBody();
    }

    private void assertBeside(Companion c) {
        assertSame(body(c), world.map(p.mapId, p.instanceId).creatures.get(body(c).guid), "on the map");
        assertTrue(body(c).distance2d(p) <= BESIDE, body(c).distance2d(p) + " yards away");
    }

    /** TP-SL34-1030: off the map in the air, beside the owner at the landing, and following again. */
    @Test
    void theyLandWithTheirOwner() {
        assertTrue(TaxiFlight.byPath(world, p, FIRST));
        client.clear();
        run(5_000);
        for (Companion c : List.of(helper, second)) {
            assertNull(world.map(p.mapId, p.instanceId).creatures.get(body(c).guid), "not left behind, nor in the air");
        }
        run(LEG_MS);
        assertNull(p.taxiRide);
        assertBeside(helper);
        assertBeside(second);
        assertTrue(client.session().hasSeen(body(helper).guid));
        assertFalse(body(helper).isMounted());
        client.heartbeat(world, p.x + 15, p.y, p.z, p.o);
        run(5_000);
        assertBeside(helper);
    }

    /** TP-SL34-1031: a flight with a stop in between is one journey. */
    @Test
    void aStopInBetweenDoesNotMatter() {
        float x = p.x;
        assertTrue(TaxiFlight.byNodes(world, p, npc(35, 2), List.of(41, 42, 43)));
        run(2 * LEG_MS + 3_000);
        assertEquals(x + 2 * LEG, p.x, 0.1);
        assertBeside(helper);
        assertBeside(second);
    }

    /** TP-SL34-1032: who logs out in the air finds them saved at the destination. */
    @Test
    void loggingOutInTheAirSavesThemAtTheDestination() {
        float x = p.x;
        assertTrue(TaxiFlight.byPath(world, p, FIRST));
        run(5_000);
        Player saved = helper.snapshot();
        client.session().logout(world, true);
        assertEquals(x + LEG, saved.x, BESIDE);
    }

    /** TP-SL34-1033: a flight that ends on another map takes them through the loading screen. */
    @Test
    void theyComeAlongToAnotherMap() {
        node(42, KALIMDOR, 0);
        assertTrue(TaxiFlight.byPath(world, p, FIRST));
        run(LEG_MS + 3_000);
        assertEquals(KALIMDOR, p.mapId);
        client.handle(world, Opcodes.MSG_MOVE_WORLDPORT_ACK, new byte[0]);
        run(500);
        assertSame(helper, companionNamed("Helper"));
        assertBeside(helper);
        assertBeside(second);
    }

    private Companion companionNamed(String name) {
        return Arrays.stream(p.companions).filter(Objects::nonNull).filter(c -> name.equals(c.snapshot().name)).findFirst()
                .orElse(null);
    }

    /** TP-SL34-1034: the dead stay where they lie, and one sent home in the air is gone. */
    @Test
    void whoIsDeadOrSentHomeDoesNotLand() {
        body(second).setHealth(0);
        assertTrue(TaxiFlight.byPath(world, p, FIRST));
        run(5_000);
        world.companions.dismiss(world, p, 0);
        run(LEG_MS);
        assertNull(companionNamed("Helper"));
        assertNull(world.map(p.mapId, p.instanceId).creatures.get(body(helper).guid));
        assertTrue(body(second).distance2d(p) > LEG / 2f);
    }

    /** TP-SL34-1035: an enemy at the start forgets them. */
    @Test
    void theirEnemyStaysBehind() {
        Creature foe = npc(MONSTER, 20);
        world.engage(foe, body(helper));
        p.inCombat = false;
        assertTrue(TaxiFlight.byPath(world, p, FIRST));
        run(LEG_MS + 3_000);
        assertFalse(body(helper).inCombat);
        assertBeside(helper);
        assertTrue(foe.victim != body(helper).guid);
    }
}
