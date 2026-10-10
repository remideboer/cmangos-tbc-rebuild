package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-275 — SPELL_AURA_POWER_BURN_MANA (162).
 * CMaNGOS HandleAuraPowerBurn; PeriodicTick burns matching power.
 */
class AuraEnginePowerBurnManaTest {
    private static final SpellEngine.SpellInfo BURN = new SpellEngine.SpellInfo(
            999314, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_POWER_BURN_MANA, 0, 0, 30, 30, 0f, Player.POWER_MANA);

    @Test
    void applyAuraWhenPowerBurnManaShouldRegisterAmount() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_POWER_BURN_MANA));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, BURN);
        assertTrue(player.hasAura(999314));
        assertEquals(30, player.powerBurnManaAmount());
    }

    @Test
    void tickWhenPowerBurnManaShouldDrainMana() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        player.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        eng.apply(player, player, BURN);
        assertEquals(30, player.tickPowerBurnMana());
        assertEquals(70, player.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void unapplyWhenPowerBurnManaShouldStopBurn() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        player.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        eng.apply(player, player, BURN);
        eng.auras().unapply(player, BURN);
        assertEquals(0, player.powerBurnManaAmount());
        assertEquals(0, player.tickPowerBurnMana());
        assertEquals(100, player.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    @Test
    void applyWhenDeadOrZeroAmountShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, BURN);
        assertEquals(0, dead.powerBurnManaAmount());

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999315, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_POWER_BURN_MANA,
                0, 0, 0, 0, 0f, Player.POWER_MANA));
        assertEquals(0, player.powerBurnManaAmount());
        new AuraEngine().apply(null, BURN);
        new AuraEngine().unapply(null, BURN);
    }
}
