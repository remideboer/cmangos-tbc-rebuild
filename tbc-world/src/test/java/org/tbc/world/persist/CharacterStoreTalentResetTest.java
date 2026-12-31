package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the last talent reset cost, and when, survives a restart of the server. */
class CharacterStoreTalentResetTest {
    private static final int LEARNED = 5_176;
    /** With gear and talents; the level alone gives far less. */
    private static final int FULL_MANA = 5_000;

    @Test
    void thePaidPriceShouldReloadFromSql() throws Exception {
        String url = "jdbc:h2:mem:reset_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "reset-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Respec", 4, Player.CLASS_HUNTER, 0, 1, 1, 1, 1, 0, mgr);
            p.talentResetCost = 150_000;
            p.talentResetSec = 1_766_000_000L;
            p.items.clear();
            p.spells.add(LEARNED);
            p.setInt(UpdateFields.UNIT_FIELD_POWER1, FULL_MANA);
            store.save(p);
            store.flushSaves();
            CharacterStore again = new CharacterStore(chars);
            again.enumAccount(1, mgr);
            again.flushSaves();
            Player loaded = again.load(1, p.guid, mgr);
            assertEquals(150_000, loaded.talentResetCost);
            assertEquals(1_766_000_000L, loaded.talentResetSec);
            assertTrue(loaded.spells.contains(LEARNED), "the character list must not save a half loaded character");
            loaded.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, FULL_MANA + 1);
            loaded.pools.restorePools();
            assertEquals(FULL_MANA, loaded.getInt(UpdateFields.UNIT_FIELD_POWER1), "mana above what the level gives");
            again.flushSaves();
            assertTrue(new CharacterStore(chars).load(1, p.guid, mgr).spells.contains(LEARNED));
        }
    }
}
