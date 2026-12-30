package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.AreaTrigger;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL10-043..046 — no dungeon asks for a level or a raid group. FR-INS-003, spec/05-domain/instances-and-pvp.md */
class DungeonAccessTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int TRIGGER = 90_001;
    private static final int DEADMINES = 36;
    private static final int RAMPARTS = 543;
    private static final int NORMAL_ONLY = 9_101;
    private static final int HEROIC_ONLY = 9_102;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void loginAtLevelOneWithoutAGroup() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        p = login(client, "Reckless");
        client.clear();
    }

    /** TP-SL10-043: Hellfire Ramparts, Shadow Labyrinth, Magisters' Terrace, Molten Core, Karazhan, Black Temple, Sunwell. */
    @ParameterizedTest
    @ValueSource(ints = {RAMPARTS, 555, 585, 409, 532, 564, 580})
    void enterWhenLevelOneAndAloneShouldLetThePlayerIn(int map) {
        enter(map);
        assertNotEquals(0, p.instanceId);
        assertTrue(client.saw(Opcodes.SMSG_NEW_WORLD));
        assertFalse(client.saw(Opcodes.SMSG_TRANSFER_ABORTED));
        assertFalse(client.saw(Opcodes.SMSG_AREA_TRIGGER_MESSAGE));
        assertFalse(client.saw(Opcodes.SMSG_RAID_GROUP_ONLY));
    }

    /** TP-SL10-044 */
    @Test
    void heroicWhenBelowSeventyShouldBeSetAndGiveTheHeroicDungeon() {
        spawns(RAMPARTS);
        client.setDungeonDifficulty(world, 1);
        assertEquals(1, WowClientDouble.u32le(client.payload(Opcodes.MSG_SET_DUNGEON_DIFFICULTY), 0));
        enter(RAMPARTS);
        assertTrue(has(HEROIC_ONLY));
        assertFalse(has(NORMAL_ONLY));
    }

    /** TP-SL10-045 */
    @Test
    void heroicWhenSetByTheLeaderShouldReachMembersOfEveryLevel() {
        WowClientDouble other = new WowClientDouble();
        other.connect(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"));
        login(other, "Follower");
        client.groupInvite(world, "Follower");
        other.groupAccept(world);
        other.clear();
        client.setDungeonDifficulty(world, 1);
        assertEquals(1, WowClientDouble.u32le(other.payload(Opcodes.MSG_SET_DUNGEON_DIFFICULTY), 0));
    }

    /** TP-SL10-046: a dungeon from before the expansion has one difficulty. */
    @Test
    void enterWhenHeroicButTheDungeonHasNoneShouldGiveTheNormalDungeon() {
        spawns(DEADMINES);
        client.setDungeonDifficulty(world, 1);
        enter(DEADMINES);
        assertTrue(has(NORMAL_ONLY));
        assertFalse(has(HEROIC_ONLY));
    }

    /** TP-SL34-915: the portrait menu reads the first number of MSG_SET_DUNGEON_DIFFICULTY. */
    @Test
    void loginWhenHeroicWasChosenShouldShowHeroicOutsideAnyDungeon() {
        client.setDungeonDifficulty(world, 1);
        world.characters.save(p);
        client.clear();
        client.login(world, p.guid);
        assertEquals(1, WowClientDouble.u32le(client.payload(Opcodes.MSG_SET_DUNGEON_DIFFICULTY), 0));
        assertEquals(0, WowClientDouble.u32le(client.payload(Opcodes.SMSG_INSTANCE_DIFFICULTY), 0));
    }

    /** TP-SL34-916: a companion that joins later does not turn heroic off. */
    @Test
    void joinWhenTheLeaderChoseHeroicShouldGiveTheGroupTheHeroicDungeon() {
        spawns(RAMPARTS);
        client.setDungeonDifficulty(world, 1);
        WowClientDouble other = new WowClientDouble();
        other.connect(new Account(2, "OTHER", new byte[40], 0, 1, "Win", "x86"));
        login(other, "Follower");
        other.clear();
        client.groupInvite(world, "Follower");
        other.groupAccept(world);
        assertEquals(1, WowClientDouble.u32le(other.payload(Opcodes.MSG_SET_DUNGEON_DIFFICULTY), 0));
        byte[] list = client.payload(Opcodes.SMSG_GROUP_LIST);
        assertEquals(1, list[list.length - 1]);
        enter(RAMPARTS);
        assertTrue(has(HEROIC_ONLY));
        assertFalse(has(NORMAL_ONLY));
    }

    private Player login(WowClientDouble as, String name) {
        int account = as.session().account().id();
        Player created = world.characters.create(account, name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        as.login(world, created.guid);
        Player in = as.session().player();
        assertEquals(1, in.level);
        return in;
    }

    private void spawns(int map) {
        for (int entry : new int[] {NORMAL_ONLY, HEROIC_ONLY}) {
            world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Guard", 100, 35, 100, 3, 0, "", "", 0));
            world.objectMgr.spawns.add(new Spawn(entry, entry, map, 5f, 5f, 5f, 0f).withMask(entry == NORMAL_ONLY ? 1 : 2));
        }
    }

    private boolean has(int entry) {
        return world.map(p.mapId, p.instanceId).creatures.values().stream().anyMatch(c -> c.entry == entry);
    }

    private void enter(int map) {
        world.objectMgr.areaTriggers.put(TRIGGER, new AreaTrigger(TRIGGER, map, 1f, 1f, 5f, 0f));
        client.areaTrigger(world, TRIGGER);
        client.worldportAck(world);
        assertEquals(map, p.mapId);
    }
}
