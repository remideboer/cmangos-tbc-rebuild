package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.EngageService;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-118: a companion helps against whoever attacks the player, also when the first enemy is dead, gone or out of reach. */
class CompanionSecondAttackerTest extends NpcScriptFixture {
    private static final int HEAL = 75_171;
    private static final int TAUNT = 75_172;
    private static final int TOUGH = 1_000_000;
    /** East of here nobody can walk, as in a lake or on a ledge. */
    private static final float SHORE = 8f;

    private boolean bridge;
    private float shoreX;

    @BeforeEach
    void water() {
        world.addSession(client.session());
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 1, 0, 1_000, 1_000, 40f, 1_500, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(TAUNT, SpellEngine.EFFECT_ATTACK_ME, 0, 1, 0, 0, 0, 5f, 0, 0, 10_000, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        shoreX = p.x + SHORE;
        world.pathFinder(PathFinder.requiring(new Shore()));
    }

    @Test
    @DisplayName("TP-SL34-1352: two murlocs attack; when the companion has killed one, it goes for the other")
    void afterTheFirstItHelpsAgainstTheSecond() {
        Creature first = attacker(2f);
        Creature second = attacker(3f);
        first.setHealth(1);
        Creature body = summon("Helpera").worldBody();
        run(3_000);
        assertFalse(first.alive(), "the companion killed it, the player did nothing");
        client.clear();
        run(4_000);
        assertEquals(second.guid, body.victim);
        assertTrue(second.health() < TOUGH, "it strikes");
        assertTrue(packets(Opcodes.SMSG_ATTACKSTOP).size() <= 1, "the client is not told to stop on every step");
    }

    @Test
    @DisplayName("TP-SL34-1352: nor does it wait for an enemy that gave up and went home")
    void anEnemyThatWentHomeIsForgotten() {
        Creature first = attacker(2f);
        Creature second = attacker(3f);
        Creature body = summon("Helpera").worldBody();
        run(500);
        assertEquals(first.guid, body.victim);
        world.combat.evade(first);
        first.react = Creature.REACT_PASSIVE;
        run(3_000);
        assertTrue(first.alive() && !first.evading);
        assertEquals(second.guid, body.victim);
        assertFalse(first.inCombat, "nobody fetches it");
    }

    @Test
    @DisplayName("TP-SL34-1353: one enemy cannot be reached: it fights the other, without going to and fro")
    void anEnemyOutOfReachDoesNotKeepItBusy() {
        Creature far = shooter(25f);
        Creature near = attacker(3f);
        Creature body = summon("Helpera").worldBody();
        run(2_000);
        assertEquals(near.guid, body.victim);
        client.clear();
        for (int i = 0; i < 200; i++) {
            run(100);
            assertEquals(near.guid, body.victim, "after " + i + " steps");
        }
        assertTrue(near.health() < TOUGH);
        assertEquals(TOUGH, far.health());
        assertEquals(p.x + 25f, far.x, 0.1f, "it stood there all the time");
        assertEquals(0, starts(body), "one fight for the client");
    }

    @Test
    @DisplayName("TP-SL34-1353: the same when the player strikes at the one out of reach")
    void alsoWhenThePlayerStrikesAtIt() {
        Creature far = shooter(25f);
        Creature near = attacker(3f);
        Creature body = summon("Helpera").worldBody();
        hit(far);
        run(3_000);
        assertEquals(near.guid, body.victim);
    }

    @Test
    @DisplayName("TP-SL34-1353: the enemy can be reached later: first the fight it is in, then that one")
    void whoComesWithinReachIsNext() {
        Creature far = shooter(25f);
        Creature near = attacker(3f);
        Creature body = summon("Helpera").worldBody();
        run(2_000);
        bridge = true;
        for (int i = 0; i < 60; i++) {
            run(100);
            assertEquals(near.guid, body.victim, "it finishes what it is doing");
        }
        near.setHealth(1);
        run(12_000);
        assertFalse(near.alive());
        assertEquals(far.guid, body.victim);
        assertTrue(far.health() < TOUGH, "it got there");
    }

    @Test
    @DisplayName("TP-SL34-1353: when the player turns to another enemy, it goes along")
    void anotherEnemyOfThePlayerGoesFirst() {
        shooter(25f);
        attacker(3f);
        Creature body = summon("Helpera").worldBody();
        run(2_000);
        Creature third = attacker(4f);
        hit(third);
        run(1_000);
        assertEquals(third.guid, body.victim);
    }

    @Test
    @DisplayName("TP-SL34-1353: a tank does not wait below an enemy of the healer that it cannot get to")
    void aTankPassesItOverToo() {
        Creature near = attacker(3f);
        Companion healer = summon("Helpera", HEAL);
        healer.setRole(CompanionRole.HEALER);
        Companion tank = summon("Helperb", TAUNT);
        tank.setRole(CompanionRole.TANK);
        Creature far = shooter(18f);
        healer.worldBody().motion.moveIdle();
        far.threatManager.reset();
        far.threatManager.add(healer.worldBody(), 1_000_000_000f);
        far.victim = healer.worldBody().guid;
        run(2_000);
        client.clear();
        for (int i = 0; i < 100; i++) {
            run(100);
            assertEquals(near.guid, tank.worldBody().victim, "after " + i + " steps");
        }
        assertEquals(healer.worldBody().guid, far.victim, "it still shoots at the healer");
        bridge = true;
        run(4_000);
        assertEquals(1, casts(tank.worldBody(), TAUNT), "as soon as there is a way it takes that enemy away");
        assertEquals(tank.worldBody().guid, far.victim);
    }

    @Test
    @DisplayName("TP-SL34-1354: on Stay it defends where it stands and does not go for the one out of reach; passive it does nothing")
    void ordersGoFirst() {
        Creature far = shooter(25f);
        Companion stays = summon("Helpera");
        Companion passive = summon("Helperb");
        stays.pet().commandState = PetHandlerBar.COMMAND_STAY;
        passive.pet().reactState = PetHandlerBar.REACT_PASSIVE;
        float x = stays.worldBody().x;
        Creature near = attacker(3f);
        run(6_000);
        assertEquals(near.guid, stays.worldBody().victim, "beside it, it defends");
        assertTrue(Math.abs(stays.worldBody().x - x) < 5f, "and does not walk to the other");
        assertEquals(0, passive.worldBody().victim);
        assertEquals(TOUGH, far.health());
    }

    @Test
    @DisplayName("TP-SL34-1354: a healer goes on healing")
    void aHealerHeals() {
        shooter(25f);
        Creature near = attacker(3f);
        Companion healer = summon("Helpera", HEAL);
        healer.setRole(CompanionRole.HEALER);
        p.setHealth(100_000);
        run(8_000);
        assertTrue(casts(healer.worldBody(), HEAL) >= 2, "seen by the client");
        assertEquals(TOUGH, near.health());
    }

    private long starts(Creature body) {
        return packets(Opcodes.SMSG_ATTACKSTART).stream().map(org.tbc.common.WowBuffer::new).filter(b -> b.getU64() == body.guid).count();
    }

    private Creature attacker(float away) {
        Creature c = npc(MONSTER, away);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, TOUGH);
        c.setHealth(TOUGH);
        EngageService.creatureStarts(world, c, p);
        c.threatManager.add(p, 1_000_000_000f);
        return c;
    }

