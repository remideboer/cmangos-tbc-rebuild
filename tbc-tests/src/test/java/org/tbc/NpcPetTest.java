package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.ai.EventAi;
import org.tbc.world.combat.Relations;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SummonLevels;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1200 to 1204 (D-97): the pet of an NPC is on the side of the NPC and has its level. */
class NpcPetTest extends NpcScriptFixture {
    private static final int SUMMON_IMP = 11939;
    private static final int SUMMON_VOIDWALKER = 12746;
    private static final int SUMMON_ALLY = 5200;
    private static final int IMP_MINION = 12922;
    private static final int PET = 67;
    private static final int GUARDIAN = 61;
    private static final int GROUP_PETS = 2;
    private static final int GROUP_FRIENDLY = 1;
    private static final int TITLE_PET = 1;
    private static final int TITLE_GUARDIAN = 2;
    private static final int STORMWIND = 12;
    private static final int MAGE = 8;
    private static final int IMP_LEVEL = 46;
    private static final int LEAVES_ALONE = Unit.UNIT_FLAG_PVP | Unit.UNIT_FLAG_IMMUNE_TO_PLAYER
            | Unit.UNIT_FLAG_IMMUNE_TO_NPC;

    @BeforeEach
    void impOfTheDatabase() {
        // As in the database: hostile to everybody and level 46.
        world.objectMgr.creatures.put(IMP_MINION, new CreatureTemplate(IMP_MINION, "Imp Minion", 4449, MONSTER, 166,
                IMP_LEVEL, 0, "", "", 0));
        summons(SUMMON_IMP, SpellEngine.EFFECT_SUMMON);
        summons(SUMMON_VOIDWALKER, SpellEngine.EFFECT_SUMMON_PET);
        summons(SUMMON_ALLY, SpellEngine.EFFECT_SUMMON);
        world.spells.rules.summons.put(PET, GROUP_PETS, TITLE_PET);
        world.spells.rules.summons.put(GUARDIAN, GROUP_FRIENDLY, TITLE_GUARDIAN);
        world.spells.rules.summons.bind(SUMMON_IMP, IMP_MINION, PET);
        world.spells.rules.summons.bind(SUMMON_ALLY, IMP_MINION, GUARDIAN);
        SummonLevels levels = world.spells.rules.summonLevels;
        levels.put(IMP_MINION, new SummonLevels.Kind(IMP_LEVEL, IMP_LEVEL, MAGE, false, 2_000,
                new SummonLevels.Factors(0.36f, 0.33f, 0.75f, 1.6f, 0.4f)));
        levels.putBase(MAGE, 8, false, new SummonLevels.Base(143, 319, 172, 5.45f, 16));
        levels.putBase(MAGE, 5, false, new SummonLevels.Base(95, 230, 65, 2.94f, 14));
        levels.putBase(MAGE, IMP_LEVEL, false, new SummonLevels.Base(1343, 3923, 1406, 34.93f, 83));
    }

    private void summons(int spell, int effect) {
        world.spells.catalog.putTemplate(spell, effect, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, IMP_MINION, 0, 0, 0, 0, 0, 0);
    }

    /** Dane Winslow, the demon trainer in Northshire: level 8, and he calls his imp two seconds after he appears. */
    private Creature trainer(int faction, int spell) {
        Creature trainer = npc(faction, 5,
                row(EventAi.EVENT_TIMER_OOC, 0, 2_000, 2_000, 0, 0, act(EventAi.ACTION_CAST, spell)));
        trainer.level = 8;
        return trainer;
    }

    private List<Creature> imps() {
        return map.creatures.values().stream().filter(c -> c.entry == IMP_MINION).toList();
    }

    private Creature imp() {
        assertEquals(1, imps().size());
        return imps().getFirst();
    }

    @Test
    void impOfATrainerShouldLeaveAPlayerOfItsSideAlone() {
        trainer(STORMWIND, SUMMON_IMP);
        client.clear();
        run(10_000);
        assertEquals(STORMWIND, imp().getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE), "the client shows a green name");
        assertFalse(imp().inCombat);
        assertTrue(packets(Opcodes.SMSG_ATTACKSTART).stream()
                .noneMatch(b -> WowClientDouble.u64le(b, 0) == imp().guid));
        assertFalse(Relations.canAttack(imp(), p, world.factions));
    }

    @Test
    void petShouldHaveTheLevelOfItsSummonerAndTheHealthOfThatLevel() {
        for (int spell : new int[] {SUMMON_IMP, SUMMON_VOIDWALKER}) {
            Creature by = trainer(STORMWIND, spell);
            run(3_000);
            assertEquals(8, imp().getInt(UpdateFields.UNIT_FIELD_LEVEL));
            assertEquals(51, imp().getInt(UpdateFields.UNIT_FIELD_MAXHEALTH));
            assertEquals(51, imp().health());
            assertEquals(105, imp().getInt(UpdateFields.UNIT_FIELD_MAXPOWER1));
            assertEquals(7.1f, imp().getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.1f);
            map.remove(imp());
            map.remove(by);
        }
    }

    @Test
    void spellShouldTakeLevelsOffThePetAndTemplateShouldBoundAGuardian() {
        world.spells.rules.summonLevels.putExtra(SUMMON_IMP, IMP_MINION, -3f);
        trainer(STORMWIND, SUMMON_IMP);
        run(3_000);
        assertEquals(5, imp().getInt(UpdateFields.UNIT_FIELD_LEVEL));
        map.remove(imp());
        trainer(STORMWIND, SUMMON_ALLY);
        run(3_000);
        assertEquals(IMP_LEVEL, imp().getInt(UpdateFields.UNIT_FIELD_LEVEL));
    }

    @Test
    void petShouldBeAsUntouchableAsItsSummoner() {
        Creature by = trainer(STORMWIND, SUMMON_IMP);
        by.setInt(UpdateFields.UNIT_FIELD_FLAGS, by.getInt(UpdateFields.UNIT_FIELD_FLAGS) | LEAVES_ALONE);
        run(3_000);
        assertEquals(LEAVES_ALONE, imp().getInt(UpdateFields.UNIT_FIELD_FLAGS) & LEAVES_ALONE);
    }

    @Test
    void petOfAnEnemyShouldFightBesideItsSummoner() {
        Creature enemy = trainer(MONSTER, SUMMON_IMP);
        run(1_000);
        map.remove(enemy);
        Creature warlock = npc(PACK, 5, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, act(EventAi.ACTION_CAST, SUMMON_IMP)));
        warlock.level = 8;
        hit(warlock);
        run(3_000);
        assertEquals(PACK, imp().getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(p.guid, imp().victim);
    }

    @Test
    void anNpcShouldNotHaveTwoPetsNorLeaveOneBehind() {
        Creature by = npc(STORMWIND, 5,
                row(EventAi.EVENT_TIMER_OOC, REPEAT, 1_000, 1_000, 2_000, 2_000, act(EventAi.ACTION_CAST, SUMMON_IMP)));
        by.level = 8;
        run(8_000);
        assertEquals(1, imps().size());
        map.remove(by);
        client.clear();
        run(1_000);
        assertEquals(0, imps().size());
        assertFalse(packets(Opcodes.SMSG_DESTROY_OBJECT).isEmpty(), "the client sees it go");
    }
}
