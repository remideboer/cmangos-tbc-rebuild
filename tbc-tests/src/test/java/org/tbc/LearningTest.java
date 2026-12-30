package org.tbc;

import org.tbc.world.spell.effects.LearningEffects;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SkillRanks;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.spell.Learning;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-817 to 820: recipes, trainers and quests teach, and a rank in a profession raises what one can reach. */
class LearningTest extends NpcScriptFixture {
    private static final int ALCHEMY = 171;
    private static final int APPRENTICE = 2259;
    private static final int JOURNEYMAN = 3101;
    private static final int MINOR_HEALING_POTION = 2330;
    private static final int ELIXIR = 3230;
    private static final int RECIPE = 2553;
    private static final int ARTISAN_FIRST_AID = 10847;
    private static final int FIRST_AID_ARTISAN_RANK = 10846;

    private SkillLineAbility catalog;

    @BeforeEach
    void professions() {
        catalog = world.objectMgr.skillLineAbilities;
        catalog.ranks.put(APPRENTICE, new SkillLineAbility.Rank(ALCHEMY, 1));
        catalog.ranks.put(JOURNEYMAN, new SkillLineAbility.Rank(ALCHEMY, 2));
        catalog.ranks.put(FIRST_AID_ARTISAN_RANK, new SkillLineAbility.Rank(Content.SKILL_FIRST_AID, 4));
        catalog.put(APPRENTICE, ALCHEMY, 0, 0, 0, 0, 0, JOURNEYMAN);
        catalog.put(JOURNEYMAN, ALCHEMY, 0, 0);
        catalog.put(MINOR_HEALING_POTION, ALCHEMY, 55, 95, 0, 0, SkillLineAbility.LEARN_ON_GET_PROFESSION);
        catalog.put(ELIXIR, ALCHEMY, 80, 110);
        teaches(Learning.FROM_ITEM, 0);
    }

