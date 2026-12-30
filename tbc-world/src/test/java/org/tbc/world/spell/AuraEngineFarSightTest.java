package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-201 — SPELL_AURA_FAR_SIGHT (76).
 * CMaNGOS HandleFarSight → same Camera::SetView/ResetView as BIND_SIGHT.
 */
class AuraEngineFarSightTest {
    private static final SpellInfo FAR_SIGHT = new SpellInfo(
            6197, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_FAR_SIGHT, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenFarSightShouldSetCasterFarsightAndCameraToTarget() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_FAR_SIGHT));
        Player caster = new Player();
        caster.guid = 10L;
        Creature target = new Creature();
        target.guid = 777L;

        eng.apply(caster, target, FAR_SIGHT);

        assertTrue(target.hasAura(6197));
        assertEquals(777L, caster.charms.farSightGuid());
        assertEquals(777L, caster.charms.cameraViewGuid());
        assertEquals(777L, caster.getGuid(UpdateFields.PLAYER_FARSIGHT));
    }

    @Test
    void unapplyWhenFarSightShouldResetCasterFarsightAndCamera() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 10L;
        Creature target = new Creature();
        target.guid = 777L;
        eng.apply(caster, target, FAR_SIGHT);

        eng.auras().unapply(caster, target, FAR_SIGHT);

        assertEquals(0L, caster.charms.farSightGuid());
        assertEquals(0L, caster.charms.cameraViewGuid());
    }

    @Test
    void applyWhenNonPlayerCasterOrMissingShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature caster = new Creature();
        Creature target = new Creature();
        target.guid = 2L;
        eng.apply(caster, target, FAR_SIGHT);
        Player p = new Player();
        eng.auras().apply(null, FAR_SIGHT);
        eng.auras().unapply(null, FAR_SIGHT);
        assertEquals(0L, p.charms.farSightGuid());
    }
}
