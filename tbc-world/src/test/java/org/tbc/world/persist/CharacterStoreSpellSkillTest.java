package org.tbc.world.persist;

import org.tbc.common.DbPool;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL14-016 — spells and skills survive save/load (trainer learn stick).
 */
class CharacterStoreSpellSkillTest {
    private static final int SPELL_BATTLE_SHOUT = 6673;
    private static final int SKILL_BLACKSMITHING = 164;

    @Test
    void saveWhenTrainedSpellAndSkillShouldReloadFromMemory() {
        CharacterStore store = new CharacterStore(null);
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = store.create(1, "Trained", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
        p.spells.add(SPELL_BATTLE_SHOUT);
        p.skills.learnSkill(SKILL_BLACKSMITHING, 1, 75, 1);
        store.save(p);
        Player loaded = store.load(1, p.guid, mgr);
        assertTrue(loaded.spells.contains(SPELL_BATTLE_SHOUT));
        assertTrue(loaded.skills.hasSkill(SKILL_BLACKSMITHING));
        assertEquals(1, loaded.skills.skillValue(SKILL_BLACKSMITHING));
        assertEquals(75, loaded.skills.skillMax(SKILL_BLACKSMITHING));
        assertEquals(1, loaded.skills.skillStep(SKILL_BLACKSMITHING));
    }

    @Test
    void saveWhenDatabaseConnectedShouldReloadSpellAndSkillFromSql() throws Exception {
        String url = "jdbc:h2:mem:spellskill_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool chars = new DbPool(url, "sa", "", "spell-skill-test")) {
            GameDb.create(chars);
            ObjectMgr mgr = new ObjectMgr();
            mgr.load(null, null);
            CharacterStore store = new CharacterStore(chars);
            Player p = store.create(1, "Sqltrain", 1, 1, 0, 1, 1, 1, 1, 0, mgr);
            p.spells.add(SPELL_BATTLE_SHOUT);
            p.skills.learnSkill(SKILL_BLACKSMITHING, 1, 75, 1);
            store.save(p);
            CharacterStore again = new CharacterStore(chars);
            Player loaded = again.load(1, p.guid, mgr);
            assertTrue(loaded.spells.contains(SPELL_BATTLE_SHOUT));
            assertTrue(loaded.skills.hasSkill(SKILL_BLACKSMITHING));
            assertEquals(1, loaded.skills.skillValue(SKILL_BLACKSMITHING));
            assertEquals(75, loaded.skills.skillMax(SKILL_BLACKSMITHING));
        }
    }

    @Test
    void refreshCompanionAbilitiesWhenCacheIsStaleShouldUsePersistedSpellsAndActions() throws Exception {
        try (DbPool chars = GameDb.h2("abilities")) {
            GameDb.character(chars, 42, 1, "Mage");
            GameDb.run(chars, "INSERT INTO character_spell VALUES (42, 133)",
                    "INSERT INTO character_action_button VALUES (42, 0, 0, 133)");
            CharacterStore store = new CharacterStore(chars);
            Player stale = new Player();
            stale.guid = 42;
            stale.spells.add(143);
            stale.actionButtons[0] = 143;

            assertTrue(store.refreshCompanionAbilities(stale));

            assertEquals(List.of(133), stale.spells);
            assertEquals(133, stale.actionButtons[0]);
        }
    }
}
