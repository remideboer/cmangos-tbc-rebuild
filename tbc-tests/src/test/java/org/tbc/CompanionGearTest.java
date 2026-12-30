package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.AbilityTable;
import org.tbc.world.combat.CritRules;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-863 to 869 (S-15): the gear and the stats of a companion count as they do for a player. */
class CompanionGearTest extends NpcScriptFixture {
    private static final int DEFENSE = 12;
    private static final int DODGE = 13;
    private static final int PARRY = 14;
    private static final int BLOCK = 15;
    private static final int SPELL_HIT = 18;
    private static final int SPELL_CRIT = 21;
    private static final int MELEE_HASTE = 28;
    private static final int SPELL_HASTE = 30;
    private static final int HIT = 31;
    private static final int CRIT = 32;
    private static final int RESILIENCE = 35;
    private static final int EXPERTISE = 37;
    private static final int RING = 70_050;
    private static final int RING_SLOT = 10;
    private static final int SHIELD = 70_051;
    private static final int POWER_LINE = 70_052;
    private static final int PIERCE_LINE = 70_053;
    private static final int BUFF_RATING = 70_054;
    private static final int BUFF_AGILITY = 70_055;
    private static final int LEARNED_PARRY = 3127;
    private static final int LEARNED_BLOCK = 107;
    private static final int SHADOW = 32;
    private static final int MAGIC = 1;
    private static final int LOTS = 100_000;
    private static final int HIT_CRITICAL = 0x80;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void bolt() {
        world.spells.catalog.putTemplate(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 0, 200, 200, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.traits.put(BOLT, new SpellTraits.Trait(MAGIC, 0, 0, 0));
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
    }

    /** TP-SL34-863: the player sees the critical strikes in the combat log. */
    @Test
    void critRatingMakesItsBlowsCritical() {
        summon();
        assertEquals(0, swing() & HIT_CRITICAL);
        summon(CRIT, LOTS);
        assertTrue((swing() & HIT_CRITICAL) != 0);
        assertTrue(AbilityTable.critChance(body, foe, true) >= 1);
    }

    /** TP-SL34-864 */
    @Test
    void hitAndExpertiseCount() {
        summon();
        double missed = MeleeTable.missChance(body, foe, false);
        float spells = body.spellHitChance();
        foe.level = 3;
        summon(HIT, 5, SPELL_HIT, 5, EXPERTISE, 5);
        float hit = snap.ratingBonus(5);
        assertTrue(hit > 0);
        foe.level = 1;
        assertEquals(missed - Math.min(missed, hit / 100), MeleeTable.missChance(body, foe, false), 0.0001);
        assertEquals(hit, body.weaponHitChance(Unit.RANGED_ATTACK), 0.0001);
        assertEquals(spells + snap.ratingBonus(7), body.spellHitChance(), 0.0001);
        assertTrue(snap.getInt(UpdateFields.PLAYER_EXPERTISE) > 0);
    }

    /** TP-SL34-865: the bonus of the gear shows in the damage of the spell, and spell crit in its size. */
    @Test
    void spellPowerAndSpellCritCount() {
        line(POWER_LINE, AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE, 126, 70);
        line(PIERCE_LINE, AuraEngine.SPELL_AURA_MOD_TARGET_RESISTANCE, 1, -50);
        summon();
        assertEquals(0, body.spellBaseDamageBonusDone(SHADOW));
        equip(ring(new int[0], POWER_LINE), RING_SLOT);
        assertEquals(70, body.spellBaseDamageBonusDone(SHADOW));
        assertEquals(0, body.spellBaseDamageBonusDone(1), "the weapon damage has the physical part");
        int plain = cast();
        equip(ring(new int[] {SPELL_CRIT, LOTS}, POWER_LINE), RING_SLOT);
        assertEquals(plain * 3 / 2, cast(), 1);
        equip(ring(new int[0], PIERCE_LINE), RING_SLOT);
        assertEquals(-50, snap.getInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE));
    }

