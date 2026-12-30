package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellLosRules;
import org.tbc.world.vmap.VMapFixture;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CMaNGOS Spell::CheckCast: a pet cast (TRIGGERED_NORMAL_COMBAT_CAST) fails with
 * SPELL_FAILED_LINE_OF_SIGHT when a WMO hides the target, unless the spell has
 * AttributesEx2 IGNORE_LOS. The companion then falls back to melee / follow.
 */
class CompanionCastLosTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final float X = -100f;
    private static final float Y = 200f;
    private static final float[] LO = {-1e5f, -1e5f, -1e5f};
    private static final float[] HI = {1e5f, 1e5f, 1e5f};

    @TempDir
    Path dataDir;

    @AfterEach
    void clearLosRules() {
        SpellLosRules.clear();
    }

    @Test
    void autoCastWhenPreyBehindWallShouldNotCast() throws IOException {
        writeWmo(wallBetween(X + 0.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonMage(world, owner);
        Creature mob = spawnPrey(world, owner, body, X + 8f);
        owner.victim = mob.guid;
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "no Fireball through a WMO");
    }

    @Test
    void autoCastWhenPreyInSightShouldCast() throws IOException {
        writeWmo(wallBetween(X + 50f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonMage(world, owner);
        Creature mob = spawnPrey(world, owner, body, X + 8f);
        owner.victim = mob.guid;
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "Fireball with clear sight");
    }

    @Test
    void autoCastWhenSpellIgnoresLosShouldCastThroughWall() throws IOException {
        writeWmo(wallBetween(X + 0.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonMage(world, owner);
        Creature mob = spawnPrey(world, owner, body, X + 8f);
        owner.victim = mob.guid;
        SpellLosRules.put(SpellEngine.FIREBALL, SpellLosRules.ATTR_EX2_IGNORE_LOS);
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "IGNORE_LOS spell casts through the WMO");
    }

    @Test
    void allyHealWhenOwnerBehindWallShouldNotCast() throws IOException {
        writeWmo(wallBetween(X + 0.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summonHealer(world, owner);
        owner.relocate(X + 8f, Y, 0f, 0f);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(50);
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertFalse(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "no Holy Light through a WMO");
    }

    @Test
    void allyHealWhenOwnerInSightShouldCast() throws IOException {
        writeWmo(wallBetween(X + 50f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        summonHealer(world, owner);
        owner.relocate(X + 8f, Y, 0f, 0f);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(50);
        sink.last.clear();

        CompanionBehavior.tick(world, owner, 50);

        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "Holy Light with clear sight");
    }

    /** D-86: its place is a yard to the left rear, and the wall stands half a yard behind the owner. */
    @Test
    void summonWithAWallBehindTheOwnerShouldPlaceTheBodyAtTheOwner() throws IOException {
        writeWmo(wallBetween(X - 0.5f));
        World world = worldWithVmaps();
        Player owner = login(world, "Owner").session.player();
        Creature body = summonAt(world, owner);
        assertEquals(X, body.x, 1e-3f);
        assertEquals(Y, body.y, 1e-3f);
        assertTrue(world.surfaces().lineOfSight().clear(body, owner));
    }

    @Test
    void summonOnOpenGroundShouldPlaceTheBodyBehindTheOwner() throws IOException {
        writeWmo(wallBetween(X - 5f));
        World world = worldWithVmaps();
        Player owner = login(world, "Owner").session.player();
        Creature body = summonAt(world, owner);
        assertTrue(body.x < X - 0.5f, "at " + body.x);
    }

    /** D-86: the owner fights on, and a healer three yards away behind a wall is brought back to heal. */
    @Test
    void healerBehindAWallShouldComeBackWhileTheOwnerFights() throws IOException {
        writeWmo(wallBetween(X + 1.5f));
        World world = worldWithVmaps();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Creature body = summonHealer(world, owner);
        body.relocate(X + 3f, Y, 0f, 0f);
        owner.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        owner.setHealth(50);
        owner.inCombat = true;
        sink.last.clear();

        for (int ms = 0; ms <= CompanionBehavior.FOLLOW_STUCK_MS + 500; ms += 100) {
            CompanionBehavior.tick(world, owner, 100);
            world.advanceMs(100);
        }

        assertTrue(world.surfaces().lineOfSight().clear(body, owner), "at " + body.x);
        assertTrue(sink.last.containsKey(Opcodes.SMSG_SPELL_START), "Holy Light");
    }

    private static Creature summonAt(World world, Player owner) {
        owner.relocate(X, Y, 0f, 0f);
        world.characters.save(world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr));
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        return owner.companion.worldBody();
    }

    private World worldWithVmaps() throws IOException {
        Path conf = dataDir.resolve("test.conf");
        Files.writeString(conf, "DataDir = \"" + dataDir.toString().replace('\\', '/') + "\"\n");
        return new World(Conf.load(conf, null), null, null, null);
    }

    private void writeWmo(float[] verts) throws IOException {
        Path dir = Files.createDirectories(dataDir.resolve("vmaps"));
        Files.write(dir.resolve("wall.wmo.vmo"), VMapFixture.model(verts, new int[]{0, 1, 2}));
        VMapFixture.tree(false, 1)
                .spawn(VMapFixture.HAS_BOUND, 1, new float[3], 1f, LO, HI, "wall.wmo").u32(0)
                .write(dir.resolve("000.vmtree"));
    }

    /** Vertical WMO in the plane world-x = wallX, covering the chest-height ray along +X. */
    private static float[] wallBetween(float wallX) {
        float[] a = VMapFixture.internal(wallX, Y - 4f, -2f);
        float[] b = VMapFixture.internal(wallX, Y + 4f, -2f);
        float[] c = VMapFixture.internal(wallX, Y, 6f);
        return new float[]{a[0], a[1], a[2], b[0], b[1], b[2], c[0], c[1], c[2]};
    }

    /** Mage alt with Fireball on the bar, body standing on the owner at (X, Y). */
    private static Creature summonMage(World world, Player owner) {
        owner.relocate(X, Y, 0f, 0f);
        Player alt = world.characters.create(ACC.id(), "Alt", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.FIREBALL);
        alt.actionButtons[0] = SpellEngine.FIREBALL;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Creature body = owner.companion.worldBody();
        body.relocate(X, Y, 0f, 0f);
        return body;
    }

    /** Paladin healer alt with Holy Light, body standing at (X, Y). */
    private static Creature summonHealer(World world, Player owner) {
        owner.relocate(X, Y, 0f, 0f);
        Player alt = world.characters.create(ACC.id(), "Healer", 1, Player.CLASS_PALADIN, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        alt.spells.add(SpellEngine.HOLY_LIGHT);
        alt.actionButtons[0] = SpellEngine.HOLY_LIGHT;
        alt.setInt(UpdateFields.UNIT_FIELD_POWER1, 2000);
        alt.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 2000);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Healer"));
        world.companions.setRole(owner, 0, CompanionRole.HEALER);
        Creature body = owner.companion.worldBody();
        body.relocate(X, Y, 0f, 0f);
        return body;
    }

    private static Creature spawnPrey(World world, Player owner, Creature body, float x) {
        Creature mob = new Creature();
        mob.guid = 0xF1300000000000A1L;
        mob.applyTemplate(6, "Prey", 1, 7, 5000, 1);
        mob.applyCombatStats(5f, 5f, 2000, 1.5f);
        mob.mapId = owner.mapId;
        mob.x = x;
        mob.y = body.y;
        mob.z = body.z;
        world.map(owner.mapId, owner.instanceId).creatures.put(mob.guid, mob);
        return mob;
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.session = s;
        return sink;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
