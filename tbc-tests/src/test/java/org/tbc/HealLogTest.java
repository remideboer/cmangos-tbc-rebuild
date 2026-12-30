package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** TP-SL34-108: the combat log shows what a heal was worth, also when the target was not hurt that much. */
class HealLogTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int HOLY_SHOCK = 20473;
    private static final int HOLY_SHOCK_HEAL = 25914;
    private static final int FLASH = 99_051;
    private static final int RENEW = 99_052;
    private static final int LAY_ON_HANDS = 99_053;
    private static final int PERCENT = 99_054;
    private static final int MAX = 2_000;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Healer", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.level = 70;
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, MAX);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setPower(1_000);
        p.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 1, 0f);
        spell(HOLY_SHOCK, 3, 1);
        spell(HOLY_SHOCK_HEAL, SpellEngine.EFFECT_HEAL, 365);
        spell(FLASH, SpellEngine.EFFECT_HEAL, 365);
        spell(LAY_ON_HANDS, SpellEngine.EFFECT_HEAL_MAX_HEALTH, 0);
        spell(PERCENT, SpellEngine.EFFECT_HEAL_PCT, 10);
    }

    @Test
    void holyShockShowsItsFullHealAtFullAndNearlyFullHealth() {
        assertHeal(HOLY_SHOCK, HOLY_SHOCK_HEAL, MAX, 365, false);
        assertHeal(HOLY_SHOCK, HOLY_SHOCK_HEAL, MAX - 10, 365, false);
        assertHeal(HOLY_SHOCK, HOLY_SHOCK_HEAL, 500, 365, false);
    }

    @Test
    void anOrdinaryHealShowsItsFullHealAtFullAndNearlyFullHealth() {
        assertHeal(FLASH, FLASH, MAX, 365, false);
        assertHeal(FLASH, FLASH, MAX - 10, 365, false);
        assertHeal(FLASH, FLASH, 500, 365, false);
    }

    @Test
    void aCriticalHealIsCriticalAlsoWhenLittleOfItFits() {
        p.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 1, 101f);
        assertHeal(FLASH, FLASH, MAX - 10, 547, true);
        assertHeal(HOLY_SHOCK, HOLY_SHOCK_HEAL, MAX - 10, 547, true);
    }

    /** A bonus makes a heal larger than its base; that alone is not a critical heal. */
    @Test
    void aHealAboveItsBaseIsNotCritical() {
        p.healing.applyHealingTakenPctMod(100, true);
        assertHeal(FLASH, FLASH, 500, 730, false);
    }

    @Test
    void healsByMaximumHealthAndByPercentageAreShownToo() {
        assertHeal(LAY_ON_HANDS, LAY_ON_HANDS, MAX - 10, MAX, false);
        assertHeal(PERCENT, PERCENT, MAX - 10, 200, false);
    }

    /** CMaNGOS PeriodicTick: nothing at full health, else the whole tick. */
    @Test
    void aHealOverTimeShowsTheWholeTick() {
        world.spells.catalog.putTemplate(RENEW, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 0,
                100, 100, 0f, 0, 0, 0, 9_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 3_000, 0, 0);
        p.setHealth(MAX - 10);
        cast(RENEW);
        client.clear();
        run(3_200);
        WowBuffer tick = new WowBuffer(client.payload(Opcodes.SMSG_PERIODICAURALOG));
        tick.getPackedGuid();
        tick.getPackedGuid();
        assertEquals(RENEW, tick.getU32());
        tick.getU32();
        assertEquals(AuraEngine.SPELL_AURA_PERIODIC_HEAL, tick.getU32());
        assertEquals(100, tick.getU32());
        client.clear();
        run(3_200);
        assertFalse(client.saw(Opcodes.SMSG_PERIODICAURALOG), "nothing to heal");
    }

    private void assertHeal(int spell, int logged, int health, int amount, boolean critical) {
        p.setHealth(health);
        client.clear();
        cast(spell);
        int[] log = log(logged);
        assertEquals(amount, log[0]);
        assertEquals(critical ? 1 : 0, log[1]);
        assertEquals(Math.min(MAX, health + amount), p.health());
        assertEquals(p.health(), client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    private int[] log(int spell) {
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLHEALLOG));
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(spell, log.getU32());
        return new int[] {(int) log.getU32(), log.getU8()};
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
            client.session().tick(world, 100);
        }
    }

    private void cast(int spell) {
        p.spells.add(spell);
        p.cooldowns.resetGcd(133);
        client.castSpell(world, spell, 1, p.guid);
    }

    private void spell(int id, int effect, int amount) {
        world.spells.catalog.putTemplate(id, effect, 0, 2, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }
}