    /** It attacks from where it stands, and does not give up. */
    private Creature shooter(float away) {
        Creature c = attacker(away);
        c.combatMovement = false;
        c.motion.moveIdle();
        return c;
    }

    private Companion summon(String name, int... spells) {
        Player alt = world.characters.create(ACC.id(), name, 1, spells.length == 0 ? 1 : Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0, world.objectMgr);
        for (int i = 0; i < spells.length; i++) {
            alt.spells.add(spells[i]);
            alt.actionButtons[i] = spells[i];
        }
        world.characters.save(alt);
        world.companions.summon(world, p, name);
        Companion c = null;
        for (Companion each : p.companions) {
            if (each != null && each.snapshot().name.equals(name)) {
                c = each;
            }
        }
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int at = i - PetHandlerBar.SPELL_SLOT_START;
            c.pet().actionBar[i] = at < spells.length ? spells[at] | PetHandler.ACT_ENABLED << 24 : 0;
        }
        for (Unit u : List.of(c.worldBody(), c.snapshot())) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100_000);
            u.setHealth(100_000);
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 100_000);
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, 100_000);
        }
        return c;
    }

    /** Straight ahead, but not past the shore. */
    private final class Shore implements NavQuery {
        @Override
        public boolean available(int mapId) {
            return true;
        }

        @Override
        public List<Waypoint> findPath(int mapId, float sx, float sy, float sz, float dx, float dy, float dz, boolean straightLine) {
            return List.of(new Waypoint(bridge ? dx : Math.min(dx, shoreX), dy, dz));
        }

        @Override
        public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius, double angle01, double dist01) {
            return List.of();
        }
    }
}
