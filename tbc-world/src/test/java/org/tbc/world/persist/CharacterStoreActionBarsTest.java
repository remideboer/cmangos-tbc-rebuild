package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * TP-SL04-022 — PLAYER_FIELD_BYTES action-bar toggles survive cold SQL load
 * (HandleSetActionBarTogglesOpcode).
 * TP-SL34-913 — so does the reputation on the experience bar.
 * TP-SL34-914 — so does heroic, at level 1 too.
 */
class CharacterStoreActionBarsTest {
    private static final int TOGGLES = 0x07;
    private static final int NO_FACTION = -1;
    private static final int HEROIC = 1;
    private static final int STORMWIND_INDEX = 19;

    @Test
    void saveWhenActionBarTogglesSetShouldReloadFromMemory() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = store.create(1, "BarsMem", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        setActionBarToggles(p, TOGGLES);
        store.save(p);
        Player loaded = store.load(1, p.guid, mgr);
        assertEquals(TOGGLES, actionBarToggles(loaded));
    }

    @Test
    void saveWhenDatabaseConnectedShouldReloadActionBarsFromSql() throws Exception {
        String url = "jdbc:h2:mem:actionbars_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "action-bars-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "BarsSql", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            setActionBarToggles(p, TOGGLES);
            p.watchedFaction = NO_FACTION;
            p.difficulty = HEROIC;
            store.save(p);
            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(TOGGLES, actionBarToggles(loaded));
            assertEquals(HEROIC, loaded.difficulty);
            assertEquals(NO_FACTION, loaded.getInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX));

            p.watchedFaction = STORMWIND_INDEX;
            store.save(p);
            loaded = new CharacterStore(chars).load(1, p.guid, mgr);
            assertEquals(STORMWIND_INDEX, loaded.getInt(UpdateFields.PLAYER_FIELD_WATCHED_FACTION_INDEX));
        }
    }

    private static void setActionBarToggles(Player p, int bar) {
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        int bytes = p.getInt(UpdateFields.PLAYER_FIELD_BYTES);
        bytes = (bytes & ~(0xFF << shift)) | ((bar & 0xFF) << shift);
        p.setInt(UpdateFields.PLAYER_FIELD_BYTES, bytes);
    }

    private static int actionBarToggles(Player p) {
        return (p.getInt(UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF;
    }
}
