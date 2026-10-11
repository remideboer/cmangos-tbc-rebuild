package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-327 — SPELL_AURA_FORCE_MOVE_FORWARD (241).
 * CMaNGOS HandleForceMoveForward → UNIT_FLAG2_FORCE_MOVE on UNIT_FIELD_FLAGS_2.
 */
class AuraEngineForceMoveForwardTest {
    private static final SpellEngine.SpellInfo FORCE_FWD = new SpellEngine.SpellInfo(
            999241, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FORCE_MOVE_FORWARD,
            0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenForceMoveForwardShouldSetFlag2() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_FORCE_MOVE_FORWARD));
        Player player = new Player();
        eng.apply(player, player, FORCE_FWD);
        assertTrue(player.hasAura(999241));
        assertEquals(Unit.UNIT_FLAG2_FORCE_MOVE,
                player.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_FORCE_MOVE);
    }

    @Test
    void unapplyWhenForceMoveForwardShouldClearFlag2() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, FORCE_FWD);
        eng.auras().unapply(player, FORCE_FWD);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_FORCE_MOVE);
    }

    @Test
    void applyWhenCreatureShouldSetFlag2() {
        SpellEngine eng = new SpellEngine();
        Creature mob = new Creature();
        eng.apply(new Player(), mob, FORCE_FWD);
        assertEquals(Unit.UNIT_FLAG2_FORCE_MOVE,
                mob.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_FORCE_MOVE);
    }

    @Test
    void applyWhenTargetMissingShouldNoOp() {
        new AuraEngine().apply(null, FORCE_FWD);
        new AuraEngine().unapply(null, FORCE_FWD);
    }
}
