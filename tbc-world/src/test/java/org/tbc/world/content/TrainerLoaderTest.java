package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.gamedata.TestWorldDb;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** npc_trainer, trainer meta, spell_chain and BaseLevel loaded outside ObjectMgr (refactoring plan cycle 4.2). */
class TrainerLoaderTest {
    private static final String SPELL = "Id, BaseLevel, Effect1, Effect2, Effect3, EffectTriggerSpell1, EffectTriggerSpell2, "
            + "EffectTriggerSpell3, EffectImplicitTargetA1, EffectImplicitTargetA2, EffectImplicitTargetA3";

    @Test
    void loadWhenTrainerTablesPresentShouldIndexSpellsMetaChainsAndBaseLevels() throws Exception {
        try (TestWorldDb db = new TestWorldDb()) {
            db.run("CREATE TABLE npc_trainer (entry INT, spell INT, spellcost INT, reqskill INT, "
                    + "reqskillvalue INT, reqlevel INT, ReqAbility1 INT, ReqAbility2 INT, ReqAbility3 INT)");
            db.run("INSERT INTO npc_trainer VALUES (" + Content.NPC_LLANE_BESHERE + ", "
                    + Content.SPELL_BATTLE_SHOUT_RANK2 + ", 500, 0, 0, 12, " + Content.SPELL_BATTLE_SHOUT
                    + ", NULL, 0)");
            db.run("INSERT INTO npc_trainer VALUES (" + Content.NPC_LLANE_BESHERE + ", 0, 0, 0, 0, 0, 0, 0, 0)");
            db.run("CREATE TABLE npc_trainer_template (entry INT, spell INT, spellcost INT, reqskill INT, "
                    + "reqskillvalue INT, reqlevel INT, ReqAbility1 INT, ReqAbility2 INT, ReqAbility3 INT)");
            db.run("INSERT INTO npc_trainer_template VALUES (7, " + Content.SPELL_APPRENTICE_BLACKSMITH
                    + ", 10, 0, 0, 5, 0, 0, 0)");
            db.run("INSERT INTO creature_template (Entry, TrainerType, TrainerClass, TrainerTemplateId) VALUES (" + Content.NPC_LLANE_BESHERE + ", 0, 1, 7)");
            db.run("INSERT INTO creature_template (Entry, TrainerType, TrainerClass, TrainerTemplateId) VALUES (6, 0, 0, 0)");
            db.run("INSERT INTO spell_chain VALUES (" + Content.SPELL_BATTLE_SHOUT_RANK2 + ", "
                    + Content.SPELL_BATTLE_SHOUT + ", " + Content.SPELL_BATTLE_SHOUT + ", 2, 0)");
            db.run("INSERT INTO spell_template (" + SPELL + ") VALUES (10321, 4, 36, 36, 0, 20271, 21084, 0, 0, 0, 0)");
            db.run("INSERT INTO spell_template (" + SPELL + ") VALUES (4195, 10, 36, 0, 0, 4187, 0, 0, 5, 0, 0)");
            db.run("INSERT INTO npc_trainer_template VALUES (20, 10321, 100, 0, 0, 4, 0, 0, 0)");
            db.run("INSERT INTO npc_trainer_template VALUES (20, 4195, 10, 0, 0, 10, 0, 0, 0)");
            db.run("INSERT INTO spell_template (" + SPELL + ") VALUES (" + Content.SPELL_BATTLE_SHOUT_RANK2 + ", 12, 0,0,0,0,0,0,0,0,0)");
            db.run("INSERT INTO spell_template (" + SPELL + ") VALUES (" + Content.SPELL_BATTLE_SHOUT + ", 0, 0,0,0,0,0,0,0,0,0)");
            ObjectMgr m = new ObjectMgr();
            TrainerLoader.load(m, db.connection(), db.read());
            assertEquals(1, m.trainerSpells.get(Content.NPC_LLANE_BESHERE).size(), "spell 0 rows are skipped");
            TrainerSpell shout = m.trainerSpells.get(Content.NPC_LLANE_BESHERE).get(0);
            assertEquals(Content.SPELL_BATTLE_SHOUT, shout.reqAbility0());
            assertEquals(List.of(shout.spell()), shout.lessons());
            assertEquals(List.of(20271, 21084), m.trainerTemplateSpells.get(20).get(0).lessons());
            assertEquals(List.of(4195), m.trainerTemplateSpells.get(20).get(1).lessons(),
                    "the hunter keeps the spell that teaches the pet");
            assertEquals(0, shout.reqAbility1(), "NULL ReqAbility reads as 0");
            assertTrue(m.trainerTemplateSpells.get(7).get(0).primaryProfessionFirstRank());
            assertEquals(1, m.trainerClass.get(Content.NPC_LLANE_BESHERE));
            assertFalse(m.trainerClass.containsKey(6), "TrainerClass 0 is not stored");
            assertEquals(7, m.trainerTemplateId.get(Content.NPC_LLANE_BESHERE));
            assertEquals(2, m.spellsForTrainer(Content.NPC_LLANE_BESHERE).size(), "direct plus template rows merge");
            assertEquals(2, m.spellChain.get(Content.SPELL_BATTLE_SHOUT_RANK2).rank());
            assertEquals(12, m.spellBaseLevel.get(Content.SPELL_BATTLE_SHOUT_RANK2));
            assertFalse(m.spellBaseLevel.containsKey(Content.SPELL_BATTLE_SHOUT));
        }
    }

    @Test
    void loadWhenNoTrainerTablesShouldLeaveMapsEmpty() throws Exception {
        try (TestWorldDb db = new TestWorldDb()) {
            ObjectMgr m = new ObjectMgr();
            TrainerLoader.load(m, db.connection(), db.read());
            assertTrue(m.trainerSpells.isEmpty());
            assertTrue(m.spellChain.isEmpty());
        }
    }
}
