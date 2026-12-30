package org.tbc.world;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** HunterBeastControlSpells: grant 1515/6991/2641/1462/883 when on; never unlearn when off. */
class HunterBeastControlTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int[] BEAST = {
            HunterBeastControl.TAME_BEAST,
            HunterBeastControl.FEED_PET,
            HunterBeastControl.DISMISS_PET,
            HunterBeastControl.BEAST_LORE,
            HunterBeastControl.CALL_PET
    };

    @BeforeEach
    void defaultsOn() {
        HunterBeastControl.reset();
    }

    @AfterEach
    void restore() {
        HunterBeastControl.reset();
    }

    @Test
    void createWhenHunterAndSettingOnShouldKnowBeastControlSpells() {
        World world = World.inMemory();
        Player hunter = world.characters.create(ACC.id(), "Hunt", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        for (int id : BEAST) {
            assertTrue(hunter.spells.contains(id), "missing " + id);
        }
        assertTrue(hunter.skills.skillValue(50) >= 1,
                "Beast Mastery 50 must be active so Call Pet / Tame stay usable");
    }

    @Test
    void loginWhenHunterShouldSendBeastControlSpellsInInitialSpells() {
        World world = World.inMemory();
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Hunt", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        Set<Integer> known = initialSpellIds(sink);
        for (int id : BEAST) {
            assertTrue(known.contains(id), "INITIAL_SPELLS missing " + id);
        }
        assertTrue(s.player().skills.skillValue(50) >= 1);
    }

    @Test
    void createWhenHunterAndSettingOffShouldNotGrantBeastControlSpells() {
        World world = World.inMemory();
        HunterBeastControl.setEnabled(false);
        Player hunter = world.characters.create(ACC.id(), "Hunt", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        for (int id : BEAST) {
            assertFalse(hunter.spells.contains(id), "granted " + id);
        }
    }

    @Test
    void createWhenWarriorShouldNotGainBeastControlSpells() {
        World world = World.inMemory();
        Player warrior = world.characters.create(ACC.id(), "War", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        for (int id : BEAST) {
            assertFalse(warrior.spells.contains(id), "warrior got " + id);
        }
    }

    @Test
    void createWhenHeroShouldNotGainBeastControlSpells() {
        World world = World.inMemory();
        Player hero = world.characters.create(ACC.id(), "Hero", 1, 6, 0, 1, 1, 1, 1, 0, world.objectMgr);
        for (int id : BEAST) {
            assertFalse(hero.spells.contains(id), "hero got " + id);
        }
    }

    @Test
    void loginWhenExistingHunterAndSettingOnShouldAddMissingBeastControlSpells() {
        World world = World.inMemory();
        HunterBeastControl.setEnabled(false);
        Sink sink = loginHunter(world, "Hunt");
        for (int id : BEAST) {
            assertFalse(sink.session.player().spells.contains(id));
        }
        world.characters.setOnline(sink.session.player(), false);
        HunterBeastControl.setEnabled(true);
        Sink again = relog(world, sink.session.player().guid);
        for (int id : BEAST) {
            assertTrue(again.session.player().spells.contains(id), "login missing " + id);
        }
    }

    @Test
    void toggleOnWhenHunterInWorldShouldSendLearnedSpell() {
        World world = World.inMemory();
        HunterBeastControl.setEnabled(false);
        Sink sink = loginHunter(world, "Hunt");
        world.tick(50);
        sink.clear();
        HunterBeastControl.setEnabled(true);
        world.tick(50);
        assertTrue(sink.ops.contains(Opcodes.SMSG_LEARNED_SPELL));
        Set<Integer> learned = learnedSpellIds(sink);
        for (int id : BEAST) {
            assertTrue(sink.session.player().spells.contains(id), "live missing " + id);
            assertTrue(learned.contains(id), "no LEARNED_SPELL " + id);
        }
    }

    @Test
    void toggleOffWhenHunterKnowsBeastControlShouldKeepSpells() {
        World world = World.inMemory();
        Sink sink = loginHunter(world, "Hunt");
        HunterBeastControl.setEnabled(false);
        world.tick(50);
        for (int id : BEAST) {
            assertTrue(sink.session.player().spells.contains(id), "unlearned " + id);
        }
    }

    @Test
    void summonWhenHunterCompanionAndSettingOnShouldGrantBeastControlSpells() {
        World world = World.inMemory();
        HunterBeastControl.setEnabled(false);
        Sink owner = login(world, 1, 1, "Owner");
        world.characters.create(ACC.id(), "Hunt", 3, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, world.objectMgr);
        HunterBeastControl.setEnabled(true);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner.session.player(), "Hunt"));
        Player snap = owner.session.player().companion.snapshot();
        for (int id : BEAST) {
            assertTrue(snap.spells.contains(id), "companion missing " + id);
        }
    }

    @Test
    void confReloadWhenFileTurnsOnShouldGrantOnlineHunter(@TempDir Path dir) throws Exception {
        Path conf = dir.resolve("mangosd.conf");
        Files.writeString(conf, "HunterBeastControlSpells = 0\n");
        HunterBeastControl.setEnabled(false);
        World world = new World(Conf.load(conf, null), null, null, null);
        HunterBeastControl.watchConf(conf);
        Sink sink = loginHunter(world, "Hunt");
        world.tick(50);
        for (int id : BEAST) {
            assertFalse(sink.session.player().spells.contains(id));
        }
        sink.clear();
        Files.writeString(conf, "HunterBeastControlSpells = 1\n");
        world.tick(50);
        for (int id : BEAST) {
            assertTrue(sink.session.player().spells.contains(id), "reload missing " + id);
        }
        assertTrue(sink.ops.contains(Opcodes.SMSG_LEARNED_SPELL));
    }

    private static Sink loginHunter(World world, String name) {
        return login(world, 3, Player.CLASS_HUNTER, name);
    }

    private static Sink login(World world, int race, int clazz, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, race, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.clear();
        sink.session = s;
        return sink;
    }

    private static Sink relog(World world, long guid) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, 1);
        s.injectAccount(ACC);
        WowBuffer g = new WowBuffer(8);
        g.putU64(guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.session = s;
        return sink;
    }

    private static Set<Integer> initialSpellIds(Sink sink) {
        Set<Integer> ids = new HashSet<>();
        byte[] payload = sink.last.get(Opcodes.SMSG_INITIAL_SPELLS);
        if (payload == null) {
            return ids;
        }
        WowBuffer in = new WowBuffer(payload);
        in.getU8();
        int count = in.getU16();
        for (int i = 0; i < count; i++) {
            ids.add(in.getU16());
            in.getU16();
        }
        return ids;
    }

    private static Set<Integer> learnedSpellIds(Sink sink) {
        Set<Integer> ids = new HashSet<>();
        for (int i = 0; i < sink.ops.size(); i++) {
            if (sink.ops.get(i) == Opcodes.SMSG_LEARNED_SPELL) {
                ids.add(new WowBuffer(sink.payloads.get(i)).getU32());
            }
        }
        return ids;
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        WorldSession session;

        void clear() {
            ops.clear();
            payloads.clear();
            last.clear();
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload);
            last.put(opcode, payload);
        }

        @Override
        public void close() {
        }
    }
}
