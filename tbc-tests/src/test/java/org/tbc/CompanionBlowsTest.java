package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.WeaponEnchants;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-557 to 567, 622 and 623: the blows, spells and wounds of a companion are answered as those of a player are. */
class CompanionBlowsTest extends NpcScriptFixture {
    private static final int LINE = 70_600;
    private static final int STRIKE = 70_610;
    private static final int MEND = 70_611;
    private static final int EXTRA = 70_612;
    private static final int CARE = 70_620;
    private static final int LIGHT = 20185;
    private static final int LIGHT_HEALS = 20267;
    private static final int WISDOM = 20186;
    private static final int WISDOM_MANA = 20268;
    private static final int EARTH_SHIELD = 974;
    private static final int EARTH_HEAL = 379;
    private static final int EMBRACE = 15286;
    private static final int EMBRACE_HEALS = 15290;
    private static final int SWEEPING = 12328;
    private static final int SECOND_BLADE = 12723;
    private static final int CURSE = 70_621;
    private static final int MINUTES = 300_000;
    private static final int ATTUNEMENT = 31785;
    private static final int ATTUNED = 31786;
    private static final int ENCHANT = 4_242;
    private static final int SWORD = 70_031;
    private static final int TRINKET = 70_030;
    private static final int TRINKET_SLOT = 12;
    private static final int OFF_HAND = Player.EQUIPMENT_SLOT_OFFHAND;
    /** HITINFO_LEFTSWING. */
    private static final int LEFT = 4;
    private static final int SHADOW = 32;
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int PARTY = 20;
    private static final int PROC = SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL;
    private static final int DUMMY = SpellEngine.SPELL_AURA_DUMMY;
    private static final int LANDED = ProcRules.HIT | ProcRules.CRIT;

    private Creature foe;
    private Creature body;
    private Player snap;

    @BeforeEach
    void companion() {
        effect(STRIKE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 77, FOE, 0);
        effect(MEND, SpellEngine.EFFECT_HEAL, 0, 2, 55, SELF, 0);
        effect(EXTRA, SpellEngine.EFFECT_ADD_EXTRA_ATTACKS, 0, 1, 1, SELF, 0);
        effect(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 200, FOE, 0);
        effect(CARE, SpellEngine.EFFECT_HEAL, 0, 2, 100, FRIEND, 0);
        foe = enemy(3);
    }

    /** TP-SL34-557 */
    @Test
    void aTalentAndATrinketOfTheCompanionAnswerItsBlow() {
        summon(0);
        rule(LINE, true, ProcRules.DEAL_SWING, STRIKE, 0);
        blow();
        assertEquals(0, casts(body, STRIKE), "nobody has the talent");
        snap.spells.add(LINE);
        client.clear();
        blow();
        assertEquals(1, casts(body, STRIKE));
        assertEquals(foe.health(), client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
        rule(LINE + 1, false, ProcRules.DEAL_SWING, MEND, 0);
        wear(TRINKET_SLOT, TRINKET, LINE + 1);
        body.setHealth(10);
        client.clear();
        blow();
        assertEquals(65, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_HEALTH));
        float mine = foe.threatManager.threatOf(p);
        assertEquals(0f, mine, 0.01f, "the hate is for the companion");
        assertTrue(foe.threatManager.threatOf(body) >= 2 * 77);
    }

