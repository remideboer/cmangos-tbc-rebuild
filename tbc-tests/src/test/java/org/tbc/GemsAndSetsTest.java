package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.Gems;
import org.tbc.world.spell.ItemSets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-218 to 222: gems in sockets, the bonus for matching colors, meta gems and set bonuses. */
class GemsAndSetsTest extends NpcScriptFixture {
    private static final int RED = 2;
    private static final int YELLOW = 4;
    private static final int BLUE = 8;
    private static final int HELMET = 71_000;
    private static final int GLOVES = 71_001;
    private static final int RED_GEM = 71_010;
    private static final int BLUE_GEM = 71_011;
    private static final int META_GEM = 71_012;
    private static final int UNIQUE_GEM = 71_013;
    private static final int ENCHANT = 3_900;
    private static final int BONUS_ENCHANT = 3_990;
    private static final int CONDITION = 7;
    private static final int HEAD = 0;
    private static final int HANDS = 9;
    private static final int BACKPACK = 23;
    private static final int STRENGTH_MOD = 4;
    private static final int UNIQUE = 0x80000;
    private static final int SET = 900;
    private static final int SET_POWER = 71_100;
    private static final int SET_DODGE = 71_101;
    private int strength;

    @BeforeEach
    void jewels() {
        gem(RED_GEM, RED, 8, 0, 0);
        gem(BLUE_GEM, BLUE, 9, 0, 0);
        gem(META_GEM, Gems.META, 50, CONDITION, 0);
        gem(UNIQUE_GEM, RED, 10, 0, UNIQUE);
        world.spells.rules.gems.putCondition(CONDITION, new Gems.Clause(2, 5, 0, 2));
        world.spells.rules.enchants.putGear(BONUS_ENCHANT, strength(4));
        armor(HELMET, HEAD + 1, Gems.META, RED, YELLOW);
        armor(GLOVES, HANDS + 1, RED, BLUE, 0);
        run(100);
        strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
    }

    @Test
    void aGemCountsAndLeavesTheBags() {
        Item gloves = carry(GLOVES, HANDS);
        Item red = carry(RED_GEM, BACKPACK);
        client.clear();
        socket(gloves, red, null, null);
        assertEquals(strength + 8, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(ENCHANT + 8, shown(gloves, 2));
        assertEquals(0, gloves.socketBonus, "the blue socket is empty");
        assertEquals(0, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + BACKPACK * 2));
        assertFalse(p.items.containsValue(red));
    }

