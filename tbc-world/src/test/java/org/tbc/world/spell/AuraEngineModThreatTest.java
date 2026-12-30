package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-204 — SPELL_AURA_MOD_THREAT (10).
 * CMaNGOS HandleModThreat → ApplyPercentModFloatVar(m_threatModifier[school], amount, apply)
 * for each school bit in misc mask.
 */
class AuraEngineModThreatTest {
    /** Blessing of Salvation-style −30% all schools (mask 127). */
    private static final SpellInfo SALVATION = new SpellInfo(
            1038, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_THREAT, 0, 0, -30, -30, 0f, 127);

    @Test
    void applyAuraWhenModThreatShouldScaleThreatModifiersForMaskedSchools() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_THREAT));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, SALVATION);

        assertTrue(player.hasAura(1038));
        for (int school = 0; school < AuraEngine.MAX_SPELL_SCHOOL; school++) {
            assertEquals(0.7f, player.threatMods.threatModifier(school), 0.001f);
        }
    }

    @Test
    void unapplyWhenModThreatShouldRestoreThreatModifiers() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, SALVATION);
        eng.auras().unapply(player, SALVATION);
        for (int school = 0; school < AuraEngine.MAX_SPELL_SCHOOL; school++) {
            assertEquals(1.0f, player.threatMods.threatModifier(school), 0.001f);
        }
    }

    @Test
    void applyWhenDeadOrAmountZeroOrMaskZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, SALVATION);
        assertEquals(1.0f, dead.threatMods.threatModifier(0), 0.001f);

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999010, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_THREAT,
                0, 0, 0, 0, 0f, 127));
        assertEquals(1.0f, player.threatMods.threatModifier(0), 0.001f);
        eng.apply(player, player, new SpellInfo(
                999011, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_THREAT,
                0, 0, -30, -30, 0f, 0));
        assertEquals(1.0f, player.threatMods.threatModifier(0), 0.001f);
        new AuraEngine().apply(null, SALVATION);
        new AuraEngine().unapply(null, SALVATION);
    }
}
