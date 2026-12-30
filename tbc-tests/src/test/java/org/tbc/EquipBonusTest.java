package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Outfit;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.WeaponEnchants;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-173 to 177: worn items and enchants do what their tooltip says. */
class EquipBonusTest extends NpcScriptFixture {
    private static final int RING = 70_001;
    private static final int SWORD = 70_002;
    private static final int LINE = 70_200;
    private static final int BLAST = 70_102;
    private static final int ROT = 70_103;
    private static final int MEND = 70_104;
    private static final int MAGIC = 126;
    private static final int FIRST_RING = 10;
    private static final int SECOND_RING = 11;
    private static final int BACKPACK = 23;
    private static final int ENCHANT_SPELL = 70_105;
    private static final int ENCHANT = 1_900;
    private static final int HOLY_STRENGTH = 20_007;
    private static final int LOWLEVEL = 0x2D;
    private static final int WRONG_ITEM = 0x1B;

    @Test
    void spellDamageOnARingMakesDirectAndPeriodicSpellsHitHarder() {
        ring(aura(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, MAGIC, 50));
        scaled(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 1f);
        scaled(ROT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 30, 0.2f);
        Creature foe = npc(MONSTER, 3);
        assertEquals(100, lost(foe, BLAST));

        Item ring = wear(RING, FIRST_RING);

        assertEquals(50, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2));
        assertEquals(150, lost(foe, BLAST));
        wear(RING, SECOND_RING);
        assertEquals(200, lost(foe, BLAST), "the same line on two rings counts twice");
        client.castSpell(world, ROT, 1, foe.guid);
        int before = foe.health();
        run(1_100);
        assertEquals(30 + 20, before - foe.health(), "a fifth of the bonus in every tick");

