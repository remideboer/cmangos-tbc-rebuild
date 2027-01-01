package org.tbc.world.companion;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.NavQuery;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.PetHandler;
import org.tbc.world.session.TaxiHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.vmap.VMapFixture;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-250 (D-31): a companion walks around the hill or wall that hides the enemy. */
class CompanionApproachTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int HEAL = 75_161;
    private static final int WOUNDED = 3_500;
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float WALL = X + 4f;
    private static final float PREY = X + 8f;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    private World world;
    private Sink sink;
    private Player owner;
    private Creature body;
    private Creature mob;
    private Creature friend;
    private int searches;

    @BeforeEach
    void aWallBetween() throws IOException {
        writeWmo(VMapFixture.HAS_BOUND);
        Path conf = dataDir.resolve("test.conf");
        Files.writeString(conf, "DataDir = \"" + dataDir.toString().replace('\\', '/') + "\"\n");
        world = new World(Conf.load(conf, null), null, null, null);
        sink = login();
        owner = sink.session.player();
        owner.relocate(X, Y, 0f, 0f);
    }

    @Test
    void theWarriorWalksAroundAndSwings() {
        summon(Player.CLASS_WARRIOR, 0);
        way(around(7f));
        think(200);
        assertTrue(sink.count(TaxiHandler.MONSTER_MOVE_NORMAL) > 0, "the client sees it run");
        assertTrue(body.x > WALL, "it stands on the enemy's side: x=" + body.x);
        assertTrue(mob.health() < mob.maxHealth(), "and it hits");
    }

    @Test
    void theMageCastsAsSoonAsItSeesTheEnemy() {
        summon(Player.CLASS_MAGE, SpellEngine.FIREBALL);
        way(around(7f));
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(sink.ops.contains(Opcodes.SMSG_SPELL_START), "not through the wall");
        think(200);
        assertTrue(sink.ops.contains(Opcodes.SMSG_SPELL_START));
        assertTrue(body.distance2d(mob) > 3f, "it stopped where it could see the enemy");
    }

    @Test
    void withoutAWayItStaysWithItsOwner() {
        summon(Player.CLASS_WARRIOR, 0);
        way(List.of());
        think(20);
        assertStays();
        assertTrue(searches <= 4, "it does not search on every step: " + searches);
    }

    @Test
    void aWayThatEndsTooEarlyIsNotTaken() {
        summon(Player.CLASS_WARRIOR, 0);
        way(List.of(new Waypoint(X, Y + 7f, 0f)));
        think(20);
        assertStays();
    }

    @Test
    @DisplayName("TP-SL34-1370: behind a rock without a way around, while the owner stands beside the enemy: it is there after three seconds")
    void besideTheOwnerBehindTheRock() throws IOException {
        // A rock is a doodad: it blocks a step and not the sight of the owner.
        writeWmo(VMapFixture.HAS_BOUND | 1);
        world = new World(Conf.load(dataDir.resolve("test.conf"), null), null, null, null);
        sink = login();
        owner = sink.session.player();
        owner.relocate(X, Y, 0f, 0f);
        summon(Player.CLASS_WARRIOR, 0);
        way(List.of());
        owner.relocate(WALL + 0.8f, Y, 0f, 0f);
        mob.victim = owner.guid;
        owner.inCombat = true;
        think(40);
        assertTrue(body.x < WALL, "not yet: " + body.x);
        assertEquals(mob.maxHealth(), mob.health());
        think(60);
        assertTrue(body.x > WALL, "it stands at: " + body.x);
        assertTrue(mob.health() < mob.maxHealth(), "and it hits");
    }

    @Test
    void anExpeditionIsNotUndertaken() {
        summon(Player.CLASS_WARRIOR, 0);
        way(around(60f));
        think(20);
        assertStays();
    }

    @Test
    @DisplayName("TP-SL34-1159: a healer walks to where it sees the wounded friend, and heals there")
    void theHealerWalksToAHiddenFriend() {
        healerWithHiddenFriend();
        way(around(7f));
        CompanionBehavior.tick(world, owner, 50);
        assertFalse(sink.ops.contains(Opcodes.SMSG_SPELL_START), "not through the wall");
        think(200);
        assertTrue(sink.count(TaxiHandler.MONSTER_MOVE_NORMAL) > 0, "the client sees it run");
        assertTrue(sink.ops.contains(Opcodes.SMSG_SPELL_START));
        assertTrue(friend.health() > WOUNDED + 500, "healed: " + friend.health());
        assertTrue(body.distance2d(friend) > 3f, "it stopped where it could see the friend");
        assertFalse(sink.ops.contains(Opcodes.SMSG_ATTACKSTART));
    }

    @Test
    @DisplayName("TP-SL34-1159: a healer that has to stay does not walk to a hidden friend")
    void theHealerThatStaysDoesNotWalk() {
        healerWithHiddenFriend();
        way(around(7f));
        owner.companion.pet().commandState = PetHandlerBar.COMMAND_STAY;
        think(40);
        assertEquals(X, body.x, 0.01f);
    }

    @Test
    @DisplayName("TP-SL34-1158: a hidden friend does not keep a healer from the one it sees")
    void aHiddenFriendDoesNotCount() {
        healerWithHiddenFriend();
        way(List.of());
        // The hidden friend is worse off, so it would come first.
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        owner.setHealth(5_000);
        think(20);
        assertTrue(owner.health() > 5_500, "healed: " + owner.health());
    }

    /** The second companion lies wounded beyond the wall, where the enemy is. */
    private void healerWithHiddenFriend() {
        world.spells.catalog.putTemplate(HEAL, SpellEngine.EFFECT_HEAL, 0, 2, 10, 1_000, 1_000, 40f, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0);
        Player second = world.characters.create(ACC.id(), "Fallen", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(second);
        summon(Player.CLASS_PRIEST, HEAL);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Fallen"));
        owner.companions[0].setRole(CompanionRole.HEALER);
        owner.companions[0].pet().actionBar[3] = HEAL | PetHandler.ACT_ENABLED << 24;
        owner.companions[1].pet().reactState = PetHandlerBar.REACT_PASSIVE;
        owner.companions[1].pet().commandState = PetHandlerBar.COMMAND_STAY;
        friend = owner.companions[1].worldBody();
        friend.relocate(PREY + 1f, Y, 0f, 0f);
        friend.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        friend.setHealth(WOUNDED);
        mob.victim = friend.guid;
        sink.ops.clear();
        sink.moves.clear();
    }

    private void assertStays() {
        assertEquals(0L, body.victim);
        assertTrue(body.x < WALL && Math.abs(body.y - Y) < 5f, "it stays: " + body.x + ", " + body.y);
    }

    private static List<Waypoint> around(float aside) {
        return List.of(new Waypoint(X, Y + aside, 0f), new Waypoint(PREY, Y + aside, 0f), new Waypoint(PREY, Y, 0f));
    }

    /** The mesh leads along {@code points}; from beyond the first corner the rest of them is left. */
    private void way(List<Waypoint> points) {
        world.pathFinder(PathFinder.requiring(new NavQuery() {
            @Override
            public boolean available(int mapId) {
                return true;
            }

            @Override
            public List<Waypoint> findPath(int mapId, float sx, float sy, float sz, float dx, float dy, float dz,
                    boolean straightLine) {
                searches++;
                if (sx > WALL && dx > WALL) {
                    return List.of(new Waypoint(dx, dy, dz));
                }
                return points;
            }

            @Override
            public List<Waypoint> randomPoint(int mapId, float hx, float hy, float hz, float radius, double angle01,
                    double dist01) {
                return List.of();
            }
        }));
    }

    private void think(int steps) {
        for (int i = 0; i < steps; i++) {
            world.advanceMs(50);
            CompanionBehavior.tick(world, owner, 50);
        }
    }

    private void writeWmo(int flags) throws IOException {
        float[] a = VMapFixture.internal(WALL, Y - 5f, -2f);
        float[] b = VMapFixture.internal(WALL, Y + 5f, -2f);
        float[] c = VMapFixture.internal(WALL, Y, 8f);
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        Files.write(dir.resolve("wall.wmo.vmo"), VMapFixture.model(
                new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]}, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(flags, 1, new float[3], 1f, LO, HI, "wall.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
    }

    private void summon(int playerClass, int spell) {
        Player alt = world.characters.create(ACC.id(), "Alt", 1, playerClass, 0, 1, 1, 1, 1, 0, world.objectMgr);
        if (spell != 0) {
            alt.spells.add(spell);
            alt.actionButtons[0] = spell;
            alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
            alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        }
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        body = owner.companion.worldBody();
        body.relocate(X, Y, 0f, 0f);
        mob = new Creature();
        mob.guid = 0xF1300000000000A1L;
        mob.applyTemplate(6, "Prey", 1, 7, 5000, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = PREY;
        mob.y = Y;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        owner.victim = mob.guid;
        sink.ops.clear();
        sink.moves.clear();
    }

    private Sink login() {
        Sink s = new Sink();
        WorldSession session = new WorldSession(s, ACC.id());
        session.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        session.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        s.session = session;
        return s;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> moves = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            if (opcode == Opcodes.SMSG_MONSTER_MOVE) {
                moves.add(payload);
            }
        }

        @Override
        public void close() {
        }

        /** Packed guid, position and spline id come before the kind of move. */
        long count(int kind) {
            return moves.stream().filter(m -> {
                WowBuffer b = new WowBuffer(m);
                b.getPackedGuid();
                for (int i = 0; i < 4; i++) {
                    b.getU32();
                }
                return b.getU8() == kind;
            }).count();
        }
    }
}
