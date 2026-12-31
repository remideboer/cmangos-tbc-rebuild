package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Statement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CMaNGOS Player::LoadFromDB — invalid saved coordinates → RelocateToHomebind, so a character
 * saved in the void (x=-8.2e22) logs in at its hearth instead of falling forever; a saved
 * ghost (PLAYER_FLAGS_GHOST) logs in still dead.
 */
class CharacterStorePositionTest {
    private static final float VOID_X = -8.23932e22f;
    private static final float VOID_Y = -50713.7f;
    private static final float VOID_Z = -3.28652e37f;

    @Test
    void loadWhenSnapshotPositionInvalidShouldRelocateToHomebind() {
        World world = World.inMemory();
        Player p = world.characters.create(1, "Bevoid", 10, 8, 0, 1, 1, 1, 1, 0, world.objectMgr);
        p.mapId = 1;
        p.relocate(VOID_X, VOID_Y, VOID_Z, 3.4f);
        world.characters.save(p);
        Player loaded = world.characters.load(1, p.guid, world.objectMgr);
        assertAtHomebind(p, loaded);
    }

    @Test
    void loadWhenSnapshotPositionValidShouldKeepIt() {
        World world = World.inMemory();
        Player p = world.characters.create(1, "Bevalid", 10, 8, 0, 1, 1, 1, 1, 0, world.objectMgr);
        p.relocate(10381.6f, -6399.23f, 38.5306f, 3.74f);
        world.characters.save(p);
        Player loaded = world.characters.load(1, p.guid, world.objectMgr);
        assertEquals(10381.6f, loaded.x, 0.01f);
        assertEquals(-6399.23f, loaded.y, 0.01f);
    }

    @Test
    void loadWhenSqlPositionInvalidShouldRelocateToHomebind() throws Exception {
        String url = "jdbc:h2:mem:void_pos_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "void-pos-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Dude", 10, 8, 0, 1, 1, 1, 1, 0, mgr);
            store.save(p);
            try (Connection c = chars.get(); Statement st = c.createStatement()) {
                st.execute("UPDATE player_character SET map_id = 1, x = " + VOID_X + ", y = " + VOID_Y
                        + ", z = " + VOID_Z);
            }
            Player loaded = new CharacterStore(chars).load(1, p.guid, mgr);
            assertAtHomebind(p, loaded);
        }
    }

    /** Player::_LoadHomeBind: the inn the player chose, not the start place of the race, after a restart too. */
    @Test
    void theChosenInnSurvivesARestart() throws Exception {
        String url = "jdbc:h2:mem:inn_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "inn-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Guest", 1, 8, 0, 1, 1, 1, 1, 0, mgr);
            p.setHomebindToLocation(0, 87, -9462.7f, 16.2f, 57f);
            store.save(p);

            Player loaded = new CharacterStore(chars).load(1, p.guid, mgr);

            assertEquals(87, loaded.bindZone);
            assertEquals(-9462.7f, loaded.bindX, 0.01f);
            assertEquals(16.2f, loaded.bindY, 0.01f);
            assertEquals(57f, loaded.bindZ, 0.01f);
        }
    }

    /** Player::LoadFromDB reads playerFlags; a ghost saved to SQL loads as a ghost. */
    @Test
    void loadWhenSqlRowIsGhostShouldRestoreGhost() throws Exception {
        String url = "jdbc:h2:mem:ghost_flag_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "ghost-flag-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Beghost", 10, 8, 0, 1, 1, 1, 1, 0, mgr);
            p.setGhost(true);
            store.save(p);
            Player loaded = new CharacterStore(chars).load(1, p.guid, mgr);
            assertTrue(loaded.ghost);
            assertEquals(Player.PLAYER_FLAGS_GHOST,
                    loaded.getInt(UpdateFields.PLAYER_FLAGS) & Player.PLAYER_FLAGS_GHOST);

            // The character list shows a ghost too.
            CharacterStore enumStore = new CharacterStore(chars);
            Player listed = enumStore.enumAccount(1, mgr).stream()
                    .filter(c -> c.guid == p.guid)
                    .findFirst()
                    .orElseThrow();
            assertTrue(listed.ghost);
        }
    }

    private static void assertAtHomebind(Player saved, Player loaded) {
        assertEquals(saved.bindMap, loaded.mapId);
        assertEquals(saved.bindX, loaded.x, 0.01f);
        assertEquals(saved.bindY, loaded.y, 0.01f);
        assertEquals(saved.bindZ, loaded.z, 0.01f);
    }
}
