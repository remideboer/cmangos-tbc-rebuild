package org.tbc;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.CreateSkill;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.session.TrainerHandler;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.training.TravelDonkey;
import org.tbc.world.world.Account;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/deviation-settings.md: what the player sees with each setting on, as delivered, and off, as in 2.4.3. */
class DeviationSettingsTest extends NpcScriptFixture {
    private static final int BLACKSMITHING = 164;
    private static final int LEATHERWORKING = 165;
    private static final int ALCHEMY = 171;
    private static final int[] APPRENTICES = {2018, 2108, 2259};
    private static final int MACES = 198;
    private static final int POLEARMS = 200;
    private static final int SWORDS = 201;
    private static final int WANDS = 5009;
    private static final int KINDS = 15;
    private static final int JUDGEMENT = 20271;
    private static final int SEAL = 20165;

    /** One row of the trainer list. */
    private record Row(int state, int places, int level) {}

    @AfterEach
    void settingsBack() {
        Deviation.reset();
        FreeEquipment.setEnabled(false);
    }

    private Creature trainer(TrainerSpell... rows) {
        Creature c = npc(35, 2);
        c.npcFlags |= Content.UNIT_NPC_FLAG_TRAINER;
        world.objectMgr.trainerSpells.put(c.entry, new ArrayList<>(List.of(rows)));
        world.objectMgr.trainerTypeByEntry.put(c.entry, 2);
        p.setMoney(1_000_000);
        return c;
    }

