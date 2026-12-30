package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.PetStats;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.WeaponEnchants;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-499 to 505: talents that only have a number, and the kill by a spell that ticks. */
class ClassTalentsTest extends NpcScriptFixture {
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int DUMMY = SpellEngine.EFFECT_DUMMY;
    private static final int LEVEL = 20;
    private static final int WARLOCK = 5;
    private static final int MAGE = 3;
    private static final int MANA = 1_000;
    private static final int SHARD = 6265;
    private static final int DRAIN_SOUL = 1120;
    private static final int IMPROVED_DRAIN_SOUL = 18372;
    private static final int DRAINED = 18371;
    private static final int SUMMON = 688;
    private static final int DEMON = 416;
    private static final int LIFE_TAP = 1454;
    private static final int FED_BY_TAP = 32553;
    private static final int MANA_FEED = 30326;
    private static final int FIRE_WARD = 543;
    private static final int FROST_WARD = 6143;
    private static final int RAMPAGE = 30033;
    private static final int RAMPAGE_POWER = 30032;

    @BeforeEach
    void caster() {
        p.level = LEVEL;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MANA);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, MANA);
    }

    /** TP-SL34-499: the last tick of a spell kills as well as a blow does. */
    @Test
    void aTickThatKillsGivesExperience() {
        int burn = 74_100;
        ticks(burn, 0);
        Creature foe = victim(LEVEL);
        cast(burn, foe);
        run(4_000);
        assertFalse(foe.alive());
        assertTrue(client.saw(Opcodes.SMSG_LOG_XPGAIN));
        assertTrue(foe.lootable);
        assertEquals(1, packets(Opcodes.SMSG_LOG_XPGAIN).size(), "once");
    }

    /** TP-SL34-500: Drain Soul gives a shard, and the talent a part of the mana. */
    @Test
    void drainSoulGivesAShardAndWithTheTalentMana() {
        world.objectMgr.items.put(SHARD, item(SHARD, 0));
        ticks(DRAIN_SOUL, AuraEngine.SPELL_AURA_CHANNEL_DEATH_ITEM);
        world.spells.rules.put(DRAIN_SOUL, new SpellRules.Row(WARLOCK, 0x4000L, 0, 1f, 0f, 0, 0));
        world.spells.catalog.putTemplate(DRAINED, SpellEngine.EFFECT_ENERGIZE, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        assertEquals(1, drained(LEVEL));
        assertEquals(0, packets(Opcodes.SMSG_SPELLENERGIZELOG).size());

        world.spells.catalog.putTemplate(IMPROVED_DRAIN_SOUL, 0, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 0,
                AURA, SpellModifiers.SPELLMOD_PCT, -10, -10, DUMMY, 0, 15, 15, 0, 0);
        p.spells.add(IMPROVED_DRAIN_SOUL);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        assertEquals(2, drained(LEVEL));
        assertEquals(MANA * 15 / 100, energized(p, DRAINED));
        assertTrue(p.getInt(UpdateFields.UNIT_FIELD_POWER1) >= MANA * 15 / 100);

        assertEquals(2, drained(1), "a gray soul is worth nothing");
    }

    /** TP-SL34-501: Mana Feed. */
    @Test
    void theDemonGetsAPartOfTheManaOfLifeTap() {
        p.clazz = 9;
        world.objectMgr.creatures.put(DEMON, new CreatureTemplate(DEMON, "Demon", 1, MONSTER, 40, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(SUMMON, SpellEngine.EFFECT_SUMMON_PET, 0, 32, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, DEMON, 0, 0);
        world.spells.rules.pets.put(DEMON, LEVEL, new PetStats.Level(700, 300, 500, 20, 50, 20, 40, 30, 30));
        world.spells.catalog.putTemplate(LIFE_TAP, DUMMY, 0, 32, 0, 100, 100, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        cast(SUMMON, p);
        Creature demon = map.creatures.get(p.pet.guid);
        demon.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        client.clear();
        cast(LIFE_TAP, p);
        assertEquals(0, energized(demon, FED_BY_TAP));

        int tapped = 0x40000;
        world.spells.catalog.putTemplate(MANA_FEED, AURA, SpellModifiers.SPELLMOD_FLAT, 1, 0, 50, 50, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 12, 0, 0);
        world.spells.rules.put(LIFE_TAP, new SpellRules.Row(WARLOCK, tapped, 0, 1f, 0f, 0, 0));
        world.spells.rules.put(MANA_FEED, new SpellRules.Row(WARLOCK, 0L, 0, 1f, 0f, 0, 0));
        world.spells.rules.mods.put(MANA_FEED, 0, tapped);
        world.spells.rules.passives.put(MANA_FEED, new Passives.Row("mana feed", 1, -1, 0, 0));
        p.spells.add(MANA_FEED);
        world.spells.rules.passives.refresh(world.spells, p);
        run(2_000);
        demon.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        client.clear();
        cast(LIFE_TAP, p);
        assertEquals(50, energized(demon, FED_BY_TAP));
        assertEquals(50, demon.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(50, client.valuesField(demon.guid, UpdateFields.UNIT_FIELD_POWER1));
    }

    /** TP-SL34-502: Molten Shields and Frost Warding, each for its own ward and school. */
    @Test
    void aWardSendsSpellsOfItsSchoolBackWithTheTalent() {
        ward(FIRE_WARD, 4);
        ward(FROST_WARD, 16);
        cast(FIRE_WARD, p);
        cast(FROST_WARD, p);
        assertEquals(0, p.answers.reflectChance(4));
        world.spells.catalog.putTemplate(13043, DUMMY, 0, 1, 0, 20, 20, 0f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(28332, 0, 0, 1, 0, 0, 0, 0f, 0, 0, 0, 0, DUMMY, 0, 10, 10, 0, 0, 0, 0, 0, 0);
        p.spells.add(13043);
        cast(FIRE_WARD, p);
        cast(FROST_WARD, p);
        assertEquals(20, p.answers.reflectChance(4));
        assertEquals(0, p.answers.reflectChance(16), "another talent");
        p.spells.add(28332);
        cast(FROST_WARD, p);
        assertEquals(10, p.answers.reflectChance(16));
        assertEquals(20, p.answers.reflectChance(4));
    }

    /** TP-SL34-503: Improved Weapon Totems counts for whoever holds the weapon, and it is the talent of the shaman. */
    @Test
    void theTotemOfATalentedShamanBurnsMore() {
        int enchant = 124;
        int flame = 8253;
        int burns = 16368;
        world.spells.catalog.putTemplate(burns, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 1, 1, 5f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(flame, DUMMY, 0, 4, 0, 5_000, 5_000, 5f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.put(flame, new SpellRules.Row(11, 0x400000000L, 0, 1f, 0f, 0, 0));
        world.spells.rules.enchants.put(enchant, new WeaponEnchants.Proc(flame, 200));
        Item hammer = new Item(world.nextItemGuid(), 90_001);
        world.objectMgr.items.put(90_001, item(90_001, 2_000));
        hammer.itemClass = Player.ITEM_CLASS_WEAPON;
        hammer.delay = 2_000;
        hammer.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        p.items.put((int) hammer.guid, hammer);
        totem(8227, 5950, enchant);
        cast(8227, p);
        run(1_000);
        assertEquals(enchant, hammer.tempEnchant);
        assertEquals(100, burnt(burns));

        world.spells.catalog.putTemplate(29193, AURA, 4, 1, 0, 30, 30, 0f, 0, 0, 0, 0, AURA, 4, 12, 12, 0, 0, 0, 0, 0, 0);
        p.spells.add(29193);
        run(5_000);
        assertEquals(112, burnt(burns), "twelve percent more");
    }

    /** TP-SL34-504: Rampage grows with every critical blow. */
    @Test
    void rampageStacksAttackPowerOnCriticalBlows() {
        put(RAMPAGE, SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 1, 0);
        put(RAMPAGE_POWER, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, 50, 0);
        world.spells.rules.enchants.putStackLimit(RAMPAGE_POWER, 5);
        world.spells.rules.procRules.put(new ProcRules.Rule(RAMPAGE, "Rampage", 3, false, ProcRules.DEAL_SWING, 100f,
                0, 0, -1, 0, List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, 18350, 1, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, ProcRules.CRIT, 0f, 0f, 0)));
        Creature foe = npc(MONSTER, 2);
        cast(RAMPAGE, p);
        blow(foe, ProcRules.HIT);
        assertFalse(p.hasAura(RAMPAGE_POWER));
        blow(foe, ProcRules.CRIT);
        blow(foe, ProcRules.CRIT);
        assertEquals(2, p.auras.stream().filter(a -> a.spellId() == RAMPAGE_POWER).findFirst().orElseThrow().stacks());
        assertEquals(100, p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }

    private void blow(Creature foe, int how) {
        world.spells.rules.procs.fire(world.spells, map, new Procs.Blow(p, foe, null, ProcRules.DEAL_SWING, 0, how, 10,
                0, Unit.BASE_ATTACK, false), world.nowMs());
    }

    private int burnt(int spell) {
        Creature foe = npc(MONSTER, 2);
        client.clear();
        world.spells.rules.enchants.hit(world.spells, p, map, foe, false, world.nowMs(), client.session()::send);
        map.remove(foe);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        b.getPackedGuid();
        b.getPackedGuid();
        assertEquals(spell, b.getU32());
        return (int) b.getU32();
    }

    private void totem(int spell, int entry, int enchant) {
        int passive = 74_300;
        int hand = 74_301;
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Totem", 1, 35, 200, 1, 0, "", "", 0));
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON, 0, 8, 0, 5, 5, 0f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        world.spells.rules.summons.bind(spell, entry, 63);
        world.spells.rules.totems.put(entry, passive);
        world.spells.catalog.putTemplate(passive, AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, 4, 0, 1, 1, 20f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, hand, 0, 0, 0, 1_000, 0, 0, 0);
        world.spells.catalog.putTemplate(hand, SpellEngine.EFFECT_ENCHANT_HELD_ITEM, 0, 4, 0, 0, 0, 20f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, enchant, 0, 0);
        target(passive, AURA, 1);
        target(hand, SpellEngine.EFFECT_ENCHANT_HELD_ITEM, 20);
        world.spells.rules.area.put(hand, new org.tbc.world.spell.AreaTargets.Row(new int[] {20, 0, 0}, new int[3],
                new float[] {10f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
    }

    /** Kills a creature with Drain Soul and counts the shards. */
    private int drained(int level) {
        Creature foe = victim(level);
        client.clear();
        cast(DRAIN_SOUL, foe);
        run(4_000);
        assertFalse(foe.alive());
        return p.items.values().stream().filter(i -> i.entry == SHARD).mapToInt(i -> i.count).sum();
    }

    private Creature victim(int level) {
        Creature foe = npc(MONSTER, 25);
        foe.level = level;
        foe.setHealth(10);
        return foe;
    }

    /** Twenty damage each second; {@code also} is an aura that watches the death. */
    private void ticks(int id, int also) {
        world.spells.catalog.putTemplate(id, AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 32, 0, 20, 20, 100f, 0, 0, 0, 10_000,
                also == 0 ? 0 : AURA, also, 1, 1, 0, 0, 0, 0, 0, 0, 0, SHARD, 0, 1_000, 0, 0, 0);
        target(id, AURA, 6);
    }

    private int energized(Unit to, int with) {
        for (byte[] log : packets(Opcodes.SMSG_SPELLENERGIZELOG)) {
            WowBuffer b = new WowBuffer(log);
            long who = b.getPackedGuid();
            b.getPackedGuid();
            if (who == to.guid && b.getU32() == with) {
                b.getU32();
                return (int) b.getU32();
            }
        }
        return 0;
    }

    private void ward(int id, int school) {
        world.spells.catalog.putTemplate(id, AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, school, 0, 165, 165, 0f, 0, 0, 0, 30_000,
                AURA, AuraEngine.SPELL_AURA_REFLECT_SPELLS_SCHOOL, 0, 0, 0, 0, 0, 0, 0, 0, school, school, 0);
        target(id, AURA, 1);
        world.spells.rules.put(id, new SpellRules.Row(MAGE, 8L, 0, 1f, 0f, 0, 0));
    }

    private void put(int id, int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(id, AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        target(id, AURA, 1);
    }

    private void target(int id, int effect, int target) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, effect, 0},
                new int[] {target, target, 0}, new int[3]));
    }

    private static ItemTemplate item(int entry, int delay) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.name = "Item";
        t.itemClass = delay > 0 ? Player.ITEM_CLASS_WEAPON : 5;
        t.inventoryType = delay > 0 ? 13 : 0;
        t.delay = delay;
        t.stackable = 1;
        return t;
    }

    private void cast(int spell, Unit at) {
        if (!p.spells.contains(spell)) {
            p.spells.add(spell);
        }
        client.castSpell(world, spell, 1, at.guid);
    }
}
