package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionIdentityTransfer;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * D-107: the action bars after Play, as the 8606 client draws them. The client keeps its bars through a loading
 * screen and skips a button that is 0 or a spell that the character does not know (client-re/notes/ui-glue.md,
 * {@code 005ef060}), so {@link #enterWorld} does the same.
 */
class CompanionSwapActionBarTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86");
    private static final int BUTTONS = 132;
    private static final int KIND = 0xF0000000;
    private static final int MACRO = 0x40000000;
    private static final int ITEM = 0x80000000;
    private static final int HEROIC_STRIKE = 78;
    private static final int FIREBALL = 133;
    private static final int FROST_ARMOR = 168;

    private World world;
    private WowClientDouble client;
    private Player main;
    /** What the client holds per slot. It survives a loading screen, and only the character screen empties it. */
    private int[] bars = new int[BUTTONS];

    @BeforeEach
    void warriorWithAMageBeside() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        main = create("Barwar", 1);
        Player mage = create("Barmage", 8);
        buttons(main, new int[][]{{0, HEROIC_STRIKE}, {1, 117 | ITEM}, {2, MACRO | 5}, {40, HEROIC_STRIKE}});
        buttons(mage, new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}});
        client.login(world, main.guid);
        enterWorld();
        main = client.session().player();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, main, "Barmage", 0));
    }

    /** TP-SL34-1303. */
    @Test
    void afterPlayTheBarsShowOnlyTheButtonsOfTheCompanion() {
        play();
        assertEquals("Barmage", client.session().player().name);
        assertArrayEquals(layout(new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}}), shown());
    }

    /** TP-SL34-1304. */
    @Test
    void afterPlayingBackTheBarsShowOnlyTheButtonsOfTheMain() {
        play();
        play();
        assertEquals("Barwar", client.session().player().name);
        assertArrayEquals(
                layout(new int[][]{{0, HEROIC_STRIKE}, {1, 117 | ITEM}, {2, MACRO | 5}, {40, HEROIC_STRIKE}}), shown());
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
        assertEquals(0, shown()[40]);
    }

    /** TP-SL34-1306. */
    @Test
    void aChangeAfterPlayIsKeptForThatCharacterOnly() {
        play();
        client.setActionButton(world, 7, FROST_ARMOR);
        play();
        assertEquals(0, shown()[7]);
        play();
        assertArrayEquals(layout(new int[][]{{0, FIREBALL}, {5, FROST_ARMOR}, {7, FROST_ARMOR}}), shown());
        assertEquals(0, client.session().player().actionButtons[40], "an empty button is saved as empty");
    }

    /** TP-SL34-1307. */
    @Test
    void anOrdinaryLoginSendsAnEmptyButtonAsZero() {
        assertEquals(0, WowClientDouble.u32le(client.payload(Opcodes.SMSG_ACTION_BUTTONS), 3 * 4));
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
        enterWorld();
    }

    /** The client takes the buttons over when its own character appears. */
    private void enterWorld() {
        byte[] sent = client.payload(Opcodes.SMSG_ACTION_BUTTONS);
        Set<Integer> known = knownSpells();
        for (int slot = 0; slot < BUTTONS; slot++) {
            int button = WowClientDouble.u32le(sent, slot * 4);
            if ((button & KIND) != 0 || known.contains(button)) {
                bars[slot] = button;
            }
        }
    }

    /** What the player sees: a macro that the client does not have is an empty button. */
    private int[] shown() {
        int[] seen = bars.clone();
        for (int slot = 0; slot < BUTTONS; slot++) {
            if ((seen[slot] & KIND) == MACRO && seen[slot] != (MACRO | 5)) {
                seen[slot] = 0;
            }
        }
        return seen;
    }

    private Set<Integer> knownSpells() {
        byte[] p = client.payload(Opcodes.SMSG_INITIAL_SPELLS);
        int count = (p[1] & 0xFF) | (p[2] & 0xFF) << 8;
        Set<Integer> known = new HashSet<>();
        for (int i = 0; i < count; i++) {
            known.add((p[3 + i * 4] & 0xFF) | (p[4 + i * 4] & 0xFF) << 8);
        }
        return known;
    }
}