    private Map<Integer, Row> list(Creature trainer) {
        WowBuffer ask = new WowBuffer(8);
        ask.putU64(trainer.guid);
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_LIST, ask.array());
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_TRAINER_LIST));
        b.getU64();
        b.getU32();
        int count = b.getU32();
        Map<Integer, Row> rows = new LinkedHashMap<>();
        for (int i = 0; i < count; i++) {
            int spell = b.getU32();
            int state = b.getU8();
            b.skip(8);
            int places = b.getU32();
            rows.put(spell, new Row(state, places, b.getU8()));
            b.skip(20);
        }
        return rows;
    }

    private void buy(Creature trainer, int spell) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(trainer.guid);
        b.putU32(spell);
        client.clear();
        client.handle(world, Opcodes.CMSG_TRAINER_BUY_SPELL, b.array());
    }

    /** TP-SL34-1013: without the free equipment the class still decides, and polearms still ask for level 20. */
    @Test
    void everyWeaponMasterTeachesEveryKindTheClassCanUse() {
        SkillLineAbility catalog = world.objectMgr.skillLineAbilities;
        catalog.put(WANDS, 228, 0, 0, 1 << 7, 0);
        Creature master = trainer(new TrainerSpell(MACES, 1_000, 0));
        Map<Integer, Row> rows = list(master);
        assertEquals(KINDS - 1, rows.size(), "all but wands, which a warrior cannot use");
        assertFalse(rows.containsKey(WANDS) || rows.containsKey(FreeEquipment.SHIELD));
        assertEquals(new Row(TrainerHandler.TRAINER_SPELL_RED, 0, 20), rows.get(POLEARMS));
        p.spells.remove((Integer) SWORDS);
        buy(master, SWORDS);
        assertTrue(p.spells.contains(SWORDS));

        assertEquals(1, list(trainer(new TrainerSpell(APPRENTICES[0], 10, 0))).size(), "only a weapon master");
        Deviation.WEAPON_MASTERS.set(false);
        assertEquals(List.of(MACES), List.copyOf(list(master).keySet()));
        FreeEquipment.setEnabled(true);
        assertEquals(List.of(MACES, WANDS, FreeEquipment.SHIELD), List.copyOf(list(master).keySet()),
                "what comes with the free equipment");
    }

    private Creature professions() {
        int[] skills = {BLACKSMITHING, LEATHERWORKING, ALCHEMY};
        TrainerSpell[] rows = new TrainerSpell[skills.length];
        for (int i = 0; i < skills.length; i++) {
            world.objectMgr.skillLineAbilities.ranks.put(APPRENTICES[i], new SkillLineAbility.Rank(skills[i], 1));
            world.objectMgr.skillLineAbilities.put(APPRENTICES[i], skills[i], 0, 0);
            rows[i] = new TrainerSpell(APPRENTICES[i], 10, 0);
        }
        return trainer(rows);
    }

    private int places() {
        return client.valuesField(p.guid, UpdateFields.PLAYER_CHARACTER_POINTS2);
    }

    /** TP-SL34-1014, D-69: the client disables Train as soon as a row costs more places than the character has left. */
    @Test
    void aThirdProfessionCanBeLearned() {
        assertEquals(10, p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS2), "from the login on");
        Creature trainer = professions();
        for (int i = 0; i < APPRENTICES.length; i++) {
            assertEquals(new Row(TrainerHandler.TRAINER_SPELL_GREEN, 0, 0), list(trainer).get(APPRENTICES[i]));
            buy(trainer, APPRENTICES[i]);
            assertEquals(9 - i, places());
        }
        assertTrue(p.skills.hasSkill(BLACKSMITHING) && p.skills.hasSkill(LEATHERWORKING) && p.skills.hasSkill(ALCHEMY));
    }

    /** TP-SL34-1015 */
    @Test
    void withTheLimitTheThirdProfessionWaitsForAPlace() {
        Deviation.UNLIMITED_PROFESSIONS.set(false);
        client = enter(new Account(2, "SECOND", new byte[40], 3, 1, "Win", "x86"), "Second", 1);
        p = client.session().player();
        assertEquals(2, p.getInt(UpdateFields.PLAYER_CHARACTER_POINTS2));
        Creature trainer = professions();
        assertEquals(new Row(TrainerHandler.TRAINER_SPELL_GREEN, 1, 0), list(trainer).get(APPRENTICES[0]));
        buy(trainer, APPRENTICES[0]);
        buy(trainer, APPRENTICES[1]);
        assertEquals(0, places());
        assertEquals(new Row(TrainerHandler.TRAINER_SPELL_RED, 1, 0), list(trainer).get(APPRENTICES[2]));
        buy(trainer, APPRENTICES[2]);
        assertFalse(p.skills.hasSkill(ALCHEMY));

        WowBuffer unlearn = new WowBuffer(4);
        unlearn.putU32(BLACKSMITHING);
        client.clear();
        client.handle(world, Opcodes.CMSG_UNLEARN_SKILL, unlearn.array());
        assertEquals(1, places());
        buy(trainer, APPRENTICES[2]);
        assertTrue(p.skills.hasSkill(ALCHEMY));
    }

    /** TP-SL34-1016 */
    @Test
    void aJudgedSealStaysOrGoes() {
        world.spells.catalog.putTemplate(SEAL, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 2, 0, 0, 0, 0f, 0, 0, 0,
                30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(JUDGEMENT, SpellEngine.EFFECT_SCRIPT, 0, 2, 0, 0, 0, 30f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(20185, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 0, 30, 30, 30f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0);
        p.spells.addAll(List.of(SEAL, JUDGEMENT));
        Creature foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        client.castSpell(world, SEAL, 1, 0);
        run(1_600);
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertTrue(p.hasAura(SEAL), "customized on purpose");
        run(1_600);

        Deviation.LASTING_SEALS.set(false);
        int before = foe.health();
        int icon = UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(p, SEAL);
        assertEquals(SEAL, p.getInt(icon));
        client.clear();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertTrue(foe.health() < before, "it still hits");
        assertFalse(p.hasAura(SEAL));
        assertEquals(0, client.valuesField(p.guid, icon), "the icon is gone");
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE), "and Judgement is grey");
    }

    /** TP-SL34-1019 */
    @Test
    void aNewCharacterStartsWithOrWithoutProfessions() {
        world.objectMgr.createSkills.add(new CreateSkill(0, 0, CreateSecondaries.SKILL_RIDING, 300));
        Player with = made("Withall", 3);
        assertEquals(75, with.skills.skillValue(CreateSecondaries.SKILL_RIDING));
        assertTrue(with.skills.hasSkill(Content.SKILL_COOKING) && with.skills.hasSkill(Content.SKILL_SKINNING));

        Deviation.STARTING_PROFESSIONS.set(false);
        Player without = made("Without", 3);
        for (int skill : new int[] {CreateSecondaries.SKILL_RIDING, Content.SKILL_COOKING, Content.SKILL_FIRST_AID,
                Content.SKILL_FISHING, Content.SKILL_SKINNING}) {
            assertFalse(without.skills.hasSkill(skill), "skill " + skill);
        }
        assertFalse(without.spells.contains(CreateSecondaries.SPELL_BASIC_CAMPFIRE));
        assertTrue(without.spells.contains(TravelDonkey.SPELL), "has a setting of its own");
        CreateSecondaries.grant(with);
        assertTrue(with.skills.hasSkill(Content.SKILL_COOKING), "who has it keeps it");
    }

    private Player made(String name, int clazz) {
        return world.characters.create(ACC.id(), name, 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr);
    }

    /** TP-SL34-1020 */
    @Test
    void oreBecomesCoinOnlyWithTheSetting() {
        p.skills.learnSkill(Content.SKILL_MINING, 375, 375, 5);
        p.skills.learnSkill(BLACKSMITHING, 375, 375, 5);
        p.setMoney(0);
        GameObject forge = new GameObject();
        forge.guid = 0xF110000000000001L;
        forge.type = GameObjectUse.TYPE_SPELL_FOCUS;
        forge.spellFocusId = CoinFromOre.SPELL_FOCUS_FORGE;
        forge.spellFocusDist = 10;
        forge.x = p.x;
        forge.y = p.y;
        forge.z = p.z;
        map.add(forge);
        world.objectMgr.storeNewItem(p, CoinFromOre.ITEM_COPPER_ORE, 10, world::nextItemGuid);
        world.objectMgr.storeNewItem(p, CoinFromOre.ITEM_COAL, 5, world::nextItemGuid);
        Deviation.COIN_FROM_ORE.set(false);
        useOre();
        assertEquals(0, p.money);
        Deviation.COIN_FROM_ORE.set(true);
        useOre();
        assertEquals(CoinFromOre.Tier.COPPER.copper, p.money);
    }

    private void useOre() {
        var ore = p.items.values().stream().filter(i -> i.entry == CoinFromOre.ITEM_COPPER_ORE).findFirst().orElseThrow();
        WowBuffer b = new WowBuffer(32);
        b.putU8(ore.bag == 0 ? 255 : ore.bag);
        b.putU8(ore.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(org.tbc.world.net.wow8606.UpdateBuilder.itemGuid(ore));
        b.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        run(200);
    }

    /** TP-SL34-1021: a setting that is not in the file is on, so the game stays as it was. */
    @Test
    void everySettingIsOnUntilTheFileTurnsItOff(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("mangosd.conf");
        Files.writeString(file, "LastingSeals.Enable = 0\n");
        Deviation.configure(Conf.load(file, null));
        for (Deviation each : Deviation.values()) {
            assertEquals(each != Deviation.LASTING_SEALS, each.on(), each.key);
        }
    }
}
