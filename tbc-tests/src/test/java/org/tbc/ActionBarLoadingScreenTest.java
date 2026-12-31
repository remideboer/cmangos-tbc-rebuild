package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.ClientActionBars;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionIdentityTransfer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The action bars after a loading screen, as the 8606 client draws them: after Play on a companion (D-107) and after
 * a teleport to another map (D-109).
 */
class ActionBarLoadingScreenTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int BUTTONS = ClientActionBars.BUTTONS;
    private static final int KIND = 0xF0000000;
    private static final int MACRO = 0x40000000;
    private static final int ITEM = 0x80000000;
    private static final int HEROIC_STRIKE = 78;
    private static final int FIREBALL = 133;
    private static final int FROST_ARMOR = 168;

    private World world;
    private WowClientDouble client;
    private Player main;
    private ClientActionBars bars;

    @BeforeEach
    void warriorWithAMageBeside() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        bars = new ClientActionBars(client, Set.of(MACRO | 5));
        main = create("Barwar", 1);
        Player mage = create("Barmage", 8);
        buttons(main, new int[][]{{0, HEROIC_STRIKE}, {1, 117 | ITEM}, {2, MACRO | 5}, {40, HEROIC_STRIKE}});
        buttons(mage, new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}});
        client.login(world, main.guid);
        bars.enterWorld();
        main = client.session().player();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, main, "Barmage", 0));
    }

    /** TP-SL34-1303. */
    @Test
    void afterPlayTheBarsShowOnlyTheButtonsOfTheCompanion() {
        play();
        assertEquals("Barmage", client.session().player().name);
        assertArrayEquals(layout(new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}}), bars.shown());
    }

    /** TP-SL34-1304. */
    @Test
    void afterPlayingBackTheBarsShowOnlyTheButtonsOfTheMain() {
        play();
        play();
        assertEquals("Barwar", client.session().player().name);
        assertArrayEquals(
                layout(new int[][]{{0, HEROIC_STRIKE}, {1, 117 | ITEM}, {2, MACRO | 5}, {40, HEROIC_STRIKE}}), bars.shown());
    }

    /** TP-SL34-1305. */
    @Test
    void aSpellThatTheCompanionNoLongerKnowsLeavesNoButtonOfTheMain() {
        world.companions.dismiss(world, main, 0);
        Player mage = world.characters.load(ACC.id(), guidOf("Barmage"), world.objectMgr);
        mage.actionButtons[40] = 10;
        world.characters.save(mage);
        world.companions.summon(world, main, "Barmage", 0);
        play();
        assertEquals(0, bars.shown()[40]);
    }

    /** TP-SL34-1306. */
    @Test
    void aChangeAfterPlayIsKeptForThatCharacterOnly() {
        play();
        bars.place(world, 7, FROST_ARMOR);
        play();
        assertEquals(0, bars.shown()[7]);
        play();
        assertArrayEquals(layout(new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}, {7, FROST_ARMOR}}), bars.shown());
        assertEquals(0, client.session().player().actionButtons[40], "an empty button is saved as empty");
    }

    /** TP-SL34-1307. */
    @Test
    void anOrdinaryLoginSendsAnEmptyButtonAsZero() {
        assertEquals(0, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTION_BUTTONS), 3 * 4));
    }

    /** TP-SL34-1308. */
    @Test
    void aButtonPlacedAfterLoginStaysAfterATeleportToAnotherMap() {
        bars.place(world, 0, ITEM | 117);
        bars.place(world, 7, HEROIC_STRIKE);
        toAnotherMap();
        assertEquals(ITEM | 117, bars.shown()[0]);
        assertEquals(HEROIC_STRIKE, bars.shown()[7]);
    }

    /** TP-SL34-1309. */
    @Test
    void aButtonDraggedOffStaysAwayAfterATeleportToAnotherMap() {
        bars.place(world, 40, 0);
        toAnotherMap();
        assertArrayEquals(layout(new int[][]{{0, HEROIC_STRIKE}, {1, 117 | ITEM}, {2, MACRO | 5}}), bars.shown());
    }

    private void toAnotherMap() {
        client.clear();
        Teleports.teleport(world, main, 1, 1f, 1f, 1f, 0f);
        client.worldportAck(world);
        assertEquals(1, main.mapId);
        assertTrue(client.saw(Opcodes.SMSG_NEW_WORLD));
        bars.enterWorld();
    }

    private Player create(String name, int clazz) {
        return world.characters.create(ACC.id(), name, 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
    }

    private long guidOf(String name) {
        return world.characters.enumAccount(ACC.id(), world.objectMgr).stream()
                .filter(c -> name.equals(c.name)).findFirst().orElseThrow().guid;
    }

    private void buttons(Player who, int[][] placed) {
        for (int[] button : placed) {
            if ((button[1] & KIND) == 0 && !who.spells.contains(button[1])) {
                who.spells.add(button[1]);
            }
        }
        System.arraycopy(layout(placed), 0, who.actionButtons, 0, BUTTONS);
        world.characters.save(who);
    }

    private static int[] layout(int[][] placed) {
        int[] all = new int[BUTTONS];
        for (int[] button : placed) {
            all[button[0]] = button[1];
        }
        return all;
    }

    private void play() {
        client.clear();
        assertEquals(CompanionIdentityTransfer.OK, CompanionIdentityTransfer.begin(world, client.session(), 0));
        client.worldportAck(world);
        bars.enterWorld();
    }
}
