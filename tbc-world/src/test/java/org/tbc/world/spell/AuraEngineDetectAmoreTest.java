package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-279 — SPELL_AURA_DETECT_AMORE (170).
 * CMaNGOS HandleDetectAmore → ApplyModByteFlag(PLAYER_FIELD_BYTES2, 1, convertEnumToFlag(misc)).
 */
class AuraEngineDetectAmoreTest {
    /** Detect Amore misc type 1 → flag 1<<(1-1). */
    private static final int AMORE_TYPE = 1;

    private static final SpellEngine.SpellInfo DETECT = new SpellEngine.SpellInfo(
            999324, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_DETECT_AMORE, 0, 0, 1, 1, 0f, AMORE_TYPE);

    @Test
    void applyAuraWhenDetectAmoreShouldSetBytes2Flag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_DETECT_AMORE));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DETECT);
        assertTrue(player.hasAura(999324));
        assertTrue(player.hasDetectAmoreByte(AMORE_TYPE));
    }

    @Test
    void unapplyWhenDetectAmoreShouldClearBytes2Flag() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DETECT);
        eng.auras().unapply(player, DETECT);
        assertFalse(player.hasDetectAmoreByte(AMORE_TYPE));
    }

    @Test
    void applyWhenDeadOrNonPlayerOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, DETECT);
        assertFalse(dead.hasDetectAmoreByte(AMORE_TYPE));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999325, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DETECT_AMORE,
                0, 0, 1, 1, 0f, 0));
        assertFalse(player.hasDetectAmoreByte(AMORE_TYPE));
        new AuraEngine().apply(null, DETECT);
        new AuraEngine().unapply(null, DETECT);
    }
}
