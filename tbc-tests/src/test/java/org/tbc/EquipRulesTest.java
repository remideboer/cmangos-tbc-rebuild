package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Outfit;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.InventoryHandler;
import org.tbc.world.spell.Proficiencies;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-385 to 389: who may wear what, and when. */
class EquipRulesTest extends NpcScriptFixture {
    private static final int CHEST = 4;
    private static final int MAIN_HAND = Player.EQUIPMENT_SLOT_MAINHAND;
    private static final int OFF_HAND = Player.EQUIPMENT_SLOT_OFFHAND;
    private static final int FIRST_BAG = Player.INVENTORY_SLOT_BAG_START;
    private static final int BACKPACK = 30;
    private static final int ARMOR = Player.ITEM_CLASS_ARMOR;
    private static final int WEAPON = Player.ITEM_CLASS_WEAPON;
    private static final int QUIVER = 11;
    private static final int AMMO_POUCH = 3;
    private static final int PLATE = 4;
    private static final int LEATHER = 2;
    private static final int SWORD_SKILL_KIND = 7;
    private static final int JEWELCRAFTING = 755;
    private static final int CAST = 70_950;
    private static final int CLICKED = 70_951;

    private static final int MAIL = 8737;
    private static final int MACES = 198;
    private static final int DUAL_WIELD = 674;

    private int nextEntry = 70_900;

    @BeforeEach
    void bare() {
        p.items.clear();
        p.level = 20;
        p.addArmorProficiency(1 << LEATHER);
        p.addWeaponProficiency(1 << SWORD_SKILL_KIND);
    }

    /** TP-SL34-385 */
    @Test
    void aRefusalSaysWhatIsMissing() {
        assertRefused(EquipRules.NEVER, vest(t -> t.allowableClass = 1 << 7));
        assertRefused(EquipRules.NEVER, vest(t -> t.allowableRace = 1 << 4));
        assertRefused(EquipRules.PROFICIENCY, vest(t -> t.subClass = PLATE));
        assertRefused(EquipRules.PROFICIENCY, vest(t -> t.requiredSkill = JEWELCRAFTING));
        p.skills.learnSkill(JEWELCRAFTING, 50, 75, 1);
        assertRefused(EquipRules.SKILL, vest(t -> {
            t.requiredSkill = JEWELCRAFTING;
            t.requiredSkillRank = 100;
        }));
        assertRefused(EquipRules.PROFICIENCY, vest(t -> t.requiredSpell = 9_999));
        assertRefused(EquipRules.NOT_EQUIPPABLE, vest(t -> t.inventoryType = 0));
        WowBuffer level = assertRefused(EquipRules.LEVEL, vest(t -> t.requiredLevel = 40));
        level.getU64();
        level.getU8();
        assertEquals(40, level.getU32(), "You must reach level 40 to use that item.");
    }

    /** TP-SL34-385 */
    @Test
    void whoMeetsThemWearsIt() {
        p.skills.learnSkill(JEWELCRAFTING, 100, 150, 1);
        p.spells.add(9_999);
        assertWorn(vest(t -> {
            t.requiredLevel = 20;
            t.requiredSkill = JEWELCRAFTING;
            t.requiredSkillRank = 100;
            t.requiredSpell = 9_999;
            t.allowableClass = 1;
            t.allowableRace = 1;
        }), CHEST);
        assertWorn(item(BACKPACK, t -> set(t, 28, ARMOR, 7)), 17);
        p.items.clear();
        assertWorn(item(BACKPACK, t -> set(t, 17, WEAPON, 20)), MAIN_HAND);
    }

    /** TP-SL34-385: Hero is classless and wears what it finds, as before. */
    @Test
    void theHeroWearsWhatNoClassMay() {
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        assertWorn(vest(t -> {
            t.allowableClass = 1 << 7;
            t.requiredLevel = 70;
            t.subClass = PLATE;
        }), CHEST);
    }

