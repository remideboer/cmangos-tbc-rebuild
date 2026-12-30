package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-568 to 581: what a companion casts by itself, and what it does with a click on its bar. */
class CompanionOrdersTest extends NpcScriptFixture {
    private static final int DOT = 70_700;
    private static final int BURN = 70_701;
    private static final int CARE = 70_702;
    private static final int GUARD = 70_703;
    /** Sinister Strike and Eviscerate, rank 1; the built-in rows cost mana. */
    private static final int STRIKE = 1752;
    private static final int FINISH = 2098;
    private static final int NO_COMBO_POINTS = 0x49;
    private static final int GLOBAL_MS = 1_500;
    private static final int DOT_MS = 18_000;
    private static final int COOLDOWN_MS = 8_000;
    private static final int COST = 40;
    private static final int BOW = 70_710;
    private static final int ARROW = 70_711;
    private static final int ARROWS = 200;
    private static final int RANGED_FLAG = 2;
    private static final int FOE = 6;
    private static final int FRIEND = 21;
    private static final int PERIODIC = SpellEngine.SPELL_AURA_PERIODIC_DAMAGE;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void spells() {
        spell(DOT, SpellEngine.EFFECT_APPLY_AURA, PERIODIC, 10, 0, 0, DOT_MS, FOE);
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 0, 0, 0, FOE);
        spell(CARE, SpellEngine.EFFECT_HEAL, 0, 100, 0, 0, 0, FRIEND);
        spell(GUARD, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, 0, 30_000, FRIEND);
        foe = npc(MONSTER, 10);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
    }

    /** TP-SL34-568 */
    @Test
    void aRunningDotMayTickAndTheNextSpellFills() {
        summon(Player.CLASS_PRIEST, DOT, BOLT);
        fight(10_000);
        assertEquals(1, casts(body, DOT));
        assertTrue(casts(body, BOLT) >= 5);
        client.clear();
        fight(12_000);
        assertEquals(1, casts(body, DOT), "again once it has run out");
    }

    /** TP-SL34-569 */
    @Test
    void aSpellThatAlsoHitsComesLastWhileItsBurnRuns() {
        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 30, 30, 30f, 0, 0, 0, 15_000,
                SpellEngine.EFFECT_APPLY_AURA, PERIODIC, 5, 5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0);
        target(BURN, SpellEngine.EFFECT_SCHOOL_DAMAGE, FOE);
        summon(Player.CLASS_WARLOCK, BURN, BOLT);
        fight(9_000);
        assertEquals(1, casts(body, BURN));
        assertTrue(casts(body, BOLT) >= 4);
        world.companions.dismiss(world, p);
        foe.auras.clear();
        summon(Player.CLASS_WARLOCK, BURN, 0);
        fight(9_000);
        assertTrue(casts(body, BURN) >= 4, "nothing better to do");
    }

    /** TP-SL34-570 */
    @Test
    void aClickDuringTheGlobalCooldownIsNotLost() {
        summon(Player.CLASS_PRIEST, BOLT, DOT);
        disable(1);
        fight(50);
        assertEquals(1, casts(body, BOLT));
        click(DOT, foe.guid);
        fight(GLOBAL_MS + 100);
        assertEquals(1, casts(body, DOT), "also with autocast off");
        client.clear();
        fight(GLOBAL_MS * 2);
        assertEquals(0, casts(body, DOT));
        assertTrue(casts(body, BOLT) > 0);
    }

    /** TP-SL34-571 */
    @Test
    void anOrderedHealGoesToTheSelectedFriendAndOtherwiseToThePlayer() {
        summon(Player.CLASS_PRIEST, CARE, 0);
        disable(0);
        p.setHealth(500);
        body.setHealth(500);
        click(CARE, foe.guid);
        fight(0);
        assertEquals(600, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        fight(GLOBAL_MS);
        click(CARE, body.guid);
        fight(50);
        assertEquals(600, body.health());
        fight(GLOBAL_MS);
        click(CARE, 0);
        fight(50);
        assertEquals(700, p.health());
        assertEquals(0, foe.threatManager.threatOf(p), 0.01f);
    }

    /** TP-SL34-572 */
    @Test
    void aShortShieldFromAnOrderShowsItsIcon() {
        summon(Player.CLASS_PRIEST, GUARD, 0);
        click(GUARD, p.guid);
        fight(50);
        assertTrue(p.hasAura(GUARD));
        assertEquals(GUARD, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + slot(p, GUARD)));
    }

    /** TP-SL34-573 */
    @Test
    void whatCannotBeCastIsRefusedAndDoesNotComeBack() {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 0, COOLDOWN_MS, 0, FOE);
        spell(CARE, SpellEngine.EFFECT_HEAL, 0, 100, COST, 0, 0, FRIEND);
        summon(Player.CLASS_PRIEST, BOLT, CARE);
        disable(0);
        disable(1);
        click(BOLT, foe.guid);
        fight(50);
        assertEquals(1, casts(body, BOLT));
        click(BOLT, foe.guid);
        assertEquals(SpellEngine.SPELL_FAILED_NOT_READY, refused(BOLT));
        fight(COOLDOWN_MS + GLOBAL_MS);
        assertEquals(0, casts(body, BOLT));
        click(BOLT, p.guid);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refused(BOLT));
        snap.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        click(CARE, p.guid);
        assertEquals(SpellEngine.SPELL_FAILED_NO_POWER, refused(CARE));
    }

    /** TP-SL34-574 */
    @Test
    void aClickWithoutATargetIsForTheEnemyOfThePlayer() {
        summon(Player.CLASS_PRIEST, BOLT, 0);
        disable(0);
        p.pet.victim = 0;
        click(BOLT, 0);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, refused(BOLT));
        p.victim = foe.guid;
        click(BOLT, 0);
        fight(50);
        assertEquals(1, casts(body, BOLT));
    }

    /** TP-SL34-575 */
    @Test
    void aHunterCompanionShootsItsSpellsBetweenItsArrows() {
        world.spells.rules.npc.put(BOLT, new NpcSpellRules.Row(5f, RANGED_FLAG, 0, 0, false, 1, false));
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 0, 6_000, 0, FOE);
        summon(Player.CLASS_HUNTER, BOLT, 0);
        arm();
        body.relocate(foe.x - 20, foe.y, foe.z, 0f);
        fight(13_000);
        assertEquals(3, casts(body, BOLT));
        assertTrue(snap.itemAt(0, Player.EQUIPMENT_SLOT_RANGED) != null);
        assertTrue(casts(body, 75) >= 3, "Auto Shot goes on");
        body.relocate(foe.x - 1, foe.y, foe.z, 0f);
        client.clear();
        fight(8_000);
        assertEquals(0, casts(body, BOLT), "too close for a shot");
    }

    /** TP-SL34-576 */
    @Test
    void everyPartOfASpellReachesTheFriend() {
        both(CARE, SpellEngine.EFFECT_HEAL, 0, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 0);
        both(GUARD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, AuraEngine.SPELL_AURA_MOD_STAT,
                -1);
        summon(Player.CLASS_DRUID, CARE, GUARD);
        disable(0);
        disable(1);
        p.setHealth(500);
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        click(CARE, p.guid);
        fight(50);
        assertEquals(CARE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURA + slot(p, CARE)), "it goes on healing");
        fight(GLOBAL_MS);
        click(GUARD, p.guid);
        fight(50);
        assertEquals(strength + 14, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_STAT0));
    }

    /** TP-SL34-577 */
    @Test
    void aCompanionDoesNotMountInItsOwnRight() {
        world.spells.catalog.putTemplate(GUARD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOUNTED, 1, 0, 0, 0, 0f, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        summon(Player.CLASS_WARLOCK, GUARD, 0);
        fight(3_000);
        assertFalse(body.hasAura(GUARD));
    }

    /** TP-SL34-578 */
    @Test
    void aSpellThatSlowsFirstAndHitsSecondIsAttackingToo() {
        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DECREASE_SPEED, 16, 0,
                -40, -40, 30f, 1_000, 0, 0, 5_000, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 30, 30, 0, 0, 0, 0, 0, 0, 0, 0,
                0);
        target(BURN, SpellEngine.EFFECT_APPLY_AURA, FOE);
        summon(Player.CLASS_MAGE, BURN, 0);
        body.relocate(foe.x - 20, foe.y, foe.z, 0f);
        fight(10_000);
        assertTrue(casts(body, BURN) >= 3);
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertEquals(20, body.distance2d(foe), 0.5, "it keeps its distance");
    }

    /** TP-SL34-579 */
    @Test
    void aKickWaitsForAnEnemyThatCasts() {
        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_INTERRUPT_CAST, 0, 1, 0, 0, 0, 5f, 0, 0, 1_000, 0,
                SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 30, 30, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1);
        target(BURN, SpellEngine.EFFECT_INTERRUPT_CAST, FOE);
        summon(Player.CLASS_WARRIOR, BURN, 0);
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        fight(3_000);
        assertEquals(0, casts(body, BURN));
        click(BURN, foe.guid);
        fight(50);
        assertEquals(1, casts(body, BURN), "an order is an order");
    }

    /** TP-SL34-580 */
    @Test
    void aSpellThatCostsAReagentUsesItUpAndIsRefusedWithout() {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20, 0, 0, 0, FOE);
        world.spells.reagents.put(BOLT, ARROW, 1);
        summon(Player.CLASS_WARLOCK, BOLT, 0);
        fight(3_000);
        assertEquals(0, casts(body, BOLT));
        click(BOLT, foe.guid);
        assertEquals(SpellEngine.SPELL_FAILED_REAGENTS, refused(BOLT));
        ItemTemplate shard = new ItemTemplate();
        shard.entry = ARROW;
        shard.stackable = ARROWS;
        world.objectMgr.items.put(ARROW, shard);
        put(ARROW, 0, 23, 1, shard);
        fight(6_000);
        assertEquals(1, casts(body, BOLT));
    }

    /** TP-SL34-581 */
    @Test
    void aRogueCompanionSavesFivePointsForItsFinishingMove() {
        summon(Player.CLASS_ROGUE, FINISH, STRIKE);
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        for (int i = 0; i < 4; i++) {
            rest();
            fight(GLOBAL_MS);
        }
        assertEquals(0, casts(body, FINISH));
        assertTrue(casts(body, STRIKE) >= 3);
        for (int i = 0; i < 4; i++) {
            rest();
            fight(GLOBAL_MS);
        }
        assertEquals(1, casts(body, FINISH));
        assertTrue(snap.combo.comboPoints() < 5, "the points are gone");
        client.clear();
        snap.combo.clearComboPoints();
        fight(50);
        click(FINISH, foe.guid);
        assertEquals(NO_COMBO_POINTS, refused(FINISH));
    }

    private void rest() {
        for (Unit u : List.of(body, snap)) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
            u.setInt(UpdateFields.UNIT_FIELD_POWER1, 1_000);
        }
    }

    private void both(int id, int effect, int aura, int second, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, 8, 0, 14, 14, 30f, 0, 0, 0, 1_800_000,
                SpellEngine.EFFECT_APPLY_AURA, second, 14, 14, 0, 0, 0, 0, 0, 0, 1, misc, 0, 0, 3_000, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {effect, SpellEngine.EFFECT_APPLY_AURA, 0}, new int[] {FRIEND, FRIEND, 0}, new int[3]));
    }

    private void fight(int ms) {
        for (int past = 0; past <= ms; past += 50) {
            world.advanceMs(50);
            foe.setHealth(foe.maxHealth());
            foe.auras.removeIf(a -> a.expireAtMs() > 0 && a.expireAtMs() <= world.nowMs());
            CompanionBehavior.tick(world, p, 50);
        }
    }

    private void click(int spell, long target) {
        WowBuffer b = new WowBuffer(20);
        b.putU64(body.guid);
        b.putU32(spell | PetHandler.ACT_DISABLED << 24);
        b.putU64(target);
        client.clear();
        client.handle(world, Opcodes.CMSG_PET_ACTION, b.array());
    }

    private int refused(int spell) {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_PET_CAST_FAILED));
        assertEquals(spell, b.getU32());
        return b.getU8();
    }

    private void disable(int slot) {
        int at = 3 + slot;
        p.companion.pet().actionBar[at] = p.companion.pet().actionBar[at] & 0xFFFFFF | PetHandler.ACT_DISABLED << 24;
    }

    private static int slot(Unit unit, int spell) {
        for (int i = 0; i < 40; i++) {
            if (unit.getInt(UpdateFields.UNIT_FIELD_AURA + i) == spell) {
                return i;
            }
        }
        return 0;
    }

    private void summon(int clazz, int first, int second) {
        String name = "Helper" + (char) ('a' + clazz) + (second == 0 ? "x" : "y");
        Player alt = world.characters.create(client.session().account().id(), name, 1, clazz, 0, 1, 1, 1, 1, 0,
                world.objectMgr);
        int slot = 0;
        for (int spell : new int[] {first, second}) {
            if (spell != 0) {
                alt.spells.add(spell);
                alt.actionButtons[slot++] = spell;
            }
        }
        world.characters.save(alt);
        world.companions.summon(world, p, name);
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 9, foe.y, foe.z, 0f);
        for (Unit u : List.of(body, p)) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
            u.setHealth(1_000);
        }
        client.clear();
        p.pet.victim = foe.guid;
        if (first == CARE || first == GUARD || second == CARE) {
            p.pet.victim = 0;
        }
    }

    private void arm() {
        ItemTemplate bow = new ItemTemplate();
        bow.entry = BOW;
        bow.itemClass = Player.ITEM_CLASS_WEAPON;
        bow.subClass = 2;
        bow.inventoryType = 15;
        bow.delay = 2_000;
        bow.ammoType = 2;
        bow.dmgMin[0] = 5;
        bow.dmgMax[0] = 5;
        world.objectMgr.items.put(BOW, bow);
        ItemTemplate arrow = new ItemTemplate();
        arrow.entry = ARROW;
        arrow.itemClass = 6;
        arrow.subClass = 2;
        arrow.stackable = ARROWS;
        world.objectMgr.items.put(ARROW, arrow);
        put(BOW, 0, Player.EQUIPMENT_SLOT_RANGED, 1, bow);
        put(ARROW, 0, 23, ARROWS, arrow);
        snap.setInt(UpdateFields.PLAYER_AMMO_ID, ARROW);
        assertTrue(org.tbc.world.combat.AutoShot.canShoot(world, snap));
    }

    private void put(int entry, int bag, int slot, int count, ItemTemplate t) {
        Item item = new Item(world.nextItemGuid(), entry);
        item.bag = bag;
        item.slot = slot;
        item.count = count;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        snap.items.put(Guid.low(item.guid), item);
    }

    private void spell(int id, int effect, int aura, int amount, int mana, int recoveryMs, int durationMs, int target) {
        world.spells.catalog.putTemplate(id, effect, aura, 32, mana, amount, amount, 30f, 0, 0, recoveryMs, durationMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        target(id, effect, target);
    }

    private void target(int id, int effect, int target) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }
}