    /** TP-SL34-866: haste of the gear shows in the time between two swings. */
    @Test
    void hasteSpeedsUpItsSwingsAndCasts() {
        summon();
        int swing = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        float cast = body.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED);
        assertEquals(1f, cast, 0.001f);
        summon(MELEE_HASTE, 5, SPELL_HASTE, 5);
        assertEquals(swing / (1 + snap.ratingBonus(17) / 100), body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME), 1);
        assertEquals(1 / (1 + snap.ratingBonus(19) / 100), body.getFloat(UpdateFields.UNIT_MOD_CAST_SPEED), 0.001f);
    }

    /** TP-SL34-867: nobody parries without the skill or blocks without a shield. */
    @Test
    void itAvoidsBlowsLikeItsCharacter() {
        summon(PARRY, LOTS, BLOCK, LOTS, RESILIENCE, 20);
        assertEquals(MeleeTable.Outcome.HIT, struck(), "it learned no parry and has no shield");
        assertTrue(CritRules.meleeResilience(body) > 0);
        assertEquals(0, MeleeTable.shieldBlock(body));
        snap.spells.add(LEARNED_PARRY);
        summon(PARRY, LOTS);
        assertEquals(MeleeTable.Outcome.PARRY, struck());
        summon(DODGE, LOTS);
        assertEquals(MeleeTable.Outcome.DODGE, struck());

        snap.spells.add(LEARNED_BLOCK);
        ItemTemplate shield = new ItemTemplate();
        shield.entry = SHIELD;
        shield.itemClass = Player.ITEM_CLASS_ARMOR;
        shield.subClass = 6;
        shield.inventoryType = 14;
        shield.block = 30;
        equip(shield, Player.EQUIPMENT_SLOT_OFFHAND);
        summon(BLOCK, LOTS);
        assertEquals(MeleeTable.Outcome.BLOCK, struck());
        assertEquals(30, MeleeTable.shieldBlock(body));
        summon(DEFENSE, LOTS);
        assertEquals(MeleeTable.Outcome.MISS, struck());
    }

    private MeleeTable.Outcome struck() {
        body.setHealth(1_000);
        return world.combat.swing(foe, body, world.nowMs()).outcome();
    }

    /** TP-SL34-868: a trinket and Mark of the Wild on the body count while they last. */
    @Test
    void buffsOnTheBodyCountToo() {
        world.objectMgr.levelStats.putMeleeCrit(Player.CLASS_PALADIN, 1, 0f, 0.001f);
        line(BUFF_RATING, AuraEngine.SPELL_AURA_MOD_RATING, 1 << 8 | 1 << 17, 20);
        line(BUFF_AGILITY, AuraEngine.SPELL_AURA_MOD_STAT, 1, 50);
        summon();
        double plain = AbilityTable.critChance(body, foe, false);
        int swing = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        world.spells.apply(body, body, world.spells.catalog.info(BUFF_AGILITY), world.nowMs());
        CompanionBehavior.tick(world, p, 50);
        assertEquals(plain + 0.05, AbilityTable.critChance(body, foe, false), 0.001);
        world.spells.apply(body, body, world.spells.catalog.info(BUFF_RATING), world.nowMs());
        CompanionBehavior.tick(world, p, 50);
        assertEquals(plain + 0.05 + snap.ratingBonus(8) / 100, AbilityTable.critChance(body, foe, false), 0.001);
        assertTrue(body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME) < swing);
        run(61_000);
        CompanionBehavior.tick(world, p, 50);
        assertEquals(plain, AbilityTable.critChance(body, foe, false), 0.001);
        assertEquals(swing, body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME), 2);
    }

    /** TP-SL34-869: an ordinary creature keeps its five percent. */
    @Test
    void anEnemyStaysAsItWas() {
        Creature other = npc(MONSTER, 9);
        assertEquals(0.05, AbilityTable.critChance(other, foe, false), 0.0001);
        assertEquals(0f, other.spellHitChance());
        assertEquals(0, other.spellBaseDamageBonusDone(SHADOW));
        assertEquals(other.level / 2, MeleeTable.shieldBlock(other));
    }

    /** HitInfo of SMSG_ATTACKERSTATEUPDATE. */
    private int swing() {
        body.meleeCooldownMs = 0;
        client.clear();
        world.companionAssistMelee(p, body, foe);
        return new WowBuffer(client.payload(Opcodes.SMSG_ATTACKERSTATEUPDATE)).getU32();
    }

    private int cast() {
        int before = foe.health();
        CreatureCasts.answer(world, map, body, foe, BOLT);
        return before - foe.health();
    }

    private void line(int id, int aura, int misc, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private static ItemTemplate ring(int[] ratings, int line) {
        ItemTemplate t = new ItemTemplate();
        t.entry = RING;
        t.itemClass = Player.ITEM_CLASS_ARMOR;
        t.inventoryType = 11;
        for (int i = 0; i < ratings.length; i += 2) {
            t.statType[i / 2] = ratings[i];
            t.statValue[i / 2] = ratings[i + 1];
        }
        t.spellId[0] = line;
        t.spellTrigger[0] = 1;
        return t;
    }

    private void summon(int... ratings) {
        if (snap == null) {
            snap = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_PALADIN, 0, 1, 1,
                    1, 1, 0, world.objectMgr);
        }
        equip(ring(ratings, 0), RING_SLOT);
    }

    private void equip(ItemTemplate t, int slot) {
        world.objectMgr.items.put(t.entry, t);
        snap.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), t.entry);
        item.slot = slot;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        item.inventoryType = t.inventoryType;
        snap.items.put(Guid.low(item.guid), item);
        world.characters.save(snap);
        world.companions.dismiss(world, p);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        body.setHealth(1_000);
        client.clear();
    }
}