    /** TP-SL34-399: a right click on a potion, a scroll or a grimoire. */
    @Test
    void whatIsAboveTheLevelStaysInTheBag() {
        spell(CLICKED, SpellEngine.EFFECT_APPLY_AURA, 29, 5);
        Item potion = item(BACKPACK, t -> {
            t.requiredLevel = 21;
            t.spellId[0] = CLICKED;
            t.spellCharges[0] = -1;
        });
        click(potion);
        WowBuffer answer = assertAnswer(EquipRules.LEVEL, potion);
        answer.getU64();
        answer.getU8();
        assertEquals(21, answer.getU32());
        assertFalse(p.hasAura(CLICKED));
        assertTrue(p.items.containsValue(potion));

        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        click(potion);
        assertTrue(p.hasAura(CLICKED), "a Hero uses what it finds, as before");
        p.clazz = 1;
        p.level = 21;
        Item second = item(BACKPACK, t -> {
            t.requiredLevel = 21;
            t.spellId[0] = CLICKED;
            t.spellCharges[0] = -1;
        });
        click(second);
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertFalse(p.items.containsValue(second));
    }

    private void click(Item item) {
        client.clear();
        WowBuffer b = new WowBuffer(20);
        b.putU8(255);
        b.putU8(item.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(item));
        b.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());
        run(100);
    }

    /** TP-SL34-386 */
    @Test
    void armorStaysOnInCombatAndWeaponsChange() {
        Item worn = vest(t -> { });
        assertWorn(worn, CHEST);
        Item other = vest(t -> { });
        Item sword = item(BACKPACK + 1, t -> set(t, 13, WEAPON, SWORD_SKILL_KIND));
        p.inCombat = true;
        equip(other);
        assertAnswer(EquipRules.IN_COMBAT, worn);
        swap(CHEST, BACKPACK + 5);
        assertAnswer(EquipRules.IN_COMBAT, worn);
        client.clear();
        client.handle(world, Opcodes.CMSG_AUTOSTORE_BAG_ITEM, new byte[] {(byte) 255, CHEST, (byte) 255});
        assertAnswer(EquipRules.IN_COMBAT, worn);
        client.clear();
        client.handle(world, Opcodes.CMSG_DESTROYITEM, new byte[] {(byte) 255, CHEST, 0, 0, 0, 0});
        assertAnswer(EquipRules.IN_COMBAT, worn);
        assertEquals(CHEST, worn.slot);
        assertWorn(sword, MAIN_HAND);
    }

    /** TP-SL34-386 */
    @Test
    void theStunnedTheDeadAndTheCasterWait() {
        Item vest = vest(t -> { });
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        assertRefused(EquipRules.STUNNED, vest);
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_STUNNED);
        spell(CAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 3_000);
        p.spells.add(CAST);
        client.castSpell(world, CAST, 1, npc(MONSTER, 5).guid);
        assertRefused(InventoryHandler.EQUIP_ERR_CANT_DO_RIGHT_NOW, vest);
        run(8_000);
        p.inCombat = false;
        assertWorn(vest, CHEST);
        p.setHealth(0);
        swap(CHEST, BACKPACK);
        assertAnswer(EquipRules.DEAD, vest);
    }

    /** TP-SL34-387 */
    @Test
    void aTwoHanderSendsTheShieldToTheBags() {
        Item shield = item(BACKPACK, t -> set(t, 14, ARMOR, 6));
        p.addArmorProficiency(1 << 6);
        assertWorn(shield, OFF_HAND);
        Item great = item(BACKPACK, t -> set(t, 17, WEAPON, SWORD_SKILL_KIND));
        assertWorn(great, MAIN_HAND);
        assertNull(p.itemAt(0, OFF_HAND));
        assertEquals(0, client.valuesField(p.guid, field(OFF_HAND)));
        assertEquals(0, client.valuesField(p.guid, Outfit.visibleItemEntryField(OFF_HAND)));
        assertTrue(shield.slot >= Player.INVENTORY_SLOT_ITEM_START);
        equip(shield);
        assertAnswer(EquipRules.TWO_HANDER_IN_USE, shield);
    }

    /** TP-SL34-387 */
    @Test
    void withFullBagsTheTwoHanderStaysInTheBags() {
        p.addArmorProficiency(1 << 6);
        Item shield = item(BACKPACK, t -> set(t, 14, ARMOR, 6));
        assertWorn(shield, OFF_HAND);
        Item great = item(BACKPACK, t -> set(t, 17, WEAPON, SWORD_SKILL_KIND));
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END; slot++) {
            if (slot != BACKPACK) {
                item(slot, t -> { });
            }
        }
        assertRefused(EquipRules.CANT_BE_SWAPPED, great);
        Item sack = item(FIRST_BAG, t -> { });
        sack.itemClass = 1;
        sack.containerSlots = 4;
        assertWorn(great, MAIN_HAND);
        assertEquals(shield, p.itemAt(0, BACKPACK), "where the two-hander came from");
    }

    /** TP-SL34-388 */
    @Test
    void theSecondWeaponGoesInTheOffHandWithDualWield() {
        p.setCanDualWield(true);
        assertWorn(item(BACKPACK, t -> set(t, 13, WEAPON, SWORD_SKILL_KIND)), MAIN_HAND);
        assertWorn(item(BACKPACK, t -> set(t, 13, WEAPON, SWORD_SKILL_KIND)), OFF_HAND);
        assertWorn(item(BACKPACK, t -> set(t, 13, WEAPON, SWORD_SKILL_KIND)), MAIN_HAND);
    }

    /** TP-SL34-388 */
    @Test
    void oneOfAKindAndOneQuiver() {
        Item first = item(BACKPACK, t -> {
            set(t, 11, ARMOR, 0);
            t.flags = 0x80000;
        });
        assertWorn(first, 10);
        Item second = new Item(world.nextItemGuid(), first.entry);
        second.slot = BACKPACK;
        p.items.put(Guid.low(second.guid), second);
        assertRefused(EquipRules.UNIQUE, second);

        assertWorn(item(BACKPACK + 1, t -> set(t, 18, QUIVER, 2)), FIRST_BAG);
        assertRefused(EquipRules.ONE_QUIVER, item(BACKPACK + 1, t -> set(t, 18, QUIVER, 2)));
        p.items.values().removeIf(i -> i.slot == FIRST_BAG);
        assertWorn(item(BACKPACK + 2, t -> set(t, 18, QUIVER, AMMO_POUCH)), FIRST_BAG);
        assertRefused(EquipRules.ONE_AMMO_POUCH, item(BACKPACK + 2, t -> set(t, 18, QUIVER, 2)));
    }

    /** TP-SL34-389 */
    @Test
    void armorDraggedOutOfABagCounts() {
        Item sack = item(FIRST_BAG, t -> { });
        sack.itemClass = 1;
        sack.containerSlots = 10;
        int armor = p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        Item vest = item(2, t -> {
            set(t, 5, ARMOR, LEATHER);
            t.armor = 60;
        });
        vest.bag = FIRST_BAG;
        drag(FIRST_BAG, 2, 255, CHEST);
        assertEquals(armor + 60, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(vest.entry, client.valuesField(p.guid, Outfit.visibleItemEntryField(CHEST)));
        drag(255, CHEST, FIRST_BAG, 2);
        assertEquals(armor, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RESISTANCES));
        assertEquals(0, client.valuesField(p.guid, Outfit.visibleItemEntryField(CHEST)));
    }

    private Item vest(Consumer<ItemTemplate> change) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == BACKPACK);
        return item(BACKPACK, t -> {
            set(t, 5, ARMOR, LEATHER);
            change.accept(t);
        });
    }

    private static void set(ItemTemplate t, int inventoryType, int itemClass, int subClass) {
        t.inventoryType = inventoryType;
        t.itemClass = itemClass;
        t.subClass = subClass;
    }

    private Item item(int slot, Consumer<ItemTemplate> change) {
        ItemTemplate t = new ItemTemplate();
        t.entry = nextEntry++;
        t.name = "Item " + t.entry;
        change.accept(t);
        world.objectMgr.items.put(t.entry, t);
        Item item = new Item(world.nextItemGuid(), t.entry);
        item.slot = slot;
        p.items.put(Guid.low(item.guid), item);
        return item;
    }

    private void equip(Item item) {
        client.clear();
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM,
                new byte[] {(byte) (item.bag == 0 ? 255 : item.bag), (byte) item.slot});
    }

    private void swap(int from, int to) {
        drag(255, from, 255, to);
    }

    private void drag(int fromBag, int from, int toBag, int to) {
        client.clear();
        client.handle(world, Opcodes.CMSG_SWAP_ITEM, new byte[] {(byte) toBag, (byte) to, (byte) fromBag, (byte) from});
    }

    private void assertWorn(Item item, int slot) {
        equip(item);
        assertFalse(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), () -> "refused for "
                + client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        assertEquals(slot, item.slot);
        assertEquals((int) UpdateBuilder.itemGuid(item), client.valuesField(p.guid, field(slot)));
    }

    /** The packet, read up to and including the first item. */
    private WowBuffer assertRefused(int reason, Item item) {
        int at = item.slot;
        equip(item);
        assertEquals(at, item.slot);
        return assertAnswer(reason, item);
    }

    private WowBuffer assertAnswer(int reason, Item item) {
        assertTrue(client.saw(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE), "refused for " + reason);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE));
        assertEquals(reason, b.getU8());
        assertEquals(UpdateBuilder.itemGuid(item), b.getU64());
        return b;
    }

    private static int field(int slot) {
        return UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + slot * 2;
    }

    /** TP-SL34-390 */
    @Test
    void theSpellbookSaysWhatAPlayerCanWearAndWield() {
        world.spells.rules.proficiencies.put(MAIL, new Proficiencies.Taught(ARMOR, 1 << 3, false));
        world.spells.rules.proficiencies.put(MACES, new Proficiencies.Taught(WEAPON, 1 << 4, false));
        world.spells.rules.proficiencies.put(DUAL_WIELD, new Proficiencies.Taught(-1, 0, true));
        Item vest = vest(t -> t.subClass = 3);
        assertRefused(EquipRules.PROFICIENCY, vest);

        p.spells.addAll(List.of(MAIL, MACES, DUAL_WIELD));
        client.clear();
        run(200);
        assertEquals(List.of("2:" + (1 << SWORD_SKILL_KIND | 1 << 4), "4:" + (1 << LEATHER | 1 << 3)), told());
        assertWorn(vest, 4);
        client.clear();
        run(1_000);
        assertEquals(List.of(), told(), "once is enough");

        assertWorn(item(BACKPACK, t -> set(t, 13, WEAPON, 4)), MAIN_HAND);
        assertWorn(item(BACKPACK, t -> set(t, 13, WEAPON, 4)), OFF_HAND);
        p.spells.remove((Integer) DUAL_WIELD);
        run(200);
        assertFalse(p.canDualWield());

        client.clear();
        world.spells.rules.proficiencies.login(p);
        assertEquals(2, told().size(), "a client that logs in knows nothing yet");
    }

    /** TP-SL34-390 */
    @Test
    void loginTellsTheClientWhatThePlayerCanWear() {
        world.spells.rules.proficiencies.put(MAIL, new Proficiencies.Taught(ARMOR, 1 << 3, false));
        p.spells.add(MAIL);
        client.session().logout(world, true);
        client.clear();
        client.login(world, p.guid);
        assertTrue(told().stream().anyMatch(t -> t.startsWith("4:")), told().toString());
        assertTrue(client.opcodes.indexOf(Opcodes.SMSG_SET_PROFICIENCY) < client.opcodes.indexOf(Opcodes.SMSG_UPDATE_OBJECT),
                "before the items arrive");
    }

    /** Kind of item and the subclasses, as in SMSG_SET_PROFICIENCY. */
    private List<String> told() {
        List<String> all = new ArrayList<>();
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) == Opcodes.SMSG_SET_PROFICIENCY) {
                WowBuffer b = new WowBuffer(client.payloads.get(i));
                all.add(b.getU8() + ":" + b.getU32());
            }
        }
        return all;
    }
}
