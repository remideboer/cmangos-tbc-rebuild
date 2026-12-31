package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AppliedAuras;

/** What an aura keeps over a logout. */
class AuraPersistTest {

    @Test
    void writeThenLoadShouldRestorePermanentAuraWithStacksAndCaster() throws Exception {
        try (DbPool db = GameDb.h2("aura"); Connection c = db.get()) {
            GameDb.character(db, 5, 1, "Owner");
            Player p = new Player();
            p.guid = 5;
            p.auras.add(new Unit.Aura(1243, -1, 2, 0, 0, 0, 0, 99));
            p.charges.put(1243, new Unit.Charges(0, 7));
            p.applied.remember(1243, new AppliedAuras.Saved(2, 5, 40, 0, -7));

            AuraPersist.write(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 5;
            AuraPersist.load(c, loaded);

            assertEquals(1, loaded.auras.size());
            Unit.Aura a = loaded.auras.get(0);
            assertEquals(1243, a.spellId());
            assertEquals(2, a.stacks());
            assertEquals(99, a.casterGuid());
            assertEquals(new Unit.Charges(0, 7), loaded.charges.get(1243), "a shield keeps the charges it had left");
            AppliedAuras.Saved worth = loaded.shields.worthOf(a);
            assertEquals(5, worth.mask());
            assertArrayEquals(new int[] {40, 0, -7}, worth.values());
            assertTrue(a.expireAtMs() == 0, "permanent aura has no expiry");
        }
    }

    @Test
    void theCasterCanBeAPetWithTheHighestBitInItsGuid() throws Exception {
        long pet = 0xF1400008105A4B3CL;
        try (DbPool db = GameDb.h2("aura"); Connection c = db.get()) {
            GameDb.character(db, 5, 1, "Owner");
            Player p = new Player();
            p.guid = 5;
            p.auras.add(new Unit.Aura(1243, -1, 1, 0, 0, 0, 0, pet));
            AuraPersist.write(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 5;
            AuraPersist.load(c, loaded);
            assertEquals(1, loaded.auras.size());
            assertEquals(1243, loaded.auras.get(0).spellId());
            assertEquals(pet, loaded.auras.get(0).casterGuid());
            assertNull(loaded.shields.worthOf(loaded.auras.get(0)), "without amounts there is nothing to give back");
        }
    }
}