    /** TP-SL34-558 */
    @Test
    void judgementsOfLightAndWisdomGiveToTheCompanionToo() {
        summon(0);
        effect(LIGHT_HEALS, SpellEngine.EFFECT_HEAL, 0, 2, 25, SELF, 0);
        effect(WISDOM_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 2, 33, SELF, 0);
        judged(LIGHT);
        judged(WISDOM);
        body.setHealth(100);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        blow();
        assertEquals(125, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(133, client.valuesField(body.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertTrue(client.saw(Opcodes.SMSG_SPELLENERGIZELOG));
    }

    /** TP-SL34-559 */
    @Test
    void theEnchantOnItsWeaponGoesOff() {
        summon(0);
        world.spells.rules.enchants.put(ENCHANT, new WeaponEnchants.Proc(STRIKE, 101));
        wear(Player.EQUIPMENT_SLOT_MAINHAND, SWORD, 0).enchant = ENCHANT;
        client.clear();
        blow();
        assertEquals(1, casts(body, STRIKE));
    }

    /** TP-SL34-560 */
    @Test
    void whoStrikesTheCompanionMeetsItsShields() {
        summon(0);
        world.spells.rules.procRules.putSpent(rule(LINE, false, ProcRules.TAKE_SWING, STRIKE, 2));
        body.auras.add(new Unit.Aura(LINE, 0, 1));
        effect(EARTH_HEAL, SpellEngine.EFFECT_HEAL, 0, 8, 1, SELF, 0);
        effect(EARTH_SHIELD, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 8, 150, FRIEND, 0);
        world.spells.rules.procRules.putSpent(new ProcRules.Rule(EARTH_SHIELD, "Earth Shield:11", 1, false,
                ProcRules.TAKE_SWING, 100, 6, 0, -1, 0, List.of(new ProcRules.Effect(DUMMY, 0, 150, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, 0, 0f, 0f, 3_000)));
        p.spells.add(EARTH_SHIELD);
        client.castSpell(world, EARTH_SHIELD, 1, body.guid);
        assertTrue(body.hasAura(EARTH_SHIELD));
        world.engage(foe, body);
        body.setHealth(100);
        client.clear();
        world.creatureMeleeHit(foe, body);
        assertEquals(1, casts(body, STRIKE));
        assertEquals(1, packets(Opcodes.SMSG_SPELLHEALLOG).size());
        world.creatureMeleeHit(foe, body);
        world.creatureMeleeHit(foe, body);
        assertEquals(2, casts(body, STRIKE), "two charges");
        assertEquals(HEALTH - 2 * 77, foe.health());
    }

    /** TP-SL34-561 */
    @Test
    void anEnemyThatDiesOfTheAnswerIsAKillOfTheOwner() {
        summon(0);
        rule(LINE, false, ProcRules.TAKE_SWING, STRIKE, 0);
        body.auras.add(new Unit.Aura(LINE, 0, 1));
        blow();
        foe.setHealth(50);
        int xp = p.experience.xp;
        client.clear();
        world.creatureMeleeHit(foe, body);
        assertFalse(foe.alive());
        assertTrue(p.experience.xp > xp);
        assertEquals(1, packets(Opcodes.SMSG_LOG_XPGAIN).size(), "once");
        run(300);
        assertFalse(body.inCombat);
        assertFalse(p.inCombat);
    }

    /** TP-SL34-562 */
    @Test
    void itsSpellsAndHealsAreAnsweredToo() {
        summon(BOLT);
        rule(LINE, true, ProcRules.DEAL_HARMFUL_SPELL, STRIKE, 0);
        snap.spells.add(LINE);
        order();
        assertEquals(1, casts(body, BOLT));
        assertEquals(1, casts(body, STRIKE));
        assertEquals(HEALTH - 277, foe.health());
    }

    /** TP-SL34-562 */
    @Test
    void theHealOfACompanionFeedsSpiritualAttunement() {
        summon(CARE);
        world.companions.setRole(p, 0, CompanionRole.HEALER);
        effect(ATTUNED, SpellEngine.EFFECT_ENERGIZE, 0, 2, 1, SELF, 0);
        world.spells.rules.procRules.put(new ProcRules.Rule(ATTUNEMENT, "Spiritual Attunement:10", 1, true,
                ProcRules.TAKE_HELPFUL_SPELL, 100, 0, 0, -1, 0, List.of(new ProcRules.Effect(DUMMY, 0, 10, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, LANDED, 0f, 0f, 0)));
        p.spells.add(ATTUNEMENT);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        p.setHealth(1_000);
        CompanionBehavior.tick(world, p, 50);
        int healed = p.health() - 1_000;
        assertTrue(healed >= 100);
        assertEquals(100 + healed / 10, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    /** TP-SL34-563 */
    @Test
    void swordSpecializationGivesTheCompanionOneMoreSwing() {
        summon(0);
        rule(LINE, true, ProcRules.DEAL_SWING, EXTRA, 0);
        snap.spells.add(LINE);
        blow();
        assertEquals(2, packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).size(), "and that one gives no third");
    }

    /** TP-SL34-564 */
    @Test
    void theSpellOfAnEnemyIsAnswered() {
        summon(0);
        rule(LINE, false, ProcRules.TAKE_HARMFUL_SPELL, STRIKE, 0);
        body.auras.add(new Unit.Aura(LINE, 0, 1));
        world.engage(foe, body);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        body.setHealth(5_000);
        client.clear();
        new CreatureCasts(world, map).cast(foe, body, BOLT);
        assertEquals(1, casts(body, STRIKE));
        assertEquals(HEALTH - 77, foe.health());
    }

    /** TP-SL34-565 */
    @Test
    void theVampiricEmbraceOfACompanionHealsThePlayer() {
        summon(BOLT);
        effect(EMBRACE, SpellEngine.EFFECT_APPLY_AURA, DUMMY, SHADOW, 15, FOE, 0);
        effect(EMBRACE_HEALS, SpellEngine.EFFECT_HEAL, 0, SHADOW, 1, PARTY, 0);
        foe.auras.add(new Unit.Aura(EMBRACE, 60_000, 1, 0, world.nowMs() + 60_000, 0, 0, body.guid));
        p.setHealth(1_000);
        order();
        assertEquals(1_030, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-567 */
    @Test
    void aCompanionKeepsItsCurseForTheEnemy() {
        upkeep(FOE);
        summon(CURSE);
        idle();
        assertFalse(body.hasAura(CURSE));
        assertFalse(p.hasAura(CURSE));
        upkeep(FRIEND);
        idle();
        assertTrue(body.hasAura(CURSE));
    }

    /** TP-SL34-622 */
    @Test
    void theSecondWeaponStrikesAtItsOwnSpeedWithItsOwnDamage() {
        summon(0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 600_000);
        weapons(100, 3_000, 30, 1_000);
        swings(3_000);
        assertEquals(1, struck(0), "one weapon");
        wear(OFF_HAND, SWORD, 0);
        weapons(100, 3_000, 30, 1_000);
        foe.auras.clear();
        swings(5_900);
        assertEquals(2, struck(0));
        assertTrue(struck(LEFT) >= 5 && struck(LEFT) <= 6, "left " + struck(LEFT));
        assertEquals(2 * 100 + struck(LEFT) * 30, HEALTH - foe.health(), 2);
        assertEquals(foe.health(), client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
        snap.attackTimes.form(1_000);
        swings(3_000);
        assertEquals(0, struck(LEFT), "a cat has no second weapon");
    }

    /** TP-SL34-623 */
    @Test
    void thePoisonOnTheSecondWeaponGoesOffAndTheMainHandHasNone() {
        summon(0);
        world.spells.rules.enchants.put(ENCHANT, new WeaponEnchants.Proc(STRIKE, 101));
        wear(OFF_HAND, SWORD, 0).enchant = ENCHANT;
        weapons(100, 60_000, 30, 60_000);
        swings(100);
        assertEquals(0, casts(body, STRIKE));
        swings(300);
        assertEquals(1, struck(LEFT));
        assertEquals(1, casts(body, STRIKE));
    }

    private void weapons(int main, int mainMs, int off, int offMs) {
        for (Unit u : List.of(body, snap)) {
            u.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, main);
            u.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, main);
            u.setFloat(UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE, off);
            u.setFloat(UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, off);
            u.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, mainMs);
            u.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + Unit.OFF_ATTACK, offMs);
        }
    }

    private void swings(int ms) {
        client.clear();
        foe.setHealth(HEALTH);
        p.pet.victim = foe.guid;
        for (int past = 0; past < ms; past += 50) {
            world.advanceMs(50);
            CompanionBehavior.tick(world, p, 50);
        }
    }

    /** Swings the client saw, {@link #LEFT} for the second weapon. */
    private long struck(int hand) {
        return packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).stream()
                .filter(b -> (WowClientDouble.u32le(b, 0) & LEFT) == hand).count();
    }

    private void upkeep(int target) {
        world.spells.catalog.putTemplate(CURSE, SpellEngine.EFFECT_APPLY_AURA, DUMMY, SHADOW, 0, 1, 1, 100f, 0, 0, 0,
                MINUTES, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(CURSE, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {target, 0, 0}, new int[3]));
    }

    private void idle() {
        for (int i = 0; i < 60; i++) {
            CompanionBehavior.tick(world, p, 50);
        }
    }

    /** TP-SL34-566 */
    @Test
    void sweepingStrikesHitsASecondEnemyThatThenHatesTheCompanion() {
        summon(0);
        Creature second = enemy(4);
        effect(SECOND_BLADE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 1, FOE, 0);
        ProcRules.Rule rule = new ProcRules.Rule(SWEEPING, "Sweeping Strikes:4", 0, false,
                ProcRules.DEAL_SWING, 100, 10, 0, -1, 0, List.of(new ProcRules.Effect(DUMMY, 0, 0, 0L)),
                new ProcRules.Event(0, 0, new long[3], 0, LANDED, 0f, 0f, 0));
        world.spells.rules.procRules.put(rule);
        world.spells.rules.procRules.putSpent(rule);
        body.auras.add(new Unit.Aura(SWEEPING, 0, 1));
        blow();
        assertEquals(HEALTH - foe.health(), HEALTH - second.health());
        assertTrue(second.health() < HEALTH);
        assertTrue(second.inCombat);
        assertEquals(body.guid, second.victim);
        second.setHealth(1);
        int xp = p.experience.xp;
        blow();
        assertFalse(second.alive());
        assertTrue(p.experience.xp > xp, "a kill of the owner");
    }

    /** A companion next to the enemy, with {@code spell} on its bar. */
    private void summon(int spell) {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_PALADIN, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        if (spell != 0) {
            alt.spells.add(spell);
            alt.actionButtons[0] = spell;
        }
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        body.setHealth(1_000);
        client.clear();
    }

    private void blow() {
        body.meleeCooldownMs = 0;
        client.clear();
        world.companionAssistMelee(p, body, foe);
    }

    private void order() {
        client.clear();
        p.pet.victim = foe.guid;
        CompanionBehavior.tick(world, p, 50);
    }

    private Creature enemy(float away) {
        Creature c = npc(MONSTER, away);
        c.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        c.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        return c;
    }

    private void judged(int debuff) {
        effect(debuff, SpellEngine.EFFECT_APPLY_AURA, PROC, 2, 0, FOE, 0);
        rule(debuff, false, ProcRules.TAKE_SWING, 0, 0);
        foe.auras.add(new Unit.Aura(debuff, 20_000, 1, 0, world.nowMs() + 20_000, 0, 0, p.guid));
    }

    private ProcRules.Rule rule(int id, boolean talent, int flags, int casts, int charges) {
        ProcRules.Rule rule = new ProcRules.Rule(id, "line " + id, 1, talent, flags, 100, charges, 0, -1, 0,
                List.of(new ProcRules.Effect(PROC, casts, 0, 0L)), ProcRules.Event.NONE);
        world.spells.rules.procRules.put(rule);
        return rule;
    }

    private void effect(int id, int effect, int aura, int school, int amount, int target, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private Item wear(int slot, int entry, int line) {
        ItemTemplate t = new ItemTemplate();
        t.entry = entry;
        boolean weapon = slot == Player.EQUIPMENT_SLOT_MAINHAND || slot == OFF_HAND;
        t.itemClass = weapon ? Player.ITEM_CLASS_WEAPON : Player.ITEM_CLASS_ARMOR;
        t.inventoryType = weapon ? 13 : 12;
        t.subClass = weapon ? 7 : 0;
        t.delay = 2_000;
        t.dmgMin[0] = 10;
        t.dmgMax[0] = 10;
        t.spellId[0] = line;
        t.spellTrigger[0] = 1;
        world.objectMgr.items.put(entry, t);
        snap.items.values().removeIf(i -> i.bag == 0 && i.slot == slot);
        Item item = new Item(world.nextItemGuid(), entry);
        item.slot = slot;
        item.itemClass = t.itemClass;
        item.subClass = t.subClass;
        snap.items.put(Guid.low(item.guid), item);
        world.characters.save(snap);
        world.companions.dismiss(world, p);
        world.companions.summon(world, p, "Helper");
        body = p.companion.worldBody();
        snap = p.companion.snapshot();
        body.relocate(foe.x - 2, foe.y, foe.z, 0f);
        return snap.itemAt(0, slot);
    }
}
