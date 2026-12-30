package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-853 to 855: what a character discovers is named at once and stays on its world map. */
class ExploredAreasTest {
    private static final int WESTBROOK = 120;
    /** Bit 31 of its number: the database keeps it without a sign. */
    private static final int WESTBROOK_FLAG = 4 * 32 + 31;
    private static final int NAMELESS = 121;
    private static final int NAMELESS_FLAG = 4 * 32 + 2;
    private static final int FIELD = UpdateFields.PLAYER_EXPLORED_ZONES_1 + 4;

    private DbPool chars;
    private World world;
    private long guid;

    @BeforeEach
    void open() throws Exception {
        chars = new DbPool("jdbc:h2:mem:explored_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", "explored-test");
        CharacterDb.create(chars);
        start();
        guid = world.characters.create(1, "Scout", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid;
    }

    @AfterEach
    void close() {
        chars.close();
    }

    private void start() {
        if (world != null) {
            world.characters.flushSaves();
        }
        world = new World(null, null, null, chars);
        world.areas.add(WESTBROOK, 12, WESTBROOK_FLAG, 7);
        world.areas.add(NAMELESS, 12, NAMELESS_FLAG, 0);
    }

    private WowClientDouble enter() {
        WowClientDouble c = new WowClientDouble();
        c.connect(new Account(1, "ACCOUNT1", new byte[40], 0, 1, "Win", "x86"));
        c.login(world, guid);
        return c;
    }

    private void walkInto(WowClientDouble c, int area) {
        c.clear();
        WowBuffer b = new WowBuffer(4);
        b.putU32(area);
        c.handle(world, Opcodes.CMSG_ZONEUPDATE, b.array());
    }

    /** TP-SL34-853: the client says "Discovered: Westbrook Garrison" once, and the character gains 25 XP. */
    @Test
    void aNewAreaIsNamedOnce() {
        WowClientDouble c = enter();
        int xp = c.session().player().experience.xp;
        walkInto(c, WESTBROOK);
        byte[] said = c.payload(Opcodes.SMSG_EXPLORATION_EXPERIENCE);
        assertEquals(WESTBROOK, WowClientDouble.u32le(said, 0));
        assertEquals(25, WowClientDouble.u32le(said, 4));
        assertEquals(xp + 25, c.valuesField(guid, UpdateFields.PLAYER_XP), "the experience bar moves");
        walkInto(c, WESTBROOK);
        assertFalse(c.opcodes.contains(Opcodes.SMSG_EXPLORATION_EXPERIENCE));
        walkInto(c, NAMELESS);
        assertFalse(c.opcodes.contains(Opcodes.SMSG_EXPLORATION_EXPERIENCE), "a place without a level has no message");
    }

    /** TP-SL34-855: the 25 XP can complete a level; at level 70 the area is named without experience. */
    @Test
    void aDiscoveryCanCompleteALevelButGivesNothingAtTheTop() {
        WowClientDouble c = enter();
        Player p = c.session().player();
        p.experience.xp = p.getInt(UpdateFields.PLAYER_NEXT_LEVEL_XP) - 10;
        walkInto(c, WESTBROOK);
        assertEquals(2, p.level);
        assertEquals(15, p.experience.xp);
        assertTrue(c.opcodes.contains(Opcodes.SMSG_LEVELUP_INFO));

        world.areas.add(NAMELESS, 12, NAMELESS_FLAG, 7);
        p.level = Experience.MAX_LEVEL;
        walkInto(c, NAMELESS);
        assertEquals(0, WowClientDouble.u32le(c.payload(Opcodes.SMSG_EXPLORATION_EXPERIENCE), 4));
        assertEquals(15, p.experience.xp);
    }

    /** TP-SL34-854: after a restart of the server the map still shows it, and it is not discovered again. */
    @Test
    void theMapSurvivesARestart() {
        WowClientDouble c = enter();
        walkInto(c, WESTBROOK);
        walkInto(c, NAMELESS);
        c.session().logout(world, true);

        start();
        WowClientDouble again = enter();

        int known = 1 << 31 | 1 << 2;
        assertEquals(known, again.session().player().getInt(FIELD) & known);
        assertEquals(known, again.selfCreateValues().getOrDefault(FIELD, 0) & known, "the client gets it at login");
        walkInto(again, WESTBROOK);
        assertFalse(again.opcodes.contains(Opcodes.SMSG_EXPLORATION_EXPERIENCE));
        assertTrue(again.session().player().alive());
    }
}
