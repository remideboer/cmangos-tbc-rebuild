package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.PeriodicAuraTicks;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellTraits;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-178 to 181: ratings change what happens in a fight. One percent at level 70 costs what the client shows. */
class RatingTest extends NpcScriptFixture {
    private static final int RING = 70_301;
    private static final int BOW = 70_302;
    private static final int QUIVER = 70_303;
    private static final int BLAST = 70_304;
    private static final int SLOW_BLAST = 70_305;
    private static final int QUIVER_LINE = 70_306;
    private static final int ROT = 70_307;
    private static final int FINGER = 10;
    private static final int FIRST_BAG = 19;
    private static final int DEFENSE = 12;
    private static final int DODGE = 13;
    private static final int CRIT = 32;
    private static final int SPELL_CRIT = 21;
    private static final int SPELL_HASTE = 30;
    private static final int HASTE = 36;
    private static final int CRITICAL = 2;

    @BeforeEach
    void levelSeventy() {
        p.level = 70;
        p.setInt(UpdateFields.UNIT_FIELD_LEVEL, 70);
        spell(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100);
        p.spells.add(BLAST);
    }

    @Test
    void spellCritRatingMakesASpellCrit() {
        Creature foe = npc(MONSTER, 3);
        assertEquals(100, cast(foe, BLAST));
        assertEquals(0, hitType());

        wear(RING, FINGER, SPELL_CRIT, 2_300);

        assertEquals(104.18f, shown(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2), 0.01f);
        assertEquals(150, cast(foe, BLAST), "a spell crits for half as much again");
        assertEquals(CRITICAL, hitType(), "the client writes it as a critical hit");

        world.spells.rules.traits.put(BLAST, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0x20000000, 0));
        assertEquals(100, cast(foe, BLAST), "a spell that cannot crit");
        assertEquals(0, hitType());
    }

    @Test
    void aShotCritsWithTheRangedChanceForDouble() {
        Creature foe = npc(MONSTER, 3);
        foe.level = 70;
        world.spells.rules.traits.put(BLAST, new SpellTraits.Trait(SpellTraits.RANGED, 0, 0, 0));
        wear(RING, FINGER, SPELL_CRIT, 2_300);
        assertEquals(100, cast(foe, BLAST));
        wear(RING, FINGER, CRIT, 2_300);
        assertEquals(200, cast(foe, BLAST));
        assertEquals(CRITICAL, hitType());
    }

    @Test
    void spellHasteShortensTheCastAndTheWaitAfterIt() {
        spell(SLOW_BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 3_000);
        p.spells.add(SLOW_BLAST);
        Creature foe = npc(MONSTER, 3);
        wear(RING, FINGER, SPELL_HASTE, 1_577);
        assertEquals(0.5f, shown(UpdateFields.UNIT_MOD_CAST_SPEED), 0.001f);

        client.castSpell(world, SLOW_BLAST, 1, foe.guid);
        run(1_300);
        assertEquals(1_500, castBar(), 1);
        assertEquals(HEALTH, foe.health());
        run(300);
        assertEquals(HEALTH - 100, foe.health(), "three seconds became one and a half");

        world.spells.rules.traits.put(SLOW_BLAST, new SpellTraits.Trait(SpellTraits.MELEE, 0x10, 0, 0));
        client.clear();
        client.castSpell(world, SLOW_BLAST, 1, foe.guid);
        assertEquals(3_000, castBar(), "an ability takes its full time");

        takeOff(FINGER);
        assertEquals(1f, shown(UpdateFields.UNIT_MOD_CAST_SPEED), 0.001f);
    }

    @Test
    void hasteRatingSpeedsUpTheSwingAndKeepsTheHasteOfABuff() {
        int swing = p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        wear(RING, FINGER, HASTE, 1_577);
        assertEquals(swing / 2, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME), 1);
        p.attackTimes.aura(Player.OFF_ATTACK, 25, true);
        assertEquals(800, p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1));
        takeOff(FINGER);
        assertEquals(swing, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(1_600, p.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1), "the buff outlives the gear");
    }

    @Test
    void aBowShootsAtItsOwnSpeedAndAQuiverQuickensIt() {
        ItemTemplate bow = template(BOW, Player.ITEM_CLASS_WEAPON, 15);
        bow.subClass = 2;
        bow.delay = 2_900;
        put(BOW, Player.EQUIPMENT_SLOT_RANGED);
        assertEquals(2_900, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));

        world.spells.catalog.putTemplate(QUIVER_LINE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE,
                1, 0, 15, 15, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        ItemTemplate quiver = template(QUIVER, 11, 18);
        quiver.spellId[0] = QUIVER_LINE;
        quiver.spellTrigger[0] = 1;
        put(QUIVER, FIRST_BAG);
        assertEquals(2_522, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void defenseAndDodgeRatingShowOnTheSheet() {
        float dodge = p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE);
        wear(RING, FINGER, DODGE, 189);
        assertEquals(dodge + 9.99f, shown(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.01f);
        wear(RING, FINGER, DEFENSE, 237);
        int unlearned = Math.max(0, p.skills.skillMax(95) == 0 ? 0 : p.level * 5 - p.skills.skillValue(95));
        assertEquals(dodge + Math.max(0, 100 - unlearned) * 0.04f, p.getFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.01f);
    }

    /** One percent of resilience takes one percent off every tick. */
    @Test
    void resilienceSoftensADamageOverTimeSpell() {
        spell(ROT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 100);
        Creature foe = npc(MONSTER, 3);
        int before = p.health();
        PeriodicAuraTicks.tick(world.spells, foe, p, world.spells.catalog.info(ROT), (op, payload) -> { });
        assertEquals(100, before - p.health());
        wear(RING, FINGER, 35, 790);
        before = p.health();
        PeriodicAuraTicks.tick(world.spells, foe, p, world.spells.catalog.info(ROT), (op, payload) -> { });
        assertEquals(80, before - p.health());
    }

    @Test
    void anUnownedCreatureNeverCritsWithASpell() {
        Creature foe = npc(MONSTER, 3);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.chances.applyAttackerSpellAndWeaponCritChanceMod(500, true);
        int before = p.health();
        world.spells.apply(foe, p, world.spells.catalog.info(BLAST), world.nowMs());
        assertEquals(100, before - p.health());
        assertFalse(world.spells.rules.traits.takeCrit());
        foe.setInt(UpdateFields.UNIT_FIELD_FLAGS, Player.UNIT_FLAG_PLAYER_CONTROLLED);
        before = p.health();
        world.spells.apply(foe, p, world.spells.catalog.info(BLAST), world.nowMs());
        assertEquals(150, before - p.health());
        assertTrue(world.spells.rules.traits.takeCrit());
    }

    private int cast(Creature foe, int spell) {
        client.clear();
        int before = foe.health();
        client.castSpell(world, spell, 1, foe.guid);
        return before - foe.health();
    }

    /** SMSG_SPELLNONMELEEDAMAGELOG ends with the hit type and a zero byte. */
    private int hitType() {
        byte[] log = client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        return WowClientDouble.u32le(log, log.length - 5);
    }

    private int castBar() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_START));
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU8();
        b.getU16();
        return b.getU32();
    }

    private float shown(int field) {
        return Float.intBitsToFloat(client.valuesField(p.guid, field));
    }

    private void wear(int entry, int slot, int stat, int rating) {
        ItemTemplate t = template(entry, Player.ITEM_CLASS_ARMOR, 11);
        t.statType[0] = stat;
        t.statValue[0] = rating;
        put(entry, slot);
    }

    private ItemTemplate template(int entry, int itemClass, int inventoryType) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = itemClass;
        t.inventoryType = inventoryType;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private void put(int entry, int slot) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        p.items.put(Guid.low(item.guid), item);
        refresh();
    }

    private void takeOff(int slot) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        refresh();
    }

    private void refresh() {
        client.clear();
        p.gearStale = true;
        run(100);
    }
}
