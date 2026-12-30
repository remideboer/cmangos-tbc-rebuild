package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.Deviation;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.FlightPaths;
import org.tbc.world.content.GossipMenuItem;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.Spawn;
import org.tbc.world.content.TaxiNode;
import org.tbc.world.content.TaxiRoutes;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/all-flight-paths.md: what the flight map shows, with the setting on and off, and after a restart. */
class FlightPathsTest {
    private static final int HOME = 40;
    /** Bit 31 of its number: the database keeps it without a sign. */
    private static final int FAR = 64;
    private static final int NEUTRAL = 65;
    private static final int THEIRS = 66;
    private static final int QUEST = 67;
    private static final int ALLIANCE_START = 100;
    private static final int STAGING_AREA = 213;
    private static final int STORMWIND = 2;
    private static final int MASTER = 700_100;
    private static final int PATH = 9_001;
    private static final int MENU = 70_001;

    private DbPool chars;
    private World world;
    private WowClientDouble client;
    private Player p;
    private long guid;

    @BeforeEach
    void open() throws Exception {
        chars = new DbPool("jdbc:h2:mem:flight_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "flight-test");
        CharacterDb.create(chars);
        start();
        guid = world.characters.create(1, "Flyer", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid;
        enter();
    }

    @AfterEach
    void close() {
        Deviation.reset();
        CrossFaction.setEnabled(true);
        chars.close();
    }

    /** Four stops 1000 yards apart, each with a flight master, and a node of a quest without one. */
    private void start() {
        if (world != null) {
            world.characters.flushSaves();
        }
        world = new World(null, null, null, chars);
        stop(HOME, 0, true, false);
        stop(FAR, 1, true, false);
        stop(NEUTRAL, 2, true, true);
        stop(THEIRS, 3, false, true);
        world.objectMgr.taxiNodes.put(QUEST, new TaxiNode(QUEST, 0, 5_000, 500, 0, true, true));
        world.objectMgr.taxiRoutes.put(new TaxiRoutes.Route(PATH, HOME, FAR, 0), List.of(
                new TaxiRoutes.Point(0, 0, 5_000, 0, 0), new TaxiRoutes.Point(1, 0, 6_000, 0, 0)));
    }

    private void stop(int node, int place, boolean alliance, boolean horde) {
        float x = 5_000 + 1_000 * place;
        world.objectMgr.taxiNodes.put(node, new TaxiNode(node, 0, x, 0, 0, alliance, horde));
        world.objectMgr.creatures.put(MASTER + place, new CreatureTemplate(MASTER + place, "Master " + place, 1, 35, 100,
                1, Content.UNIT_NPC_FLAG_FLIGHTMASTER | Content.UNIT_NPC_FLAG_GOSSIP, "", "", 0));
        world.objectMgr.spawns.add(new Spawn(MASTER + place, MASTER + place, 0, x + 3, 0, 0, 0));
    }

    private void enter() {
        client = new WowClientDouble();
        client.connect(new Account(1, "ACCOUNT1", new byte[40], 0, 1, "Win", "x86"));
        client.login(world, guid);
        p = client.session().player();
    }

    /** The player walks up to the flight master of that stop. */
    private Creature master(int place) {
        Creature c = world.objectMgr.spawnCreature(MASTER + place, p.mapId, 5_003 + 1_000 * place, 0, 0, 0, world.scripts);
        p.relocate(c.x, c.y, c.z, 0);
        world.map(p.mapId, p.instanceId).add(c);
        client.clear();
        return c;
    }

    private void ask(int opcode, Creature master) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(master.guid);
        client.clear();
        client.handle(world, opcode, b.array());
    }

    private Set<Integer> map() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SHOWTAXINODES));
        b.skip(16);
        Set<Integer> nodes = new TreeSet<>();
        for (int i = 0; i < FlightPaths.WORDS * 32; i += 32) {
            int word = b.getU32();
            for (int bit = 0; bit < 32; bit++) {
                if ((word >>> bit & 1) != 0) {
                    nodes.add(i + bit + 1);
                }
            }
        }
        return nodes;
    }

    private int fly(Creature master, int from, int to) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(master.guid);
        b.putU32(from);
        b.putU32(to);
        client.clear();
        client.handle(world, Opcodes.CMSG_ACTIVATETAXI, b.array());
        return WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTIVATETAXIREPLY), 0);
    }

    /** TP-SL34-1022: every flight master of the own side and every neutral one, on the first visit. */
    @Test
    void theAnimalsKnowEveryWay() {
        Creature master = master(0);
        ask(Opcodes.CMSG_TAXINODE_STATUS_QUERY, master);
        assertEquals(1, client.payload(Opcodes.SMSG_TAXINODE_STATUS)[8], "no sign of a new path above the head");
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master);
        assertFalse(client.saw(Opcodes.SMSG_NEW_TAXI_PATH));
        assertEquals(Set.of(STORMWIND, HOME, FAR, NEUTRAL, ALLIANCE_START, STAGING_AREA), map());
        assertEquals(0, fly(master, HOME, FAR));
        assertTrue(client.saw(Opcodes.SMSG_MONSTER_MOVE));
    }

    /** TP-SL34-1023: with the setting off the map has what the character has found, and what it was born with. */
    @Test
    void withoutTheSettingAPathIsFoundByVisiting() {
        Deviation.ALL_FLIGHT_PATHS.set(false);
        Creature master = master(0);
        ask(Opcodes.CMSG_TAXINODE_STATUS_QUERY, master);
        assertEquals(0, client.payload(Opcodes.SMSG_TAXINODE_STATUS)[8]);
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master);
        assertTrue(client.saw(Opcodes.SMSG_NEW_TAXI_PATH));
        assertFalse(client.saw(Opcodes.SMSG_SHOWTAXINODES));
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master);
        assertEquals(Set.of(STORMWIND, HOME, ALLIANCE_START, STAGING_AREA), map());
        assertEquals(Content.ERR_TAXINOTVISITED, fly(master, HOME, FAR));
    }

    /** TP-SL34-1024: turning it off gives back exactly what the character has visited, also after a restart (D-72). */
    @Test
    void whatWasReallyVisitedIsKept() {
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master(1));
        assertTrue(map().contains(NEUTRAL));
        client.session().logout(world, true);

        start();
        Deviation.ALL_FLIGHT_PATHS.set(false);
        enter();
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master(1));
        assertFalse(client.saw(Opcodes.SMSG_NEW_TAXI_PATH), "this one was found before the restart");
        assertEquals(Set.of(STORMWIND, FAR, ALLIANCE_START, STAGING_AREA), map());
    }

    /** TP-SL34-1025: a flight master of the other side has no routes for this one, and says so. */
    @Test
    void theOtherSideDoesNotFlyYou() {
        Creature master = master(3);
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master);
        assertFalse(client.saw(Opcodes.SMSG_SHOWTAXINODES));
        assertTrue(new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8)
                .contains("Master 3 only flies for the Horde."));
        assertFalse(p.taxiKnown(FAR));
        assertFalse(p.taxiKnown(NEUTRAL), "a node a thousand yards away is not found here");
    }

    /** TP-SL34-1026: most flight masters have a menu; without the setting the first talk teaches the node, no menu (D-72). */
    @Test
    void aFlightMasterWithAMenuTeachesItsNodeToo() {
        for (int place = 0; place < 2; place++) {
            world.objectMgr.gossipMenuIds.put(MASTER + place, MENU);
        }
        world.objectMgr.gossipOptions.put(MENU, List.of(new GossipMenuItem(MENU, 0, 2, "Show me where I can fly.",
                Content.GOSSIP_OPTION_TAXIVENDOR, Content.UNIT_NPC_FLAG_FLIGHTMASTER, 0, 0, "", 0)));
        Deviation.ALL_FLIGHT_PATHS.set(false);
        Creature master = master(0);
        ask(Opcodes.CMSG_GOSSIP_HELLO, master);
        assertTrue(client.saw(Opcodes.SMSG_NEW_TAXI_PATH));
        assertFalse(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));
        ask(Opcodes.CMSG_GOSSIP_HELLO, master);
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));

        Deviation.reset();
        ask(Opcodes.CMSG_GOSSIP_HELLO, master(1));
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE), "with the setting the menu comes at once");
        assertTrue(p.taxiKnown(FAR), "and the visit is remembered");
    }

    /** TP-SL34-1027: a node from which only a spell flies never takes the place of the real one (D-73, Area 52). */
    @Test
    void theStartOfAQuestFlightIsNotAStop() {
        ObjectMgr mgr = world.objectMgr;
        mgr.taxiNodes.put(QUEST, new TaxiNode(QUEST, 0, 5_003, 0, 0, true, true));
        mgr.taxiRoutes.put(new TaxiRoutes.Route(PATH + 1, QUEST, FAR, 0), List.of());
        Creature master = master(0);
        assertEquals(QUEST, FlightPaths.stop(mgr, master, p.team));
        FlightPaths.leaveOutSpellFlights(mgr, Set.of(PATH + 1));
        assertEquals(HOME, FlightPaths.stop(mgr, master, p.team));
        ask(Opcodes.CMSG_TAXIQUERYAVAILABLENODES, master);
        assertFalse(map().contains(QUEST));
    }
}
