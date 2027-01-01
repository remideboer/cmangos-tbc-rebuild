package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.world.EngageService;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-125: a companion that cannot get to the last attacker, or that is shot at from far off, does not look on. */
class CompanionHeldUpTest extends NpcScriptFixture {
    private static final int TOUGH = 1_000_000;
    /** Behind the player the mesh has a hole: nobody gets out of it. */
    private static final float HOLE = 6f;

    private float holeX;
    private boolean nobodyGetsThere;

    @BeforeEach
    void coast() {
        world.addSession(client.session());
        holeX = p.x - HOLE;
        world.pathFinder(PathFinder.requiring(new Coast()));
    }

    @Test
    @DisplayName("TP-SL34-1370: in a hole without a way to the attacker it is beside the player after three seconds, and strikes")
    void outOfTheHole() {
        Creature foe = attacker(3f);
        Creature body = summon("Helpera").worldBody();
        into(body, holeX - 4f);
        client.clear();
        run(2_500);
        assertEquals(holeX - 4f, body.x, 0.1f, "first it looks for a way");
        assertEquals(TOUGH, foe.health());
        run(4_500);
        assertTrue(body.distance2d(p) < 5f);
        assertTrue(foe.health() < TOUGH, "it strikes");
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).stream().anyMatch(b -> movesAt(b, body, p.x)), "the client sees it there");
    }

    @Test
    @DisplayName("TP-SL34-1370: five murlocs attack, the fourth dies in the hole: it kills the fifth too")
    void theFifthMurloc() {
        List<Creature> murlocs = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Creature m = attacker(2f + i * 0.3f);
            m.setHealth(1);
            murlocs.add(m);
        }
        Creature body = summon("Helpera").worldBody();
        for (int s = 0; s < 60 && murlocs.stream().filter(Creature::alive).count() > 1; s++) {
            run(500);
        }
        Creature last = murlocs.stream().filter(Creature::alive).findFirst().orElseThrow();
        into(body, holeX - 20f);
        run(8_000);
        assertFalse(last.alive(), "the player did nothing");
    }

    @Test
    @DisplayName("TP-SL34-1371: it stays where it is when there is no way from the player either, and on Stay")
    void notWithoutReason() {
        Creature foe = attacker(15f);
        foe.combatMovement = false;
        Companion c = summon("Helpera");
        nobodyGetsThere = true;
        into(c.worldBody(), holeX - 4f);
        run(8_000);
        assertEquals(holeX - 4f, c.worldBody().x, 0.1f);
        nobodyGetsThere = false;
        c.pet().commandState = PetHandler.COMMAND_STAY;
        run(8_000);
        assertEquals(holeX - 4f, c.worldBody().x, 0.1f);
        assertEquals(TOUGH, foe.health());
        c.pet().commandState = PetHandler.COMMAND_FOLLOW;
        run(6_000);
        assertTrue(foe.health() < TOUGH);
    }

    @Test
    @DisplayName("TP-SL34-1372: an enemy that shoots from thirty yards is next once those nearby are dead; on Stay it is left alone")
    void theShooterFarOff() {
        Creature near = attacker(3f);
        Creature far = attacker(30f);
        far.combatMovement = false;
        far.motion.moveIdle();
        Companion c = summon("Helpera");
        c.pet().commandState = PetHandler.COMMAND_STAY;
        run(2_000);
        assertEquals(near.guid, c.worldBody().victim);
        near.setHealth(1);
        run(6_000);
        assertFalse(near.alive());
        assertEquals(0, c.worldBody().victim, "on Stay it does not run thirty yards");
        c.pet().commandState = PetHandler.COMMAND_FOLLOW;
        p.engagedGuid = 0;
        run(8_000);
        assertEquals(far.guid, c.worldBody().victim);
        assertTrue(far.health() < TOUGH);
    }

    @Test
    @DisplayName("TP-SL34-1372: it does not run to an enemy that is still on its way to the player")
    void whoComesIsAwaited() {
        Creature far = attacker(35f);
        far.motion.moveChase(p);
        p.engagedGuid = 0;
        Creature body = summon("Helpera").worldBody();
        run(500);
        assertEquals(0, body.victim);
        run(8_000);
        assertEquals(far.guid, body.victim);
        assertTrue(far.distance2d(p) < 8f, "it came to the player");
    }

    private void into(Creature body, float x) {
        float ox = body.x;
        float oy = body.y;
        body.motion.moveIdle();
        body.relocate(x, p.y, p.z, 0f);
        map.reindex(body, ox, oy);
    }

    private static boolean movesAt(byte[] packet, Creature body, float x) {
        WowBuffer b = new WowBuffer(packet);
        return b.getPackedGuid() == body.guid && Math.abs(b.getFloat() - x) < 0.5f;
    }

    private Creature attacker(float away) {
        Creature c = npc(MONSTER, away);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, TOUGH);
        c.setHealth(TOUGH);
        EngageService.creatureStarts(world, c, p);
        c.threatManager.add(p, 1_000_000_000f);
        return c;
    }

    private Companion summon(String name) {
        Player alt = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, name);
        Companion c = p.companions[0];
        for (Unit u : List.of(c.worldBody(), c.snapshot(), p)) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, TOUGH);
            u.setHealth(TOUGH);
        }
        return c;
    }

    /** Straight ahead, except out of the hole. */
    private final class Coast implements NavQuery {
        @Override
        public boolean available(int mapId) {
            return true;
        }

        @Override
        public List<Waypoint> findPath(int mapId, float sx, float sy, float sz, float dx, float dy, float dz, boolean straightLine) {
            boolean held = nobodyGetsThere || sx < holeX && dx > holeX;
            return List.of(held ? new Waypoint(sx, sy, sz) : new Waypoint(dx, dy, dz));
        }

        @Override
        public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius, double angle01, double dist01) {
            return List.of();
        }
    }
}