    private void teaches(int id, int spell) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_LEARN_SPELL, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, spell, spell, 0, 0);
    }

    private void buy(Creature trainer, int spell) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(trainer.guid);
        b.putU32(spell);
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
    }

    private Creature alchemist() {
        Creature c = npc(85, 2);
        c.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        world.objectMgr.trainerTypeByEntry.put(c.entry, 2);
        world.objectMgr.trainerSpells.put(c.entry, java.util.List.of(new TrainerSpell(APPRENTICE, 10, 0),
                new TrainerSpell(JOURNEYMAN, 500, 0, ALCHEMY, 50)));
        p.setMoney(10_000);
        return c;
    }

    private Item recipe() {
        ItemTemplate t = new ItemTemplate();
        t.entry = RECIPE;
        t.name = "Recipe: Elixir of Minor Agility";
        t.itemClass = 9;
        t.stackable = 1;
        t.allowableClass = -1;
        t.allowableRace = -1;
        t.requiredSkill = ALCHEMY;
        t.requiredSkillRank = 50;
        t.spellId[0] = Learning.FROM_ITEM;
        t.spellCharges[0] = -1;
        t.spellId[1] = ELIXIR;
        t.spellTrigger[1] = 6;
        world.objectMgr.items.put(RECIPE, t);
        world.objectMgr.storeNewItem(p, RECIPE, 1, world::nextItemGuid);
        return p.items.values().stream().filter(i -> i.entry == RECIPE).findFirst().orElseThrow();
    }

    private void read(Item recipe) {
        WowBuffer b = new WowBuffer(32);
        b.putU8(recipe.bag == 0 ? 255 : recipe.bag);
        b.putU8(recipe.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(recipe));
        b.putU32(0);
        client.clear();
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        run(200);
    }

    @Test
    void trainerWhenAProfessionIsBoughtShouldGiveTheSkillAndWhatEveryBeginnerCanMake() {
        buy(alchemist(), APPRENTICE);
        assertEquals(1, p.skills.skillValue(ALCHEMY));
        assertEquals(75, p.skills.skillMax(ALCHEMY));
        assertTrue(p.spells.contains(MINOR_HEALING_POTION));
        assertEquals(2, client.opcodes.stream().filter(o -> o == Opcodes.SMSG_LEARNED_SPELL).count());
    }

    @Test
    void trainerWhenTheNextRankIsBoughtShouldRaiseTheCapAndKeepTheSkill() {
        Creature trainer = alchemist();
        buy(trainer, APPRENTICE);
        p.skills.learnSkill(ALCHEMY, 60, 75, 1);
        buy(trainer, JOURNEYMAN);
        assertEquals(60, p.skills.skillValue(ALCHEMY));
        assertEquals(150, p.skills.skillMax(ALCHEMY));
        assertTrue(client.saw(Opcodes.SMSG_SUPERCEDED_SPELL), "one Alchemy in the book");
        assertTrue(SkillRanks.raise(p, ALCHEMY, 1).isEmpty(), "a lower rank takes nothing away");
        assertEquals(150, p.skills.skillMax(ALCHEMY));
    }

    @Test
    void recipeWhenReadShouldTeachAndBeGone() {
        p.skills.learnSkill(ALCHEMY, 60, 75, 1);
        read(recipe());
        assertTrue(p.spells.contains(ELIXIR));
        assertEquals(ELIXIR, firstWord(Opcodes.SMSG_LEARNED_SPELL));
        assertTrue(p.items.values().stream().noneMatch(i -> i.entry == RECIPE));
    }

    @Test
    void recipeWhenAlreadyKnownShouldStayInTheBag() {
        p.skills.learnSkill(ALCHEMY, 60, 75, 1);
        p.spells.add(ELIXIR);
        read(recipe());
        assertEquals(Learning.SPELL_FAILED_SPELL_LEARNED, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF);
        assertTrue(p.items.values().stream().anyMatch(i -> i.entry == RECIPE));
    }

    @Test
    void npcWhenItTeachesByASpellShouldTellTheClientAndRaiseTheRank() {
        teaches(ARTISAN_FIRST_AID, FIRST_AID_ARTISAN_RANK);
        p.skills.learnSkill(Content.SKILL_FIRST_AID, 225, 225, 3);
        Creature doctor = npc(85, 2);
        client.clear();
        world.sendEventAiCast(map, doctor, p, ARTISAN_FIRST_AID);
        assertEquals(FIRST_AID_ARTISAN_RANK, firstWord(Opcodes.SMSG_LEARNED_SPELL));
        assertEquals(225, p.skills.skillValue(Content.SKILL_FIRST_AID));
        assertEquals(300, p.skills.skillMax(Content.SKILL_FIRST_AID));
        LearningEffects.skillStep(p, Content.SKILL_FIRST_AID, 5);
        assertEquals(225, p.skills.skillValue(Content.SKILL_FIRST_AID));
        assertEquals(375, p.skills.skillMax(Content.SKILL_FIRST_AID));
    }

    @Test
    void professionWhenUnlearnedShouldTakeItsSpellsAlongAndStayAway() {
        buy(alchemist(), APPRENTICE);
        WowBuffer b = new WowBuffer(4);
        b.putU32(ALCHEMY);
        client.clear();
        client.handle(world, Opcodes.CMSG_UNLEARN_SKILL, b.array());
        assertFalse(p.skills.hasSkill(ALCHEMY));
        assertFalse(p.spells.contains(APPRENTICE) || p.spells.contains(MINOR_HEALING_POTION));
        assertTrue(client.saw(Opcodes.SMSG_REMOVED_SPELL));
        SkillRanks.known(p, catalog);
        assertFalse(p.skills.hasSkill(ALCHEMY), "nothing brings it back at the next login");
    }

    @Test
    void ranksWhenPaidForBeforeTheyWorkedShouldCountAtLogin() {
        p.spells.add(APPRENTICE);
        p.spells.add(JOURNEYMAN);
        SkillRanks.known(p, catalog);
        assertEquals(150, p.skills.skillMax(ALCHEMY));
        assertTrue(p.spells.contains(MINOR_HEALING_POTION));
    }

    @Test
    void ridingWhenTheTableNamesStepThreeHundredShouldStillLetTheRiderRide() {
        p.skills.learnSkill(CreateSecondaries.SKILL_RIDING, 1, 5, 300);
        CreateSecondaries.grant(p);
        assertEquals(75, p.skills.skillValue(CreateSecondaries.SKILL_RIDING));
        assertFalse(SkillRanks.raise(p, CreateSecondaries.SKILL_RIDING, 2).isEmpty());
        assertEquals(150, p.skills.skillValue(CreateSecondaries.SKILL_RIDING), "riding is known at once");
        assertTrue(SkillRanks.raise(p, 99, 1).isEmpty());
        assertTrue(SkillRanks.raise(p, ALCHEMY, 0).isEmpty());
        assertTrue(SkillRanks.raise(p, ALCHEMY, 17).isEmpty());
    }

    private int firstWord(int opcode) {
        return new WowBuffer(client.payload(opcode)).getU32();
    }
}
