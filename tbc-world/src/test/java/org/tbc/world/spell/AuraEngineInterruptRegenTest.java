package org.tbc.world.spell;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Recovery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-238 — SPELL_AURA_INTERRUPT_REGEN (94).
 * CMaNGOS HandleNoImmediateEffect; Player::RegenerateAll skips OOC rage decay.
 */
class AuraEngineInterruptRegenTest {
    private static final SpellInfo INTERRUPT = new SpellInfo(
            999197, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_INTERRUPT_REGEN, 0, 0, 0, 0, 0f);

    private static Player warriorWithRage() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Player p = new Player();
        p.race = 1;
        p.clazz = 1;
        p.level = 1;
        p.initStatsForLevel(mgr.levelStats);
        p.applyCreateFields();
        p.rageGains.setRage(500);
        return p;
    }

    @Test
    void applyAuraWhenInterruptRegenShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_INTERRUPT_REGEN));
        Player player = warriorWithRage();
        eng.apply(player, player, INTERRUPT);
        assertTrue(player.hasAura(999197));
        assertTrue(player.regeneration.interruptRegen());
    }

    @Test
    void regenerateAllWhenInterruptRegenShouldNotDecayRage() {
        SpellEngine eng = new SpellEngine();
        Player player = warriorWithRage();
        eng.apply(player, player, INTERRUPT);
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        assertEquals(500, player.rageGains.rage());
    }

    @Test
    void unapplyWhenInterruptRegenShouldAllowRageDecay() {
        SpellEngine eng = new SpellEngine();
        Player player = warriorWithRage();
        eng.apply(player, player, INTERRUPT);
        eng.auras().unapply(player, INTERRUPT);
        assertFalse(player.regeneration.interruptRegen());
        player.recovery.regenerateAll(Recovery.REGEN_TIME_FULL);
        // uint32(2000/200)*2.5 = 25 stored rage lost → 475
        assertEquals(475, player.rageGains.rage());
    }

    @Test
    void applyWhenDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = warriorWithRage();
        dead.setHealth(0);
        eng.apply(dead, dead, INTERRUPT);
        assertFalse(dead.regeneration.interruptRegen());
        new AuraEngine().apply(null, INTERRUPT);
        new AuraEngine().unapply(null, INTERRUPT);
    }
}
