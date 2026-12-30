package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-200 — SPELL_AURA_BIND_SIGHT (1).
 * CMaNGOS HandleBindSight → player caster Camera::SetView(target) / ResetView
 * (updates PLAYER_FARSIGHT when update_far_sight_field defaults true).
 */
class AuraEngineBindSightTest {
    private static final SpellInfo BIND_SIGHT = new SpellInfo(
            2585, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_BIND_SIGHT, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenBindSightShouldSetCasterFarsightAndCameraToTarget() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_BIND_SIGHT));
        Player caster = new Player();
        caster.guid = 10L;
        Creature target = new Creature();
        target.guid = 888L;

        eng.apply(caster, target, BIND_SIGHT);

        assertTrue(target.hasAura(2585));
        assertEquals(888L, caster.charms.farSightGuid());
        assertEquals(888L, caster.charms.cameraViewGuid());
        assertEquals(888L, caster.getGuid(UpdateFields.PLAYER_FARSIGHT));
    }

    @Test
    void unapplyWhenBindSightShouldResetCasterFarsightAndCamera() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 10L;
        Creature target = new Creature();
        target.guid = 888L;
        eng.apply(caster, target, BIND_SIGHT);

        eng.auras().unapply(caster, target, BIND_SIGHT);

        assertEquals(0L, caster.charms.farSightGuid());
        assertEquals(0L, caster.charms.cameraViewGuid());
        assertEquals(0L, caster.getGuid(UpdateFields.PLAYER_FARSIGHT));
    }

    @Test
    void applyWhenNonPlayerCasterOrMissingShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature caster = new Creature();
        caster.guid = 1L;
        Creature target = new Creature();
        target.guid = 2L;
        eng.apply(caster, target, BIND_SIGHT);
        Player p = new Player();
        eng.auras().apply(null, BIND_SIGHT);
        eng.auras().unapply(null, BIND_SIGHT);
        assertEquals(0L, p.charms.farSightGuid());
        assertEquals(0L, p.charms.cameraViewGuid());
    }
}
