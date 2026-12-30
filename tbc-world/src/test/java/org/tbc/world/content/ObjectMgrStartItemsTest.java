package org.tbc.world.content;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.gamedata.GameData;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObjectMgrStartItemsTest {
    @TempDir
    Path tmp;

    @Test
    void sqlCreateItemsEquipMainhandThenOverflowBackpack() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        mgr.createItems.put((int) ObjectMgr.key(1, 1), List.of(new CreateItem(25, 2)));
        Player p = player(1, 1, 0);
        AtomicLong next = new AtomicLong(10);
        mgr.giveStartItems(p, next::getAndIncrement);
        Item mh = p.itemAt(0, 15);
        assertNotNull(mh);
        assertEquals(25, mh.entry);
        assertEquals(10, mh.guid);
        assertEquals(20, mh.maxDurability);
        assertEquals(20, mh.durability);
        Item bag = p.itemAt(0, 23);
        assertNotNull(bag);
        assertEquals(25, bag.entry);
        assertEquals(11, bag.guid);
        assertEquals(12, next.get());
    }

    @Test
    void charStartOutfitDbcWhenPresent() throws Exception {
        Path dbcDir = tmp.resolve("dbc");
        Files.createDirectories(dbcDir);
        writeOutfit(dbcDir.resolve("CharStartOutfit.dbc"), 1 | (1 << 8), 25);
        ObjectMgr mgr = new ObjectMgr();
        ObjectMgrLoad.load(mgr, null, tmp, GameData.NONE);
        Player p = player(1, 1, 0);
        mgr.giveStartItems(p, () -> 3L);
        Item mh = p.itemAt(0, 15);
        assertNotNull(mh);
        assertEquals(25, mh.entry);
        assertEquals(1542, mh.displayId);
    }

    /** TP-SL34-163 — Player::Create: 200 arrows in the quiver and in the ammo slot, 4 breads, 2 waters. */
    @Test
    void outfitShouldGiveAHunterAFullQuiverAndAMeal() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        item(mgr, 2512, 6, 2, 24, 200, 200).bagFamily = 1;
        ItemTemplate quiver = item(mgr, 2101, 11, 2, 18, 1, 1);
        quiver.bagFamily = 1;
        quiver.containerSlots = 6;
        item(mgr, 990_001, 0, 5, 0, 5, 20).spellCategory[0] = 11;
        item(mgr, 990_002, 0, 5, 0, 5, 20).spellCategory[0] = 59;
        item(mgr, 990_003, 0, 5, 0, 1, 1).spellCategory[0] = 11;
        item(mgr, 990_004, 0, 5, 0, 1, 1).spellCategory[0] = 59;
        item(mgr, 990_005, 0, 5, 0, 1, 1);
        item(mgr, 990_006, 0, 0, 0, 5, 20);
        mgr.startOutfit.put(4 | (3 << 8), List.of(2512, 2101, 990_001, 990_002, 990_003, 990_004, 990_005, 990_006,
                999_999));
        Player p = player(4, 3, 0);
        AtomicLong next = new AtomicLong(10);
        mgr.giveStartItems(p, next::getAndIncrement);
        Item arrows = p.itemAt(19, 0);
        assertNotNull(arrows);
        assertEquals(2512, arrows.entry);
        assertEquals(200, arrows.count);
        assertEquals(2512, p.getInt(UpdateFields.PLAYER_AMMO_ID));
        assertEquals(6, p.itemAt(0, 19).containerSlots);
        assertEquals(List.of(4, 2, 1, 1, 1, 5), java.util.stream.IntStream.rangeClosed(990_001, 990_006)
                .mapToObj(id -> ItemStore.carried(p, id)).toList());
    }

    /** Without a quiver, or with a pouch for bullets, the arrows stay in the backpack; they still are the ammunition. */
    @Test
    void outfitWithoutAFittingQuiverShouldKeepTheArrowsInTheBackpack() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        item(mgr, 2512, 6, 2, 24, 200, 200).bagFamily = 1;
        ItemTemplate pouch = item(mgr, 2102, 11, 3, 18, 1, 1);
        pouch.bagFamily = 2;
        pouch.containerSlots = 6;
        mgr.startOutfit.put(4 | (3 << 8), List.of(2512, 2102));
        Player p = player(4, 3, 0);
        AtomicLong next = new AtomicLong(10);
        mgr.giveStartItems(p, next::getAndIncrement);
        assertEquals(200, p.itemAt(0, 23).count);
        assertEquals(2512, p.getInt(UpdateFields.PLAYER_AMMO_ID));
    }

    private static ItemTemplate item(ObjectMgr mgr, int entry, int itemClass, int subClass, int inventoryType,
                                     int buyCount, int stackable) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.inventoryType = inventoryType;
        t.buyCount = buyCount;
        t.stackable = stackable;
        mgr.items.put(entry, t);
        return t;
    }

    @Test
    void missingOutfitDbcIsNoOp() {
        ObjectMgr mgr = new ObjectMgr();
        ObjectMgrLoad.load(mgr, null, tmp, GameData.NONE);
        assertTrue(mgr.startOutfit.isEmpty());
        Player p = player(1, 1, 0);
        mgr.giveStartItems(p, () -> 1L);
        assertNull(p.itemAt(0, 15));
    }

    @Test
    void skipUnknownItemAndFillVisuals() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        mgr.createItems.put((int) ObjectMgr.key(1, 1), List.of(
                new CreateItem(999999, 1),
                new CreateItem(25, 1)));
        Player p = player(1, 1, 0);
        mgr.giveStartItems(p, () -> 5L);
        assertEquals(1, p.items.size());
        Item it = p.items.get(5);
        it.displayId = 0;
        it.inventoryType = 0;
        mgr.fillItemVisuals(p);
        assertEquals(1542, it.displayId);
        assertEquals(21, it.inventoryType);
    }

    @Test
    void gnomeCreateSkillsIncludeCommonAndDefense() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.createSkills.add(new CreateSkill(0, 0, 95, 0));
        mgr.createSkills.add(new CreateSkill(1101, 0, ChrStatic.SKILL_LANG_COMMON, 0));
        mgr.createSkills.add(new CreateSkill(64, 0, ChrStatic.SKILL_LANG_GNOMISH, 0));
        mgr.createSkills.add(new CreateSkill(690, 0, ChrStatic.SKILL_LANG_ORCISH, 0));
        Player p = player(7, 1, 0);
        p.level = 1;
        mgr.applyCreateSkills(p);
        p.applyCreateFields();
        assertTrue(p.skills.hasSkill(95));
        assertTrue(p.skills.hasSkill(ChrStatic.SKILL_LANG_COMMON));
        assertTrue(p.skills.hasSkill(ChrStatic.SKILL_LANG_GNOMISH));
        assertFalse(p.skills.hasSkill(ChrStatic.SKILL_LANG_ORCISH));
    }

    @Test
    void applyCreateWhenHunterShouldLearnSkinningAndCarryKnife() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player hunter = player(1, 3, 0);
        hunter.level = 1;
        AtomicLong next = new AtomicLong(40);
        mgr.applyCreateSkills(hunter);
        mgr.giveStartItems(hunter, next::getAndIncrement);
        assertTrue(hunter.skills.skillValue(Content.SKILL_SKINNING) >= 1);
        assertTrue(hunter.items.values().stream().anyMatch(i -> i.entry == Content.ITEM_SKINNING_KNIFE));
        Player warrior = player(1, 1, 0);
        warrior.level = 1;
        mgr.applyCreateSkills(warrior);
        mgr.giveStartItems(warrior, () -> 50L);
        assertEquals(0, warrior.skills.skillValue(Content.SKILL_SKINNING));
        assertTrue(warrior.items.values().stream().noneMatch(i -> i.entry == Content.ITEM_SKINNING_KNIFE));
    }

    @Test
    void applyCreateSkillsWhenAnyClassShouldLearnSecondaryProfessions() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        for (int clazz : new int[]{1, 3, 6}) {
            Player p = player(1, clazz, 0);
            p.level = 1;
            mgr.applyCreateSkills(p);
            mgr.grantCreateSecondaries(p);
            assertEquals(1, p.skills.skillValue(Content.SKILL_FIRST_AID), "class " + clazz);
            assertEquals(1, p.skills.skillValue(Content.SKILL_COOKING), "class " + clazz);
            assertEquals(1, p.skills.skillValue(Content.SKILL_FISHING), "class " + clazz);
            assertEquals(1, p.skills.skillStep(Content.SKILL_FIRST_AID), "class " + clazz);
            assertEquals(1, p.skills.skillStep(Content.SKILL_COOKING), "class " + clazz);
            assertEquals(1, p.skills.skillStep(Content.SKILL_FISHING), "class " + clazz);
            assertEquals(75, p.skills.skillMax(Content.SKILL_FIRST_AID));
            assertEquals(75, p.skills.skillMax(Content.SKILL_COOKING));
            assertEquals(75, p.skills.skillMax(Content.SKILL_FISHING));
            assertEquals(75, p.skills.skillValue(CreateSecondaries.SKILL_RIDING), "class " + clazz);
            assertEquals(75, p.skills.skillMax(CreateSecondaries.SKILL_RIDING));
            assertEquals(1, p.skills.skillStep(CreateSecondaries.SKILL_RIDING), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_APPRENTICE_FIRST_AID), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_APPRENTICE_COOKING), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_BASIC_CAMPFIRE), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_APPRENTICE_FISHING), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_APPRENTICE_RIDING), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_HERB_BAKED_EGG), "class " + clazz);
            assertTrue(p.spells.contains(CreateSecondaries.SPELL_LINEN_BANDAGE), "class " + clazz);
            int spellCount = p.spells.size();
            mgr.grantCreateSecondaries(p);
            assertEquals(spellCount, p.spells.size(), "idempotent spell grant");
        }
    }

    @Test
    void grantCreateSecondariesWhenStepZeroShouldBumpApprenticeStep() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = player(1, 1, 0);
        p.level = 1;
        p.skills.learnSkill(Content.SKILL_COOKING, 1, 75, 0);
        mgr.grantCreateSecondaries(p);
        assertEquals(1, p.skills.skillStep(Content.SKILL_COOKING));
        assertEquals(1, p.skills.skillValue(Content.SKILL_COOKING));
    }

    @Test
    void talentDbcWhenPresentShouldReplaceSeedRow() throws Exception {
        Path dbcDir = tmp.resolve("dbc");
        Files.createDirectories(dbcDir);
        writeTalent(dbcDir.resolve("Talent.dbc"), 124, 161, 12282);
        writeTalentTab(dbcDir.resolve("TalentTab.dbc"), 161, 1);
        ObjectMgr mgr = new ObjectMgr();
        ObjectMgrLoad.load(mgr, null, tmp, GameData.NONE);
        Talent t = mgr.talents.get(124);
        assertNotNull(t);
        assertEquals(12282, t.rank0());
        assertEquals(1, mgr.talentTabs.get(161).classMask());
    }

    @Test
    void missingTalentDbcKeepsSeed() {
        ObjectMgr mgr = new ObjectMgr();
        ObjectMgrLoad.load(mgr, null, tmp, GameData.NONE);
        assertEquals(12282, mgr.talents.get(124).rank0());
    }

    private static Player player(int race, int clazz, int gender) {
        Player p = new Player();
        p.guid = 1;
        p.race = race;
        p.clazz = clazz;
        p.gender = gender;
        return p;
    }

    private static void writeOutfit(Path file, int rcg, int itemId) throws Exception {
        int recSize = 56;
        ByteBuffer b = ByteBuffer.allocate(20 + recSize + 1).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457);
        b.putInt(1);
        b.putInt(14);
        b.putInt(recSize);
        b.putInt(1);
        b.putInt(1);
        b.putInt(rcg);
        b.putInt(itemId);
        for (int i = 0; i < 11; i++) {
            b.putInt(0);
        }
        b.put((byte) 0);
        Files.write(file, b.array());
    }

    private static void writeTalent(Path file, int id, int tab, int rank0) throws Exception {
        int fields = 21;
        int recSize = fields * 4;
        ByteBuffer b = ByteBuffer.allocate(20 + recSize + 1).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457);
        b.putInt(1);
        b.putInt(fields);
        b.putInt(recSize);
        b.putInt(1);
        b.putInt(id);
        b.putInt(tab);
        b.putInt(0);
        b.putInt(0);
        b.putInt(rank0);
        for (int i = 0; i < 16; i++) {
            b.putInt(0);
        }
        b.put((byte) 0);
        Files.write(file, b.array());
    }

    private static void writeTalentTab(Path file, int id, int classMask) throws Exception {
        int fields = 21;
        int recSize = fields * 4;
        ByteBuffer b = ByteBuffer.allocate(20 + recSize + 1).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457);
        b.putInt(1);
        b.putInt(fields);
        b.putInt(recSize);
        b.putInt(1);
        b.putInt(id);
        for (int i = 0; i < 19; i++) {
            b.putInt(0);
        }
        b.putInt(classMask);
        b.put((byte) 0);
        Files.write(file, b.array());
    }
}
