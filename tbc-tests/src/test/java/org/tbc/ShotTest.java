package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.CastSight;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.spell.WandShot;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-183 to 185: a shot or throw does the damage of the ranged weapon, can miss, and costs an arrow. */
class ShotTest extends NpcScriptFixture {
    private static final int BOW = 70_401;
    private static final int ARROWS = 70_402;
    private static final int KNIVES = 70_403;
    private static final int AIMED = 70_411;
    private static final int THROW = 70_412;
    private static final int STEADY = 70_413;
    private static final int WAND = 70_404;
    private static final int FROST = 4;
    private static final int AIM_MS = 600;
    private static final int NEXT_SHOT_MS = 3_000;
    private static final int DAZE = 70_414;
    private static final int HAMMER = 70_415;
    private static final int ARROW_DISPLAY = 7_001;
    private static final int PLAIN_ARROW = 5_996;
    private static final int REQUIRES_NO_AMMO = 46_699;
    private static final int FAILED_EQUIPPED_ITEM = 0x1A;
    private static final int FAILED_NO_AMMO = 0x46;
    private static final int CAST_FLAG_AMMO = 0x20;

    @BeforeEach
    void bowAndArrows() {
        ItemTemplate bow = template(BOW, Player.ITEM_CLASS_WEAPON, AutoShot.SUBCLASS_BOW, 15);
        damage(bow, 100, 200);
        bow.delay = 2_000;
        ItemTemplate arrows = template(ARROWS, AutoShot.ITEM_CLASS_PROJECTILE, AutoShot.SUBCLASS_ARROW, 24);
        damage(arrows, 10, 10);
        arrows.displayId = ARROW_DISPLAY;
        shot(AIMED, SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG, 870);
        shot(THROW, SpellEngine.EFFECT_WEAPON_DAMAGE, 0);
        put(BOW, Player.EQUIPMENT_SLOT_RANGED, 1);
        put(ARROWS, 23, 5);
        ammo(ARROWS);
    }

    @Test
    void theSheetShowsWhatOneShotDoes() {
        float perSecond = 10 + p.totalRangedAttackPowerValue() / 14f;
        assertEquals(100 + 2 * perSecond, shown(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE), 0.01f);
        assertEquals(200 + 2 * perSecond, shown(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE), 0.01f);
        ammo(0);
        assertEquals(20, 200 + 2 * perSecond - shown(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE), 0.01f, "without arrows");
        takeOff(Player.EQUIPMENT_SLOT_RANGED);
        assertEquals(0f, shown(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE));
    }

