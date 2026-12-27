package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.classless.HeroClassUnlock;
import org.tbc.world.content.Content;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL14-017 — SMSG_TRAINER_LIST encodes req fields and professionFirstRank. */
class TrainerHandlerListTest {
    @Test
    void encodeListWhenLlaneShouldIncludeReqAbilityOnRank2AndGreenOnRank1() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.clazz = 1;
        p.level = 1;
        Creature c = new Creature();
        c.guid = 1;
        c.entry = Content.NPC_LLANE_BESHERE;
        c.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        byte[] payload = TrainerHandler.encodeList(p, c, mgr);
        assertNotNull(payload);
        WowBuffer b = new WowBuffer(payload);
        assertEquals(1L, b.getU64());
        assertEquals(0, b.getU32());
        int count = b.getU32();
        assertTrue(count >= 2);
        assertEquals(Content.SPELL_BATTLE_SHOUT, b.getU32());
        assertEquals(TrainerHandler.TRAINER_SPELL_GREEN, b.getU8());
        assertEquals(Content.TRAINER_SPELL_BATTLE_SHOUT_COST, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(1, b.getU8());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(Content.SPELL_BATTLE_SHOUT_RANK2, b.getU32());
        assertEquals(TrainerHandler.TRAINER_SPELL_RED, b.getU8());
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU8();
        b.getU32();
        b.getU32();
        assertEquals(Content.SPELL_BATTLE_SHOUT, b.getU32());
    }

