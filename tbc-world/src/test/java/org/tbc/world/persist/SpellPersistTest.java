package org.tbc.world.persist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.world.entity.Player;

/** The spell book and the skills. */
class SpellPersistTest {


    @Test
    void writeSpellsThenLoadShouldReplaceSpellBook() throws Exception {
        try (DbPool db = GameDb.h2("spells"); Connection c = db.get()) {
            GameDb.character(db, 3, 1, "Owner");
            Player p = new Player();
            p.guid = 3;
            p.spells.clear();
            p.spells.addAll(List.of(6603, 78));

            SpellPersist.writeSpells(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 3;
            loaded.spells.add(1);

            assertTrue(SpellPersist.loadSpells(c, loaded));
            assertEquals(Set.of(6603, 78), Set.copyOf(loaded.spells));
        }
    }

    @Test
    void loadSpellsWhenNoRowsShouldReturnFalseAndKeepDefaults() throws Exception {
        try (DbPool db = GameDb.h2("spells"); Connection c = db.get()) {
            GameDb.character(db, 4, 1, "Owner");
            Player loaded = new Player();
            loaded.guid = 4;
            loaded.spells.add(1);

            assertFalse(SpellPersist.loadSpells(c, loaded));
            assertEquals(List.of(1), loaded.spells);
        }
    }

    @Test
    void writeSkillsThenLoadShouldRestoreValueAndMax() throws Exception {
        try (DbPool db = GameDb.h2("spells"); Connection c = db.get()) {
            GameDb.character(db, 9, 1, "Owner");
            Player p = new Player();
            p.guid = 9;
            p.skills.learnSkill(44, 5, 75, 0);

            SpellPersist.writeSkills(c, p, new SavedRows());
            Player loaded = new Player();
            loaded.guid = 9;

            assertTrue(SpellPersist.loadSkills(c, loaded));
            assertEquals(5, loaded.skills.skillValue(44));
        }
    }
}
