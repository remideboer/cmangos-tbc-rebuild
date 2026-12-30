package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.RandomProperties;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Mail;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-230 to 233: "of the Bear" from the loot window to the character sheet. */
class RandomPropertyTest extends NpcScriptFixture {
    private static final int GLOVES = 72_000;
    private static final int BOOTS = 72_001;
    private static final int HANDS = 9;
    private static final int BEAR = -5;
    private static final int STURDY = 12;
    private static final int POINTS = 23;
    private static final int STRENGTH_ENCHANT = 2_805;
    private static final int POWER_ENCHANT = 2_825;
    private static final int FIXED_ENCHANT = 74;
    private static final int POWER = 72_100;
    private static final int REGENERATION = 72_101;
    private static final int STRENGTH_MOD = 4;
    private static final int EQUIP = 1;
    private static final int CREATE = 2;
    private int strength;
    private int attackPower;

    @BeforeEach
    void tables() {
        RandomProperties rolls = new RandomProperties();
        rolls.put(BEAR, new RandomProperties.Kind(new int[] {STRENGTH_ENCHANT, POWER_ENCHANT, 0},
                new int[] {6_666, 10_000, 0}));
        rolls.put(STURDY, new RandomProperties.Kind(new int[] {FIXED_ENCHANT, 0, 0}, null));
        rolls.putChance(50, -BEAR, 100f);
        rolls.putChance(60, STURDY, 100f);
        rolls.putPoints(60, new int[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, POINTS, 0, 0, 0});
        world.spells.rules.enchants.putScalable(STRENGTH_ENCHANT, RandomPropertyTest::strength);
        world.spells.rules.enchants.putScalable(POWER_ENCHANT, amount -> power());
        world.spells.rules.enchants.putGear(FIXED_ENCHANT, strength(3));
        spell(POWER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 0);
        armor(GLOVES, rolls).randomSuffix = 50;
        armor(BOOTS, rolls).randomProperty = 60;
        run(100);
        strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        attackPower = p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS);
    }

    @Test
    void theItemInTheBagHasTheNameThatTheLootWindowShowed() {
        Item gloves = loot(GLOVES);
        assertEquals(BEAR, gloves.randomProperty);
        assertEquals(POINTS, shown(gloves, UpdateFields.ITEM_FIELD_PROPERTY_SEED));
        assertEquals(BEAR, shown(gloves, UpdateFields.ITEM_FIELD_RANDOM_PROPERTIES_ID));
        assertEquals(STRENGTH_ENCHANT, enchant(gloves, 6), "a suffix starts in slot 6");
        assertEquals(POWER_ENCHANT, enchant(gloves, 7));
    }

    @Test
    void aPropertyHasItsOwnSlotsAndAmount() {
        Item boots = loot(BOOTS);
        assertEquals(STURDY, shown(boots, UpdateFields.ITEM_FIELD_RANDOM_PROPERTIES_ID));
        assertEquals(0, enchant(boots, 6));
        assertEquals(FIXED_ENCHANT, enchant(boots, 8));
        equip(boots);
        assertEquals(strength + 3, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void aSuffixGivesItsShareOfThePointsWhileWorn() {
        Item gloves = loot(GLOVES);
        equip(gloves);
        assertEquals(strength + 15, p.getInt(UpdateFields.UNIT_FIELD_STAT0), "two thirds of 23 points");
        assertEquals(attackPower + 23, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
        assertEquals(BEAR & 0xFFFF, p.getInt(UpdateFields.PLAYER_VISIBLE_ITEM_1_PROPERTIES + HANDS * 16));
        p.items.remove(Guid.low(gloves.guid));
        p.gearStale = true;
        run(100);
        assertEquals(strength, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
        assertEquals(attackPower, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    @Test
    void itKeepsItsNameAfterLoggingInAgain() {
        equip(loot(GLOVES));
        long guid = p.guid;
        client.session().logout(world, true);
        client.clear();
        client.login(world, guid);
        p = client.session().player();
        run(100);
        Item gloves = p.itemAt(0, HANDS);
        assertEquals(BEAR, shown(gloves, UpdateFields.ITEM_FIELD_RANDOM_PROPERTIES_ID));
        assertEquals(strength + 15, p.getInt(UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void healthPerFiveSecondsAlsoComesBackInCombat() {
        ItemTemplate line = world.objectMgr.item(BOOTS);
        line.spellId[0] = REGENERATION;
        line.spellTrigger[0] = EQUIP;
        spell(REGENERATION, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_HEALTH_REGEN_IN_COMBAT, 4);
        equip(loot(BOOTS));
        p.setHealth(1_000);
        p.inCombat = true;
        for (int i = 0; i < 200; i++) {
            p.recovery.regenerateAll(100);
        }
        assertEquals(1_016, p.health(), 1, "4 per 5 seconds for 20 seconds, no part of it rounded away");
    }

    @Test
    void theMailListShowsWhatIsAttached() {
        Item gloves = loot(GLOVES);
        p.items.remove(Guid.low(gloves.guid));
        gloves.displayId = 0;
        gloves.propertySeed = 0;
        Mail mail = new Mail();
        mail.id = 9;
        mail.receiver = Guid.low(p.guid);
        mail.subject = "";
        mail.expireTime = Long.MAX_VALUE;
        mail.items.add(gloves);
        world.characters.storeMail(mail);
        client.clear();
        client.handle(world, Opcodes.CMSG_GET_MAIL_LIST, new byte[8]);
        byte[] list = client.payload(Opcodes.SMSG_MAIL_LIST_RESULT);
        WowBuffer tail = new WowBuffer(java.util.Arrays.copyOfRange(list, list.length - 21, list.length));
        assertArrayEquals(new int[] {BEAR, POINTS, 1}, new int[] {tail.getU32(), tail.getU32(), tail.getU8()});
    }

    private static ItemTemplate strength(int amount) {
        ItemTemplate t = new ItemTemplate();
        t.statType[0] = STRENGTH_MOD;
        t.statValue[0] = amount;
        return t;
    }

    private static ItemTemplate power() {
        ItemTemplate t = new ItemTemplate();
        t.spellId[0] = POWER;
        t.spellTrigger[0] = EQUIP;
        return t;
    }

    private ItemTemplate armor(int entry, RandomProperties rolls) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = Player.ITEM_CLASS_ARMOR;
        t.inventoryType = HANDS + 1;
        t.quality = 2;
        t.itemLevel = 60;
        t.displayId = 5;
        t.rolls = rolls;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    /** Kills something that carries it and takes it from the window. */
    private Item loot(int entry) {
        Creature prey = npc(MONSTER, 2f);
        world.objectMgr.creatureLoot.put(prey.entry, List.of(new LootRow(entry, 100f, 1, 1)));
        prey.setHealth(0);
        world.combat.creatureDied(prey, p, world.nowMs(), null);
        world.objectMgr.fillCorpseLoot(prey, p);
        client.clear();
        client.loot(world, prey.guid);
        WowBuffer window = new WowBuffer(client.payload(Opcodes.SMSG_LOOT_RESPONSE));
        window.getU64();
        window.getU8();
        window.getU32();
        assertEquals(1, window.getU8());
        window.getU8();
        assertEquals(entry, window.getU32());
        window.getU32();
        window.getU32();
        int seed = window.getU32();
        int property = window.getU32();
        client.clear();
        client.autostoreLootItem(world, 0);
        Item it = p.items.values().stream().filter(i -> i.entry == entry).findFirst().orElseThrow();
        assertArrayEquals(new int[] {seed, property}, new int[] {it.propertySeed, it.randomProperty});
        WowBuffer push = new WowBuffer(client.payload(Opcodes.SMSG_ITEM_PUSH_RESULT));
        for (int i = 0; i < 25; i++) {
            push.getU8();
        }
        assertArrayEquals(new int[] {entry, seed, property}, new int[] {push.getU32(), push.getU32(), push.getU32()});
        return it;
    }

    private void equip(Item it) {
        WowBuffer b = new WowBuffer(2);
        b.putU8(it.bag == 0 ? 0xFF : it.bag);
        b.putU8(it.slot);
        client.handle(world, Opcodes.CMSG_AUTOEQUIP_ITEM, b.array());
        run(100);
        assertEquals(HANDS, it.slot);
    }

    private int enchant(Item it, int slot) {
        return shown(it, UpdateFields.ITEM_FIELD_ENCHANTMENT_1_1 + slot * Item.ENCHANT_FIELDS);
    }

    /** A field of the packet that created the item for the client. */
    private int shown(Item it, int field) {
        long guid = UpdateBuilder.itemGuid(it);
        for (byte[] packet : packets(Opcodes.SMSG_UPDATE_OBJECT)) {
            WowBuffer b = new WowBuffer(packet);
            b.getU32();
            b.getU8();
            if (b.getU8() != CREATE || b.getPackedGuid() != guid) {
                continue;
            }
            b.getU8();
            b.getU8();
            b.getU32();
            b.getU32();
            int[] mask = new int[b.getU8()];
            for (int i = 0; i < mask.length; i++) {
                mask[i] = b.getU32();
            }
            for (int f = 0; f < mask.length * 32; f++) {
                int value = (mask[f / 32] & 1 << f % 32) == 0 ? 0 : b.getU32();
                if (f == field) {
                    return value;
                }
            }
        }
        throw new AssertionError("item was not created");
    }
}