    @Test
    void encodeListWhenBlacksmithTrainerShouldAskForNoPlace() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.clazz = 1;
        p.level = 1;
        Creature c = new Creature();
        c.guid = 2;
        c.entry = Content.NPC_DANE_LINDGREN;
        c.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        byte[] payload = TrainerHandler.encodeList(p, c, mgr);
        assertNotNull(payload);
        WowBuffer b = new WowBuffer(payload);
        b.getU64();
        assertEquals(TrainerHandler.TRAINER_TYPE_TRADESKILLS, b.getU32());
        assertEquals(1, b.getU32());
        assertEquals(Content.SPELL_APPRENTICE_BLACKSMITH, b.getU32());
        assertEquals(TrainerHandler.TRAINER_SPELL_GREEN, b.getU8());
        assertEquals(Content.TRAINER_SPELL_APPRENTICE_BLACKSMITH_COST, b.getU32());
        assertEquals(0, b.getU32());
        assertEquals(0, b.getU32(), "with a cost the client disables Train");
    }

    /**
     * SQL-shaped Llane: spells only on npc_trainer_template id 10 (no direct entry rows).
     * Classless must still get the full template list on the wire.
     */
    @Test
    void encodeListWhenClasslessAndTemplateOnlyShouldListAllTemplateSpells() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        mgr.trainerSpells.remove(Content.NPC_LLANE_BESHERE);
        mgr.trainerTemplateId.put(Content.NPC_LLANE_BESHERE, 10);
        List<TrainerSpell> tmpl = new ArrayList<>();
        tmpl.add(new TrainerSpell(100, 100, 4));
        tmpl.add(new TrainerSpell(772, 100, 4));
        tmpl.add(new TrainerSpell(3127, 100, 1));
        tmpl.add(new TrainerSpell(6343, 100, 6));
        tmpl.add(new TrainerSpell(Content.SPELL_BATTLE_SHOUT, 10, 1));
        mgr.trainerTemplateSpells.put(10, tmpl);
        assertEquals(5, mgr.spellsForTrainer(Content.NPC_LLANE_BESHERE).size());

        Player p = new Player();
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        p.level = 1;
        p.race = 1;
        p.rewardedQuests.add(HeroClassUnlock.QUEST_HEROS_FIRST_LESSON);
        // Follow-up spells 100/772/6673 stay hidden until their quests are rewarded.
        p.rewardedQuests.add(HeroClassUnlock.QUEST_RALLY_THE_LINE);
        p.rewardedQuests.add(HeroClassUnlock.QUEST_CLOSE_THE_DISTANCE);
        p.rewardedQuests.add(HeroClassUnlock.QUEST_A_WOUND_TO_REMEMBER);
        Creature c = new Creature();
        c.guid = 1;
        c.entry = Content.NPC_LLANE_BESHERE;
        c.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        byte[] payload = TrainerHandler.encodeList(p, c, mgr);
        assertNotNull(payload);
        WowBuffer b = new WowBuffer(payload);
        b.getU64();
        b.getU32();
        assertEquals(5, b.getU32());
    }

    @Test
    void encodeListWhenListedEmptyShouldStillSendCountZeroGreeting() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        // Force empty listed via SLA classmask reject for warrior on a mage-only seeded fit spell.
        mgr.skillLineAbilities.put(Content.SPELL_BATTLE_SHOUT, 26, 1, 1, 1 << (Player.CLASS_MAGE - 1), 0);
        Player p = new Player();
        p.clazz = 1;
        p.level = 1;
        p.race = 1;
        Creature c = new Creature();
        c.guid = 1;
        c.entry = Content.NPC_LLANE_BESHERE;
        c.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        // Keep only Battle Shout so SLA reject empties the list.
        mgr.trainerSpells.put(Content.NPC_LLANE_BESHERE, new ArrayList<>(List.of(
                new TrainerSpell(Content.SPELL_BATTLE_SHOUT, Content.TRAINER_SPELL_BATTLE_SHOUT_COST, 1))));
        byte[] payload = TrainerHandler.encodeList(p, c, mgr);
        assertNotNull(payload, "CMaNGOS still sends TRAINER_LIST with count 0");
        WowBuffer b = new WowBuffer(payload);
        b.getU64();
        b.getU32();
        assertEquals(0, b.getU32());
        assertEquals(TrainerHandler.DEFAULT_GREETING, b.getCString());
    }

    /**
     * Starter class trainers keep the template price. The hero seed's copy of the same
     * spell, and spells that exist only on that seed, stay off this list.
     */
    @Test
    void encodeListWhenClassTrainerAlsoHasHeroSeedShouldShowTemplatePriceOnce() {
        ObjectMgr mgr = paladinTrainerWithHeroSeed();
        Player paladin = new Player();
        paladin.clazz = Player.CLASS_PALADIN;
        paladin.level = 1;
        paladin.race = 10;

        assertEquals(List.of(
                SpellEngine.DEVOTION_AURA + ":10:1",
                HeroClassUnlock.SPELL_BLESSING_OF_MIGHT + ":100:4",
                "3127:100:1"),
                listedRows(TrainerHandler.encodeList(paladin, paladinTrainer(), mgr)));
    }

    /** A hero sees the seed row for a duplicated starter, and hero-only spells, each once. */
    @Test
    void encodeListWhenClasslessShouldSeeHeroStartingRowOnce() {
        ObjectMgr mgr = paladinTrainerWithHeroSeed();
        Player hero = new Player();
        hero.clazz = ClasslessConfig.CLASS_CLASSLESS;
        hero.level = 1;
        hero.race = 10;
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_A_VOW_TESTED);
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_STAND_FAST);
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_STRENGTH_IN_SERVICE);
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_MERCYS_LESSON);

        assertEquals(List.of(
                "3127:100:1",
                SpellEngine.DEVOTION_AURA + ":100:1",
                HeroClassUnlock.SPELL_BLESSING_OF_MIGHT + ":100:1",
                SpellEngine.HOLY_LIGHT + ":100:1"),
                listedRows(TrainerHandler.encodeList(hero, paladinTrainer(), mgr)));
    }

    /** Template 20 teaches 10321. A hero is offered Judgement 20271, which has the client tip. */
    @Test
    void encodeListWhenClasslessShouldOfferJudgementInsteadOfTheLearnSpell() {
        ObjectMgr mgr = paladinTrainerWithHeroSeed();
        mgr.trainerTemplateSpells.get(20).add(new TrainerSpell(10321, 100, 4));
        Player hero = new Player();
        hero.clazz = ClasslessConfig.CLASS_CLASSLESS;
        hero.level = 4;
        hero.race = 10;
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_A_VOW_TESTED);

        List<String> rows = listedRows(TrainerHandler.encodeList(hero, paladinTrainer(), mgr));
        assertTrue(rows.contains("20271:100:4"));
        assertTrue(rows.stream().noneMatch(row -> row.startsWith("10321:")));
    }

    /** Template-only trainer (no hero seed): class paladin still gets Judgement 20271, not 10321. */
    @Test
    void encodeListWhenClassPaladinTemplateOnlyShouldOfferJudgementNotLearnSpell() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.trainerTypeByEntry.put(15280, TrainerHandler.TRAINER_TYPE_CLASS);
        mgr.trainerClass.put(15280, Player.CLASS_PALADIN);
        mgr.trainerTemplateId.put(15280, 20);
        mgr.trainerTemplateSpells.put(20, new ArrayList<>(List.of(
                new TrainerSpell(10321, 100, 4))));
        Player paladin = new Player();
        paladin.clazz = Player.CLASS_PALADIN;
        paladin.level = 4;
        paladin.race = 10;

        List<String> rows = listedRows(TrainerHandler.encodeList(paladin, paladinTrainer(), mgr));
        assertTrue(rows.contains("20271:100:4"));
        assertTrue(rows.stream().noneMatch(row -> row.startsWith("10321:")));
    }

    /** Classless with template only (no entry seed) must also remap 10321 → 20271. */
    @Test
    void encodeListWhenClasslessTemplateOnlyShouldOfferJudgementNotLearnSpell() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.trainerTypeByEntry.put(15280, TrainerHandler.TRAINER_TYPE_CLASS);
        mgr.trainerClass.put(15280, Player.CLASS_PALADIN);
        mgr.trainerTemplateId.put(15280, 20);
        mgr.trainerTemplateSpells.put(20, new ArrayList<>(List.of(
                new TrainerSpell(10321, 100, 4))));
        Player hero = new Player();
        hero.clazz = ClasslessConfig.CLASS_CLASSLESS;
        hero.level = 4;
        hero.race = 10;
        hero.rewardedQuests.add(HeroClassUnlock.QUEST_A_VOW_TESTED);

        List<String> rows = listedRows(TrainerHandler.encodeList(hero, paladinTrainer(), mgr));
        assertTrue(rows.contains("20271:100:4"));
        assertTrue(rows.stream().noneMatch(row -> row.startsWith("10321:")));
    }

    private static ObjectMgr paladinTrainerWithHeroSeed() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.trainerTypeByEntry.put(15280, TrainerHandler.TRAINER_TYPE_CLASS);
        mgr.trainerClass.put(15280, Player.CLASS_PALADIN);
        mgr.trainerTemplateId.put(15280, 20);
        mgr.trainerTemplateSpells.put(20, new ArrayList<>(List.of(
                new TrainerSpell(SpellEngine.DEVOTION_AURA, 10, 1),
                new TrainerSpell(HeroClassUnlock.SPELL_BLESSING_OF_MIGHT, 100, 4),
                new TrainerSpell(3127, 100, 1))));
        mgr.trainerSpells.put(15280, new ArrayList<>(List.of(
                new TrainerSpell(SpellEngine.DEVOTION_AURA, 100, 1),
                new TrainerSpell(HeroClassUnlock.SPELL_BLESSING_OF_MIGHT, 100, 1),
                new TrainerSpell(SpellEngine.HOLY_LIGHT, 100, 1))));
        return mgr;
    }

    private static Creature paladinTrainer() {
        Creature npc = new Creature();
        npc.guid = 9;
        npc.entry = 15280;
        npc.npcFlags = Content.UNIT_NPC_FLAG_TRAINER;
        return npc;
    }

    private static List<String> listedRows(byte[] payload) {
        assertNotNull(payload);
        WowBuffer b = new WowBuffer(payload);
        b.getU64();
        b.getU32();
        int count = b.getU32();
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            int spell = b.getU32();
            b.getU8();
            int cost = b.getU32();
            b.getU32();
            b.getU32();
            int reqLevel = b.getU8();
            b.getU32();
            b.getU32();
            b.getU32();
            b.getU32();
            b.getU32();
            rows.add(spell + ":" + cost + ":" + reqLevel);
        }
        return rows;
    }
}
