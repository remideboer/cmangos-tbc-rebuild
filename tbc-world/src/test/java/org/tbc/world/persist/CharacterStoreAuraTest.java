package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL07-017 — character_aura survives save / fresh CharacterStore load (process restart).
 */
class CharacterStoreAuraTest {
    private static final int FROST_ARMOR = SpellEngine.FROST_ARMOR;
    private static final int REMAIN_MS = 1_200_000;

    @Test
    void saveWhenFrostArmorShouldReloadFromSql() throws Exception {
        String url = "jdbc:h2:mem:aura_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "aura-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Buffed", 1, 8, 0, 1, 1, 1, 1, 0, mgr);
            long nowMs = System.currentTimeMillis();
            p.auras.add(new Unit.Aura(FROST_ARMOR, SpellEngine.FROST_ARMOR_DURATION_MS, 1, 0,
                    nowMs + REMAIN_MS, 0, 0, p.guid));
            store.save(p);

            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertTrue(loaded.hasAura(FROST_ARMOR), "character_aura row reloaded");
            Unit.Aura a = loaded.auras.stream().filter(x -> x.spellId() == FROST_ARMOR).findFirst().orElseThrow();
            assertEquals(SpellEngine.FROST_ARMOR_DURATION_MS, a.durationMs());
            assertTrue(a.expireAtMs() > System.currentTimeMillis(), "remaintime still in the future");
            long remain = a.expireAtMs() - System.currentTimeMillis();
            assertTrue(remain > REMAIN_MS - 5_000 && remain <= REMAIN_MS + 5_000,
                    "remain ≈ " + REMAIN_MS + " was " + remain);
        }
    }

    /**
     * Timed holder with expireAtMs 0 must not be saved as permanent (remaintime −1) —
     * that freezes the buff at 0s forever on the client.
     */
    @Test
    void saveWhenTimedAuraMissingExpireShouldReloadWithDurationRemain() throws Exception {
        String url = "jdbc:h2:mem:aura_heal_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "aura-heal-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Timed", 1, 8, 0, 1, 1, 1, 1, 0, mgr);
            p.auras.add(new Unit.Aura(FROST_ARMOR, SpellEngine.FROST_ARMOR_DURATION_MS, 1, 0,
                    0L, 0, 0, p.guid));
            store.save(p);

            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            Unit.Aura a = loaded.auras.stream().filter(x -> x.spellId() == FROST_ARMOR).findFirst().orElseThrow();
            assertEquals(SpellEngine.FROST_ARMOR_DURATION_MS, a.durationMs());
            assertTrue(a.expireAtMs() > System.currentTimeMillis(),
                    "must not reload as permanent expireAtMs=0");
            long remain = a.expireAtMs() - System.currentTimeMillis();
            assertTrue(remain > SpellEngine.FROST_ARMOR_DURATION_MS - 5_000
                            && remain <= SpellEngine.FROST_ARMOR_DURATION_MS + 5_000,
                    "remain ≈ maxduration was " + remain);
        }
    }
}
