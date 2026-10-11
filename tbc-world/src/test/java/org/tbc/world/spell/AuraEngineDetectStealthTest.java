package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-341 — SPELL_AURA_DETECT_STEALTH (228). Shadow Sight.
 * CMaNGOS isVisibleForOrDetect: HasAuraType(DETECT_STEALTH) → stealthed target visible.
 */
class AuraEngineDetectStealthTest {
    private static final SpellEngine.SpellInfo SHADOW_SIGHT = new SpellEngine.SpellInfo(
            999228, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DETECT_STEALTH,
            0, 0, 1, 1, 0f, 0);

    @Test
    void applyAuraWhenDetectStealthShouldRevealStealthedTarget() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DETECT_STEALTH));
        Player observer = new Player();
        observer.guid = 1;
        Player stealthed = new Player();
        stealthed.guid = 2;
        stealthed.setVisibility(Unit.Visibility.GROUP_STEALTH);

        assertFalse(stealthed.isVisibleTo(observer));
        eng.apply(observer, observer, SHADOW_SIGHT);
        assertTrue(observer.hasAura(999228));
        assertTrue(observer.hasDetectStealth());
        assertTrue(stealthed.isVisibleTo(observer));
    }

    @Test
    void unapplyWhenDetectStealthShouldHideStealthedAgain() {
        SpellEngine eng = new SpellEngine();
        Player observer = new Player();
        observer.guid = 1;
        Player stealthed = new Player();
        stealthed.guid = 2;
        stealthed.setVisibility(Unit.Visibility.GROUP_STEALTH);
        eng.apply(observer, observer, SHADOW_SIGHT);
        eng.auras().unapply(observer, SHADOW_SIGHT);
        assertFalse(observer.hasDetectStealth());
        assertFalse(stealthed.isVisibleTo(observer));
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, SHADOW_SIGHT);
        new AuraEngine().unapply(null, SHADOW_SIGHT);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                999229, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DETECT_STEALTH,
                0, 0, 0, 0, 0f, 0));
        assertFalse(player.hasDetectStealth());
    }
}
