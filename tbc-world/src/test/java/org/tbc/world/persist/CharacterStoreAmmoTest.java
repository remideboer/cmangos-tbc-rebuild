package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.Content;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * CMaNGOS characters.ammoId / PLAYER_AMMO_ID survives save and load so the 8606
 * ammo slot stays filled after relog or companion dismiss.
 */
class CharacterStoreAmmoTest {
    @Test
    void saveWhenAmmoEquippedShouldReloadFromMemory() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = store.create(1, "AmmoMem", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
        p.setInt(UpdateFields.PLAYER_AMMO_ID, Content.ITEM_ROUGH_ARROW);
        store.save(p);
        Player loaded = store.load(1, p.guid, mgr);
        assertEquals(Content.ITEM_ROUGH_ARROW, loaded.getInt(UpdateFields.PLAYER_AMMO_ID));
    }

    @Test
    void saveWhenDatabaseConnectedShouldReloadAmmoFromSql() throws Exception {
        String url = "jdbc:h2:mem:ammo_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "ammo-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "AmmoSql", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            p.setInt(UpdateFields.PLAYER_AMMO_ID, Content.ITEM_ROUGH_ARROW);
            store.save(p);
            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(Content.ITEM_ROUGH_ARROW, loaded.getInt(UpdateFields.PLAYER_AMMO_ID));
        }
    }
}
