package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1142 to 1145: spirit and intellect of gear and buffs count for what somebody recovers. docs/features/companion-parity.md. */
class SpiritRegenTest extends NpcScriptFixture {
    private static final int SPIRIT_BUFF = 75_401;
    private static final int ARMOR = 75_402;
    private static final int INNERVATE = 75_403;
    private static final int DREAM = 75_404;
    private static final int SPIRIT = 4;
    private static final int INTELLECT = 3;
    private static final int MUCH = 100_000;
    private static final int STEP = 2_000;

    private WowClientDouble mage;
    private Player m;

    @BeforeEach
    void aThirstyMage() {
        aura(SPIRIT_BUFF, AuraEngine.SPELL_AURA_MOD_STAT, 200, SPIRIT);
        aura(ARMOR, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_INTERRUPT, 100, 0);
        aura(INNERVATE, AuraEngine.SPELL_AURA_MOD_POWER_REGEN_PERCENT, 400, 0);
        aura(DREAM, AuraEngine.SPELL_AURA_MOD_MANA_REGEN_FROM_STAT, 500, INTELLECT);
        mage = new WowClientDouble();
        mage.connect(ACC);
        mage.login(world, world.characters.create(ACC.id(), "Sage", 1, Player.CLASS_MAGE, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        m = mage.session().player();
        drain(m);
    }

    @Test
    @DisplayName("TP-SL34-1142: a player with a buff or gear for spirit recovers more mana and health, and the client shows it")
    void aPlayerRecoversWithItsStatsOfNow() {
        int mana = gain(m, UpdateFields.UNIT_FIELD_POWER1, () -> mage.session().tick(world, STEP));
        int health = gain(m, UpdateFields.UNIT_FIELD_HEALTH, () -> mage.session().tick(world, STEP));
        float shown = m.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN);
        apply(m, SPIRIT_BUFF);
        mage.clear();
        assertTrue(gain(m, UpdateFields.UNIT_FIELD_POWER1, () -> mage.session().tick(world, STEP)) > mana * 5);
        assertTrue(Float.intBitsToFloat(mage.valuesField(m.guid, UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN)) > shown * 5);
        assertTrue(gain(m, UpdateFields.UNIT_FIELD_HEALTH, () -> mage.session().tick(world, STEP)) > health * 2);
        AuraRemoval.drop(world.spells, m, SPIRIT_BUFF, (op, b) -> { });
        assertEquals(mana, gain(m, UpdateFields.UNIT_FIELD_POWER1, () -> mage.session().tick(world, STEP)), 1);
    }

    @Test
    @DisplayName("TP-SL34-1143: the buffs on the body of a companion count for its mana")
    void aCompanionRecoversWithItsBuffs() {
        Creature body = companion();
        int plain = gain(body, UpdateFields.UNIT_FIELD_POWER1, this::pass);
        apply(body, SPIRIT_BUFF);
        int inspired = gain(body, UpdateFields.UNIT_FIELD_POWER1, this::pass);
        assertTrue(inspired > plain * 5, plain + " " + inspired);
        apply(body, INNERVATE);
        assertTrue(gain(body, UpdateFields.UNIT_FIELD_POWER1, this::pass) > inspired * 4);
    }

    @Test
    @DisplayName("TP-SL34-1144: Mage Armor lets a companion that casts recover in a fight, and only as long as it lasts")
    void mageArmorWorksInAFight() {
        Creature body = companion();
        apply(body, SPIRIT_BUFF);
        assertEquals(0, gain(body, UpdateFields.UNIT_FIELD_POWER1, () -> fighting(body)));
        apply(body, ARMOR);
        assertTrue(gain(body, UpdateFields.UNIT_FIELD_POWER1, () -> fighting(body)) > 0);
        AuraRemoval.drop(world.spells, body, ARMOR, (op, b) -> { });
        assertEquals(0, gain(body, UpdateFields.UNIT_FIELD_POWER1, () -> fighting(body)));
    }

    @Test
    @DisplayName("TP-SL34-1144: a fight itself does not stop the mana of a companion that spends none")
    void aFightDoesNotStopMana() {
        Creature body = companion();
        apply(body, SPIRIT_BUFF);
        int calm = gain(body, UpdateFields.UNIT_FIELD_POWER1, this::pass);
        body.inCombat = true;
        assertTrue(calm > 0);
        assertEquals(calm, gain(body, UpdateFields.UNIT_FIELD_POWER1, this::pass), 1);
    }

    @Test
    @DisplayName("TP-SL34-1145: mana from a part of the intellect flows in a fight too")
    void manaFromIntellect() {
        Creature body = companion();
        apply(body, DREAM);
        int expected = 2 * body.statWorth(INTELLECT);
        assertEquals(expected, gain(body, UpdateFields.UNIT_FIELD_POWER1, () -> fighting(body)), 2);
    }

    /** In a fight, and it has just spent mana. Without an enemy the fight is over after every step. */
    private void fighting(Creature body) {
        body.inCombat = true;
        p.companions[0].snapshot().recovery.noteManaUse();
        pass();
    }

    private Creature companion() {
        Player alt = world.characters.create(ACC.id(), "Acolyte", 1, Player.CLASS_PRIEST, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Acolyte");
        Creature body = p.companions[0].worldBody();
        drain(p.companions[0].snapshot());
        drain(body);
        pass();
        return body;
    }

    private void pass() {
        world.advanceMs(STEP);
        org.tbc.world.companion.CompanionBehavior.tick(world, p, STEP);
    }

    private static int gain(Unit who, int field, Runnable time) {
        int before = who.getInt(field);
        time.run();
        return who.getInt(field) - before;
    }

    private static void drain(Unit who) {
        who.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, MUCH);
        who.setHealth(MUCH / 2);
        who.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, MUCH);
        who.setInt(UpdateFields.UNIT_FIELD_POWER1, MUCH / 2);
    }

    private void apply(Unit who, int spell) {
        world.spells.apply(who, who, world.spells.catalog.info(spell), world.nowMs());
    }

    private void aura(int id, int aura, int amount, int misc) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 600_000, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, misc, 0, 0);
    }
}
