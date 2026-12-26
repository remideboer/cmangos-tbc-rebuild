package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-197, 198: a weapon casts its "Chance on hit" spell, and extra attacks are struck. */
class ChanceOnHitTest extends NpcScriptFixture {
    private static final int SWORD = 70_020;
    private static final int WOUND = 70_521;
    private static final int FURY = 70_522;
    private static final int THRASH = 70_523;
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int BLEEDING = 15;

    private Creature foe;

    /** In memory every roll is 1.0, so a chance above 100 always succeeds and one of 100 or less never does. */
    @BeforeEach
    void target() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        effect(WOUND, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 95, FOE);
        effect(FURY, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STAT, 40, SELF);
        effect(THRASH, SpellEngine.EFFECT_ADD_EXTRA_ATTACKS, 0, 2, SELF);
    }

    @Test
    void theWeaponWoundsTheOneItHits() {
        wield(WOUND, 60);
        client.clear();
        world.meleeHit(p, foe);
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(foe.guid, log.getPackedGuid());
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(WOUND, log.getU32());
        assertEquals(95, log.getU32());
        assertEquals(foe.health(), client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-662: the Rend of a Bloodrazor always bled, also on an enemy that resists bleeding. */
    @Test
    void theBleedOfAWeaponCanBeResistedWhileTheBlowLands() {
        effect(WOUND, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 20, FOE);
        world.spells.rules.putAbility(WOUND, new SpellRules.Ability(true, 0, 0, 0, 0, 2, 0, false));
        world.spells.rules.resists.put(WOUND, 2, 0, BLEEDING, 0, 0);
        wield(WOUND, 60);
        foe.applyMechanicResistanceMod(BLEEDING, 200, true);
        client.clear();
        int before = foe.health();
        world.meleeHit(p, foe);
        assertTrue(foe.health() < before);
        assertFalse(foe.hasAura(WOUND));
        byte[] miss = client.payload(Opcodes.SMSG_SPELLLOGMISS);
        assertEquals(SpellEngine.SPELL_MISS_RESIST, miss[miss.length - 1]);
        foe.applyMechanicResistanceMod(BLEEDING, 200, false);
        world.meleeHit(p, foe);
        assertTrue(foe.hasAura(WOUND));
    }

    @Test
    void theChanceFollowsTheProcsPerMinuteAndElseTheSpell() {
        wield(WOUND, 20);
        assertFalse(wounds(), "2 seconds at 20 a minute is two in three");
        wield(WOUND, 0);
        assertFalse(wounds(), "the default is 1.8% per second of speed");
        world.spells.rules.chanceOnHit.putChance(WOUND, 101);
        assertTrue(wounds());
        world.objectMgr.items.get(SWORD).spellTrigger[0] = 1;
        assertFalse(wounds(), "an Equip line is no Chance on hit");
    }

    @Test
    void whatStrengthensTheWielderLandsOnTheWielder() {
        wield(FURY, 60);
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        world.meleeHit(p, foe);
        run(100);
        assertTrue(p.auras.stream().anyMatch(a -> a.spellId() == FURY));
        assertFalse(foe.auras.stream().anyMatch(a -> a.spellId() == FURY));
        assertEquals(strength + 40, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
    }

    @Test
    void extraAttacksAreStruckAtOnceAndEarnNoMore() {
        wield(THRASH, 60);
        client.clear();
        client.attackSwing(world, foe.guid);
        run(300);
        assertEquals(3, swings(p.guid), "one swing and two extra");
        run(2_000);
        assertEquals(6, swings(p.guid), "and so does the next one");
    }

    @Test
    void anEnemyWithThrashStrikesAgain() {
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        world.engage(foe, p);
        run(500);
        foe.meleeCooldownMs = 60_000;
        client.clear();
        new CreatureCasts(world, map).cast(foe, foe, THRASH);
        run(300);
        assertEquals(2, swings(foe.guid));
    }

    private long swings(long attacker) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream().map(WowBuffer::new).filter(b -> {
            b.getU32();
            return b.getPackedGuid() == attacker;
        }).count();
    }

    private boolean wounds() {
        client.clear();
        world.meleeHit(p, foe);
        return client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
    }

    private void effect(int id, int effect, int aura, int amount, int target) {
        world.spells.putTemplate(id, effect, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private void wield(int spell, float perMinute) {
        ItemTemplate t = new ItemTemplate();
        t.entry = SWORD;
        t.itemClass = Player.ITEM_CLASS_WEAPON;
        t.inventoryType = 13;
        t.subClass = 7;
        t.delay = 2_000;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        t.spellId[0] = spell;
        t.spellTrigger[0] = 2;
        t.spellPerMinute[0] = perMinute;
        world.objectMgr.items.put(SWORD, t);
        p.items.values().removeIf(i -> i.bag == 0 && i.slot == Player.EQUIPMENT_SLOT_MAINHAND);
        Item item = new Item(world.nextItemGuid(), SWORD);
        item.slot = Player.EQUIPMENT_SLOT_MAINHAND;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        p.items.put(Guid.low(item.guid), item);
        p.gearStale = true;
        run(100);
    }
}