    @Test
    void matchingColorsGiveTheBonusAndAnotherGemTakesItAway() {
        Item gloves = carry(GLOVES, HANDS);
        socket(gloves, carry(RED_GEM, BACKPACK), carry(BLUE_GEM, BACKPACK + 1), null);
        assertEquals(strength + 8 + 9 + 4, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(BONUS_ENCHANT, shown(gloves, 5));
        client.clear();
        socket(gloves, null, carry(RED_GEM, BACKPACK), null);
        assertEquals(strength + 8 + 8, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(0, shown(gloves, 5));
    }

    @Test
    void aMetaGemWaitsForTheOtherGems() {
        Item helmet = carry(HELMET, HEAD);
        Item gloves = carry(GLOVES, HANDS);
        socket(helmet, carry(META_GEM, BACKPACK), carry(RED_GEM, BACKPACK + 1), null);
        assertEquals(strength + 8, p.getInt(UpdateFields.UNIT_FIELD_STAT0), "one red gem of the two it asks for");
        socket(gloves, carry(RED_GEM, BACKPACK), null, null);
        assertEquals(strength + 8 + 8 + 50, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        p.items.remove(Guid.low(gloves.guid));
        p.gearStale = true;
        run(100);
        assertEquals(strength + 8, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void aGemThatDoesNotFitStaysInTheBags() {
        Item helmet = carry(HELMET, HEAD);
        Item gloves = carry(GLOVES, HANDS);
        Item meta = carry(META_GEM, BACKPACK);
        Item red = carry(RED_GEM, BACKPACK + 1);
        socket(gloves, meta, null, null);
        socket(helmet, red, null, null);
        socket(gloves, null, null, red);
        socket(gloves, red, red, null);
        socket(gloves, helmet, null, null);
        socket(red, red, null, null);
        assertTrue(p.items.values().containsAll(List.of(meta, red, helmet)));
        assertEquals(strength, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void aUniqueGemIsWornOnce() {
        Item helmet = carry(HELMET, HEAD);
        Item gloves = carry(GLOVES, HANDS);
        Item first = carry(UNIQUE_GEM, BACKPACK);
        Item second = carry(UNIQUE_GEM, BACKPACK + 1);
        client.clear();
        socket(gloves, first, second, null);
        assertEquals(76, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        socket(gloves, first, null, null);
        client.clear();
        socket(gloves, null, second, null);
        assertEquals(76, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        client.clear();
        socket(helmet, null, second, null);
        assertEquals(67, client.payload(Opcodes.SMSG_INVENTORY_CHANGE_FAILURE)[0]);
        assertTrue(p.items.containsValue(second));
        helmet.slot = BACKPACK + 5;
        socket(helmet, null, second, null);
        assertFalse(p.items.containsValue(second), "an item in the bags takes it");
    }

    @Test
    void enoughPiecesGiveTheSetBonuses() {
        world.spells.rules.sets.put(SET, new ItemSets.Set(0, 0,
                List.of(new ItemSets.Bonus(SET_POWER, 2), new ItemSets.Bonus(SET_DODGE, 3))));
        aura(SET_POWER, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 40);
        aura(SET_DODGE, AuraEngine.SPELL_AURA_MOD_DODGE_PERCENT, 5);
        for (int i = 0; i < 3; i++) {
            armor(HELMET + 20 + i, 5 + i, 0, 0, 0).itemSet = SET;
        }
        float power = p.totalAttackPowerValue();
        float dodge = p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE);
        carry(HELMET + 20, 4);
        run(100);
        assertEquals(power, p.totalAttackPowerValue(), 0.01f);
        carry(HELMET + 21, 5);
        run(100);
        assertEquals(power + 40, p.totalAttackPowerValue(), 0.01f);
        assertEquals(dodge, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
        Item last = carry(HELMET + 22, 6);
        client.clear();
        run(100);
        assertEquals(power + 40, p.totalAttackPowerValue(), 0.01f, "each bonus once");
        assertEquals(Float.floatToIntBits(dodge + 5),
                client.valuesField(p.guid, UpdateFields.PLAYER_DODGE_PERCENTAGE));
        p.items.remove(Guid.low(last.guid));
        p.gearStale = true;
        run(100);
        assertEquals(dodge, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
    }

    @Test
    void aSetForACraftAsksForItsSkill() {
        world.spells.rules.sets.put(SET, new ItemSets.Set(197, 300, List.of(new ItemSets.Bonus(SET_POWER, 1))));
        aura(SET_POWER, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 40);
        armor(HELMET + 20, 5, 0, 0, 0).itemSet = SET;
        float power = p.totalAttackPowerValue();
        carry(HELMET + 20, 4);
        run(100);
        assertEquals(power, p.totalAttackPowerValue(), 0.01f);
        p.skills.learnSkill(197, 1, 300, 0);
        p.gearStale = true;
        run(100);
        assertEquals(power, p.totalAttackPowerValue(), 0.01f, "skill 1 of 300");
    }

    /** {@code property} is also the strength it gives. */
    private void gem(int entry, int color, int property, int condition, int flags) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = 3;
        t.gemProperties = property;
        t.flags = flags;
        world.objectMgr.items.put(entry, t);
        world.spells.rules.gems.put(property, new Gems.Gem(ENCHANT + property, color), entry, condition);
        world.spells.rules.enchants.putGear(ENCHANT + property, strength(property));
    }

    private static ItemTemplate strength(int amount) {
        ItemTemplate t = new ItemTemplate();
        t.statType[0] = STRENGTH_MOD;
        t.statValue[0] = amount;
        return t;
    }

    private ItemTemplate armor(int entry, int inventoryType, int... sockets) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = Player.ITEM_CLASS_ARMOR;
        t.inventoryType = inventoryType;
        t.socketBonus = BONUS_ENCHANT;
        System.arraycopy(sockets, 0, t.socketColor, 0, sockets.length);
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private void aura(int id, int kind, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, kind, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.passives.put(id, new Passives.Row("line " + id, 1, -1, 0, 0));
    }

    private Item carry(int entry, int slot) {
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        return item;
    }

    private void socket(Item item, Item... gems) {
        WowBuffer b = new WowBuffer(32);
        b.putU64(UpdateBuilder.itemGuid(item));
        for (Item gem : gems) {
            b.putU64(gem == null ? 0 : UpdateBuilder.itemGuid(gem));
        }
        client.handle(world, Opcodes.CMSG_SOCKET_GEMS, b.array());
        run(100);
    }

    private int shown(Item item, int enchantSlot) {
        return client.valuesField(UpdateBuilder.itemGuid(item),
                UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + enchantSlot * Item.ENCHANT_FIELDS);
    }
}