        swap(ring.slot, BACKPACK);
        assertEquals(50, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS + 2));
        before = foe.health();
        run(1_000);
        assertEquals(50, before - foe.health(), "a running spell keeps the bonus it started with");
    }

    @Test
    void healingOnARingMakesHealsAndTheirTicksBigger() {
        ring(aura(AuraEngine.SPELL_AURA_MOD_HEALING_DONE, MAGIC, 40));
        scaled(MEND, SpellEngine.EFFECT_HEAL, 0, 100, 1f);
        scaled(ROT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 30, 0.5f);
        wear(RING, FIRST_RING);
        assertEquals(40, client.valuesField(p.guid, UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS));
        p.setHealth(1_000);
        client.castSpell(world, MEND, 1, p.guid);
        assertEquals(1_140, p.health());
        client.castSpell(world, ROT, 1, p.guid);
        client.clear();
        run(1_100);
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_PERIODICAURALOG));
        log.getPackedGuid();
        log.getPackedGuid();
        log.getU32();
        log.getU32();
        log.getU32();
        assertEquals(50, log.getU32());
    }

    @Test
    void theOtherLinesReachTheSheet() {
        sheet(AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 24, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
        sheet(AuraEngine.SPELL_AURA_MOD_RANGED_ATTACK_POWER, 0, 24, UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS);
        sheet(AuraEngine.SPELL_AURA_MOD_RATING, 1 << 19, 14, UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + 19);
        sheet(AuraEngine.SPELL_AURA_MOD_RESISTANCE, 4, 10, UpdateFields.UNIT_FIELD_RESISTANCES + 2);
        sheet(AuraEngine.SPELL_AURA_MOD_SHIELD_BLOCKVALUE, 0, 12, UpdateFields.PLAYER_SHIELD_BLOCK);
        sheet(AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE, 124, -20, UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE);
        sheet(AuraEngine.SPELL_AURA_MOD_STAT, 0, 9, UpdateFields.UNIT_FIELD_STAT0);
        ring(aura(AuraEngine.SPELL_AURA_MOD_POWER_REGEN, 0, 10));
        float before = p.recovery.manaRegenFromStatPerSecond();
        Item ring = wear(RING, FIRST_RING);
        assertEquals(before + 2f, p.recovery.manaRegenFromStatPerSecond(), 0.01, "10 mana per 5 seconds");
        swap(ring.slot, BACKPACK);
        assertEquals(before, p.recovery.manaRegenFromStatPerSecond(), 0.01);
    }

    private void sheet(int aura, int misc, int amount, int field) {
        ring(aura(aura, misc, amount));
        int before = p.getInt(field);
        Item ring = wear(RING, FIRST_RING);
        assertEquals(before + amount, client.valuesField(p.guid, field));
        swap(ring.slot, BACKPACK);
        assertEquals(before, client.valuesField(p.guid, field));
        p.items.remove(Guid.low(ring.guid));
    }

    @Test
    void armorPenetrationLetsAPhysicalHitThrough() {
        Creature foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 500);
        spell(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1_000);
        p.spells.add(BLAST);
        assertTrue(lost(foe, BLAST) < 900);
        ring(aura(AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE, 1, -600));
        wear(RING, FIRST_RING);
        assertEquals(1_000, lost(foe, BLAST));
    }

    /** The line behind Adamantite Sharpening Stone. */
    @Test
    void weaponDamageMakesTheSwingHarderAndNotTheSpell() {
        ring(aura(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 1, 12));
        wear(SWORD, Player.EQUIPMENT_SLOT_MAINHAND);
        float low = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);
        wear(RING, FIRST_RING);
        assertEquals(low + 12, Float.intBitsToFloat(client.valuesField(p.guid, UpdateFields.UNIT_FIELD_MINDAMAGE)), 0.01);
        assertEquals(0, p.spellBaseDamageBonusDone(4));
    }

    @Test
    void attackPowerForAFormCountsInThatFormOnly() {
        ring(aura(AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 200));
        world.spells.rules.equip.putForms(LINE + AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 1 << (Unit.FORM_CAT - 1));
        wear(RING, FIRST_RING);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        p.setInt(UpdateFields.UNIT_FIELD_BYTES_2, Unit.FORM_CAT << 24);
        run(100);
        assertEquals(200, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        p.setInt(UpdateFields.UNIT_FIELD_BYTES_2, 0);
        run(100);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    @Test
    void anEnchantIsShownCountsAndSurvivesTheLogout() {
        ItemTemplate adds = new ItemTemplate();
        adds.statType[0] = 4;
        adds.statValue[0] = 15;
        adds.dmgMin[0] = 7;
        world.spells.rules.enchants.putGear(ENCHANT, adds);
        enchantSpell(20);
        Item sword = wear(SWORD, Player.EQUIPMENT_SLOT_MAINHAND);
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        float damage = p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE);

        enchant(sword);

        assertEquals(ENCHANT, client.valuesField(UpdateBuilder.itemGuid(sword), UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1));
        assertEquals(ENCHANT, client.valuesField(p.guid, Outfit.visibleItemEntryField(Player.EQUIPMENT_SLOT_MAINHAND) + 1));
        run(100);
        assertEquals(strength + 15, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
        assertTrue(p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE) >= damage + 7);
        sword.tempEnchant = 323;
        sword.tempEnchantMs = 3_600_000;
        sword.tempEnchantUntilMs = world.nowMs() + 1_800_000;

        world.characters.save(p);
        Player back = world.characters.load(ACC.id(), Guid.low(p.guid), world.objectMgr);
        Item kept = back.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND);
        assertEquals(ENCHANT, kept.enchant);
        assertEquals(323, kept.tempEnchant);
        assertEquals(strength + 15, back.getInt(UpdateFields.UNIT_FIELD_STAT0));

        client.clear();
        client.login(world, p.guid);
        WowBuffer time = new WowBuffer(client.payload(Opcodes.SMSG_ITEM_ENCHANT_TIME_UPDATE));
        assertEquals(UpdateBuilder.itemGuid(sword), time.getU64());
        assertEquals(1, time.getU32());
        assertEquals(1_800, time.getU32(), "the client only counts down what it is told");
    }

    @Test
    void anEnchantIsRefusedOnTheWrongItem() {
        ring(aura(AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0, 1));
        enchantSpell(20);
        Item ring = wear(RING, FIRST_RING);
        enchant(ring);
        assertEquals(WRONG_ITEM, refused());
        assertEquals(0, ring.enchant);
        enchantSpell(200);
        Item sword = wear(SWORD, Player.EQUIPMENT_SLOT_MAINHAND);
        enchant(sword);
        assertEquals(LOWLEVEL, refused());
        assertEquals(0, sword.enchant);
    }

    @Test
    void crusaderStrengthensTheOneWhoStrikes() {
        spell(HOLY_STRENGTH, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 100);
        world.spells.rules.auraTargets.put(HOLY_STRENGTH, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {1, 0, 0}, new int[3]));
        world.spells.rules.enchants.put(ENCHANT, new WeaponEnchants.Proc(HOLY_STRENGTH, 0));
        world.spells.rules.enchants.putPerMinute(HOLY_STRENGTH, 60f);
        Item sword = wear(SWORD, Player.EQUIPMENT_SLOT_MAINHAND);
        sword.enchant = ENCHANT;
        Creature foe = npc(MONSTER, 3);
        world.meleeHit(p, foe);
        assertTrue(p.auras.stream().anyMatch(a -> a.spellId() == HOLY_STRENGTH));
        assertFalse(foe.auras.stream().anyMatch(a -> a.spellId() == HOLY_STRENGTH));
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    /** TP-SL34-633 */
    @Test
    void aHigherRankOfFrostbrandGoesOffAsOftenAsTheFirst() {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        world.spells.rules.enchants.put(ENCHANT, new WeaponEnchants.Proc(BOLT, 0));
        world.spells.rules.enchants.putPerMinute(BOLT - 1, 60f);
        Item sword = wear(SWORD, Player.EQUIPMENT_SLOT_MAINHAND);
        sword.tempEnchant = ENCHANT;
        Creature foe = npc(MONSTER, 3);
        world.meleeHit(p, foe);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "a rank of nothing goes off by the speed of the weapon");
        world.spells.rules.stacking.putRank(BOLT, BOLT - 1, 2);
        world.meleeHit(p, foe);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    private int refused() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        assertEquals(ENCHANT_SPELL, b.getU32());
        return b.getU8();
    }

    private void enchantSpell(int itemLevel) {
        world.spells.catalog.putTemplate(ENCHANT_SPELL, SpellEngine.EFFECT_ENCHANT_ITEM, 0, 1, 0, 1, 1, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, ENCHANT, 0, 0);
        world.spells.rules.enchants.putFits(ENCHANT_SPELL, new WeaponEnchants.Fits(Player.ITEM_CLASS_WEAPON, 0, 0, itemLevel));
        p.spells.add(ENCHANT_SPELL);
    }

    private void enchant(Item item) {
        client.clear();
        WowBuffer b = new WowBuffer(32);
        b.putU32(ENCHANT_SPELL);
        b.putU8(1);
        b.putU32(SpellCastTargets.ITEM);
        b.putPackedGuid(UpdateBuilder.itemGuid(item));
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
    }

    private int lost(Creature foe, int spell) {
        int before = foe.health();
        client.castSpell(world, spell, 1, foe.guid);
        return before - foe.health();
    }

    private int aura(int aura, int misc, int amount) {
        int line = LINE + aura;
        world.spells.catalog.putTemplate(line, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        return line;
    }

    /** A fire spell with a share of the bonus; auras tick every second. */
    private void scaled(int id, int effect, int aura, int amount, float share) {
        world.spells.catalog.putTemplate(id, effect, aura, 4, 0, amount, amount, 100f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1_000, 0, 0);
        world.spells.catalog.putScaling(id, share, 0);
        p.spells.add(id);
    }

    private void ring(int line) {
        ItemTemplate t = new ItemTemplate();
        t.entry = RING;
        t.itemClass = Player.ITEM_CLASS_ARMOR;
        t.inventoryType = 11;
        t.spellId[0] = line;
        t.spellTrigger[0] = 1;
        world.objectMgr.items.put(RING, t);
    }

    private Item wear(int entry, int slot) {
        if (entry == SWORD) {
            ItemTemplate t = new ItemTemplate();
            t.entry = SWORD;
            t.itemClass = Player.ITEM_CLASS_WEAPON;
            t.inventoryType = 13;
            t.subClass = 7;
            t.delay = 2_000;
            t.itemLevel = 60;
            t.dmgMin[0] = 10;
            t.dmgMax[0] = 20;
            world.objectMgr.items.put(SWORD, t);
            p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        }
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == BACKPACK);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = BACKPACK;
        p.items.put(Guid.low(item.guid), item);
        swap(BACKPACK, slot);
        return item;
    }

    private void swap(int from, int to) {
        p.inCombat = false;
        client.clear();
        client.handle(world, Opcodes.CMSG_SWAP_INV_ITEM, new byte[] {(byte) from, (byte) to});
    }
}