    /** Aimed Shot did the damage of the sword in the main hand and nothing of its own 870. */
    @Test
    void aimedShotAddsItsOwnDamageToTheBowAndCountsItAsNormalized() {
        Creature foe = npc(MONSTER, 10);
        float perSecond = 10 + p.totalRangedAttackPowerValue() / 14f;
        assertEquals(870 + (int) (200 + 2.8f * perSecond), cast(foe, AIMED));
        assertEquals(4, carried(ARROWS).count);
        WowBuffer start = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_START));
        start.getPackedGuid();
        start.getPackedGuid();
        start.getU32();
        start.getU8();
        assertTrue((start.getU16() & CAST_FLAG_AMMO) != 0);
        byte[] go = client.payload(Opcodes.SMSG_SPELL_GO);
        assertEquals(ARROW_DISPLAY, WowClientDouble.u32le(go, go.length - 8), "the client draws this arrow");
        assertEquals(24, WowClientDouble.u32le(go, go.length - 4));
    }

    /** TP-SL34-689: Thori'dal, the Stars' Fury. */
    @Test
    void aBowThatMakesItsOwnArrowsNeedsNone() {
        Creature foe = npc(MONSTER, 10);
        p.gear.spells.add(REQUIRES_NO_AMMO);
        assertTrue(cast(foe, AIMED) > 0);
        assertEquals(5, carried(ARROWS).count);
        ammo(0);
        assertTrue(cast(foe, AIMED) > 0);
        byte[] go = client.payload(Opcodes.SMSG_SPELL_GO);
        assertEquals(PLAIN_ARROW, WowClientDouble.u32le(go, go.length - 8));
    }

    @Test
    void throwingUsesUpTheKnivesAndThenNeedsNewOnes() {
        ItemTemplate knives = template(KNIVES, Player.ITEM_CLASS_WEAPON, 16, 25);
        damage(knives, 30, 40);
        knives.delay = 2_000;
        knives.stackable = 200;
        put(KNIVES, Player.EQUIPMENT_SLOT_RANGED, 2);
        Creature foe = npc(MONSTER, 10);
        float power = p.totalRangedAttackPowerValue() / 14f * 2;
        assertEquals((int) (40 + power), cast(foe, THROW), "arrows do not count");
        assertEquals(1, carried(KNIVES).count);
        assertEquals(5, carried(ARROWS).count);
        cast(foe, THROW);
        assertNull(carried(KNIVES));
        assertEquals(0, cast(foe, THROW));
        assertEquals(FAILED_EQUIPPED_ITEM, failure());
    }

    /** Every thrown weapon of 2.4.3 is a single one that wears out. */
    @Test
    void aSingleThrownWeaponWearsOutInstead() {
        ItemTemplate shrike = template(KNIVES, Player.ITEM_CLASS_WEAPON, 16, 25);
        damage(shrike, 30, 40);
        shrike.delay = 2_000;
        shrike.stackable = 1;
        put(KNIVES, Player.EQUIPMENT_SLOT_RANGED, 1);
        Item knife = carried(KNIVES);
        knife.maxDurability = 240;
        knife.durability = 2;
        Creature foe = npc(MONSTER, 10);
        assertTrue(cast(foe, THROW) > 0);
        assertEquals(1, client.valuesField(UpdateBuilder.itemGuid(knife), UpdateFields.ITEM_FIELD_DURABILITY));
        assertTrue(cast(foe, THROW) > 0);
        assertEquals(0, cast(foe, THROW), "broken");
        assertEquals(FAILED_EQUIPPED_ITEM, failure());
        assertEquals(1, knife.count);
    }

    @Test
    void aBowWithoutArrowsDoesNotShoot() {
        ammo(0);
        Creature foe = npc(MONSTER, 10);
        assertEquals(0, cast(foe, THROW));
        assertEquals(FAILED_NO_AMMO, failure());
    }

    @Test
    void steadyShotAddsTheWeaponAndMoreAgainstADazedTarget() {
        shot(STEADY, SpellEngine.EFFECT_SCHOOL_DAMAGE, 150);
        world.spells.catalog.putTemplate(STEADY, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 150, 150, 40f, 0, 0, 0, 0,
                SpellEngine.EFFECT_DUMMY, 0, 175, 175, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.put(STEADY, new SpellRules.Row(9, 0x100000000L, 0, 1f, 0f, 0, 0));
        Creature foe = npc(MONSTER, 10);
        int weapon = (int) (200 / 2_000f * 2.8f * 1_000);
        assertEquals(150 + weapon, cast(foe, STEADY));
        world.spells.rules.shots.putDaze(DAZE);
        foe.auras.add(new Creature.Aura(DAZE, 4_000, 1));
        assertEquals(150 + weapon + 175, cast(foe, STEADY));
    }

    /** ProcSkillsAndReactives also covers Auto Shot; the skill window follows at once. */
    @Test
    void autoShotRaisesTheSkillWithTheBow() {
        p.level = 10;
        p.skills.learnSkill(WeaponSkills.SKILL_BOWS, 1, 50, 0);
        carried(BOW).subClass = AutoShot.SUBCLASS_BOW;
        Creature foe = npc(MONSTER, 10);
        world.spells.armAutoRepeat(p.guid);
        client.clear();
        assertTrue(AutoShot.tick(world, p, p, foe, p, (op, bytes) -> { }));
        assertEquals(2, p.skills.skillValue(WeaponSkills.SKILL_BOWS));
        int slot = IntStream.range(0, 127).map(i -> UpdateFields.PLAYER_SKILL_INFO_1_1 + i * 3)
                .filter(i -> (p.getInt(i) & 0xFFFF) == WeaponSkills.SKILL_BOWS).findFirst().orElseThrow();
        assertEquals(2, client.valuesField(p.guid, slot + 1) & 0xFFFF);
    }

    /** Shoot did one hit of 1 physical damage and stopped. */
    @Test
    void aWandKeepsShootingInItsOwnSchoolUntilAnotherSpell() {
        holdWand();
        Creature foe = rooted(10);
        toggle(foe, WandShot.SPELL_ID);
        assertEquals(0, shots(), "half a second to raise the wand");
        run(4_000);
        assertEquals(3, shots(), "one per 1.5 seconds");
        assertEquals(5, carried(ARROWS).count);
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        log.getPackedGuid();
        log.getPackedGuid();
        assertEquals(WandShot.SPELL_ID, log.getU32());
        int power = (int) (p.totalRangedAttackPowerValue() / 14f * 1.5f);
        assertEquals(60 + power, log.getU32());
        assertEquals(1 << FROST, log.getU8());
        client.clear();
        p.spells.add(BOLT);
        client.castSpell(world, BOLT, 1, foe.guid);
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
        client.clear();
        run(3_000);
        assertEquals(0, shots());
    }

    @Test
    void walkingLowersTheBowButEndsTheWand() {
        Creature foe = rooted(10);
        autoShot();
        toggle(foe, AutoShot.SPELL_ID);
        walk(MovementInfo.MOVEFLAG_FORWARD);
        run(3_000);
        assertEquals(0, shots());
        walk(0);
        run(400);
        assertEquals(0, shots());
        run(300);
        assertEquals(1, shots(), "Auto Shot goes on after the walk");
        world.spells.interruptAutoRepeat(p.guid);
        holdWand();
        toggle(foe, WandShot.SPELL_ID);
        walk(MovementInfo.MOVEFLAG_FORWARD);
        run(100);
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
        walk(0);
        run(3_000);
        assertEquals(0, shots());
    }

    /** TP-SL34-341 (D-36): Unit::CastStop. The button on the bar stops flashing. */
    @Test
    void aStunEndsAutoShot() {
        Creature foe = rooted(10);
        autoShot();
        toggle(foe, AutoShot.SPELL_ID);
        run(700);
        assertEquals(1, shots());
        client.clear();
        spell(HAMMER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 1);
        world.creatureCast(foe, p, HAMMER);
        run(100);
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
        run(4_000);
        assertEquals(0, shots());
    }

    @Test
    void autoShotWaitsForACastAndSwitchingItOnAgainGivesNoFreeShot() {
        Creature foe = rooted(10);
        autoShot();
        toggle(foe, AutoShot.SPELL_ID);
        run(700);
        assertEquals(1, shots());
        client.handle(world, Opcodes.CMSG_CANCEL_AUTO_REPEAT_SPELL, new byte[0]);
        toggle(foe, AutoShot.SPELL_ID);
        run(1_000);
        assertEquals(0, shots(), "the bow is still being drawn");
        client.castSpell(world, AIMED, 1, foe.guid);
        run(AIM_MS);
        assertEquals(1, shots(), "only Aimed Shot");
    }

    @Test
    void theShotStopsWithoutAnEnemyArrowsOrRange() {
        autoShot();
        Creature foe = rooted(10);
        toggle(foe, AutoShot.SPELL_ID);
        foe.setHealth(0);
        run(700);
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
        Creature other = rooted(12);
        carried(ARROWS).count = 1;
        toggle(other, AutoShot.SPELL_ID);
        run(5_000);
        assertEquals(1, shots());
        assertEquals(FAILED_NO_AMMO, failure());
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
        holdWand();
        toggle(other, WandShot.SPELL_ID);
        other.relocate(p.x + 34, p.y, p.z, 0);
        run(700);
        assertEquals(SpellEngine.SPELL_FAILED_OUT_OF_RANGE, failure());
    }

    /** TP-SL34-1086 (D-60): Auto Shot waits until the target steps out, a wand is lowered. */
    @Test
    void noArrowFliesThroughAWall() {
        autoShot();
        Creature foe = rooted(10);
        boolean[] wall = {true};
        toggle(foe, AutoShot.SPELL_ID);
        world.spells.rules.sight.eyes = new CastSight.Eyes() {
            @Override
            public boolean unit(Unit from, Unit to) {
                return !wall[0];
            }

            @Override
            public boolean ground(Unit from, float x, float y, float z) {
                return true;
            }
        };
        run(3_000);
        assertEquals(0, shots());
        assertEquals(5, carried(ARROWS).count);
        assertFalse(AutoShot.fire(world, p, p, foe, p, (op, bytes) -> { }));
        wall[0] = false;
        run(700);
        assertEquals(1, shots());
        world.spells.interruptAutoRepeat(p.guid);
        holdWand();
        toggle(foe, WandShot.SPELL_ID);
        wall[0] = true;
        run(3_000);
        assertEquals(0, shots());
        assertEquals(CastSight.SPELL_FAILED_LINE_OF_SIGHT, failure());
        assertTrue(client.saw(Opcodes.SMSG_CANCEL_AUTO_REPEAT));
    }

    @Test
    void shootNeedsAWand() {
        holdWand();
        takeOff(Player.EQUIPMENT_SLOT_RANGED);
        put(BOW, Player.EQUIPMENT_SLOT_RANGED, 1);
        toggle(rooted(10), WandShot.SPELL_ID);
        assertEquals(FAILED_EQUIPPED_ITEM, failure());
    }

    /** Stays where it is, out of reach of the sword. */
    private Creature rooted(float distance) {
        Creature foe = npc(MONSTER, distance);
        foe.react = Creature.REACT_PASSIVE;
        return foe;
    }

    private void autoShot() {
        world.spells.catalog.putTemplate(AutoShot.SPELL_ID, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 1, 0, 1, 1, 35f, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(AutoShot.SPELL_ID);
    }

    private void shot(int id, int effect, int amount) {
        spell(id, effect, 0, amount);
        world.spells.rules.traits.put(id, new SpellTraits.Trait(SpellTraits.RANGED, 0x2, 0, 0));
        p.spells.add(id);
    }

    private int cast(Creature foe, int spell) {
        client.clear();
        int before = foe.health();
        client.castSpell(world, spell, 1, foe.guid);
        run(AIM_MS);
        int dealt = before - foe.health();
        world.advanceMs(NEXT_SHOT_MS);
        return dealt;
    }

    /** Switches the shot on without waiting for it. */
    private void toggle(Creature foe, int spell) {
        p.selection = foe.guid;
        client.clear();
        client.castSpell(world, spell, 1, foe.guid);
    }

    private int shots() {
        return packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size();
    }

    private void walk(int flags) {
        MovementInfo m = new MovementInfo();
        m.moveFlags = flags;
        m.x = p.x;
        m.y = p.y;
        m.z = p.z;
        m.o = p.o;
        WowBuffer b = new WowBuffer(64);
        m.write(b, false, 0, 0);
        client.handle(world, flags == 0 ? Opcodes.MSG_MOVE_STOP : Opcodes.MSG_MOVE_START_FORWARD, b.array());
    }

    private void holdWand() {
        ItemTemplate wand = template(WAND, Player.ITEM_CLASS_WEAPON, 19, 26);
        damage(wand, 60, 60);
        wand.dmgType[0] = FROST;
        wand.delay = 1_500;
        put(WAND, Player.EQUIPMENT_SLOT_RANGED, 1);
        world.spells.catalog.putTemplate(WandShot.SPELL_ID, SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL, 0, 1, 0, 1, 1, 30f, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(WandShot.SPELL_ID);
    }

    /** SMSG_CAST_RESULT: spell, reason, cast count. */
    private int failure() {
        return client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF;
    }

    private float shown(int field) {
        return Float.intBitsToFloat(client.valuesField(p.guid, field));
    }

    private void ammo(int entry) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(entry);
        client.clear();
        client.handle(world, Opcodes.CMSG_SET_AMMO, b.array());
        run(100);
    }

    private ItemTemplate template(int entry, int itemClass, int subClass, int inventoryType) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        t.itemClass = itemClass;
        t.subClass = subClass;
        t.inventoryType = inventoryType;
        world.objectMgr.items.put(entry, t);
        return t;
    }

    private static void damage(ItemTemplate t, float min, float max) {
        t.dmgMin[0] = min;
        t.dmgMax[0] = max;
    }

    private Item carried(int entry) {
        return p.items.values().stream().filter(i -> i.entry == entry).findFirst().orElse(null);
    }

    private void put(int entry, int slot, int count) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        item.count = count;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        run(100);
    }

    private void takeOff(int slot) {
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        client.clear();
        p.gearStale = true;
        run(100);
    }
}
