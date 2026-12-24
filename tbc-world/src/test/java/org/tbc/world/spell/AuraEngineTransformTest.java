package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-223 — SPELL_AURA_TRANSFORM (56).
 * CMaNGOS HandleAuraTransform: SetDisplayId(amount); unapply → RestoreDisplayId (native).
 */
class AuraEngineTransformTest {
    /** Polymorph-style: amount is resolved display id (sheep 856); misc = creature entry. */
    private static final SpellEngine.SpellInfo SHEEP = new SpellEngine.SpellInfo(
            118, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_TRANSFORM, 0, 0, 856, 856, 0f, 1280);

    @Test
    void applyAuraWhenTransformShouldSetDisplayId() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_TRANSFORM));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        player.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, 49);

        eng.apply(player, player, SHEEP);

        assertTrue(player.hasAura(118));
        assertEquals(856, player.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
    }

    /** Polymorph in spell_template: points say nothing, EffectMiscValue is the creature. */
    @Test
    void applyWhenTheCreatureIsKnownShouldShowItsModel() {
        SpellEngine eng = new SpellEngine();
        eng.auras().displays(entry -> entry == 16_372 ? 856 : 0);
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        eng.apply(player, player, new SpellEngine.SpellInfo(118, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_TRANSFORM, 0, 0, 1, 1, 0f, 16_372));
        assertEquals(856, player.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
    }

    @Test
    void unapplyWhenTransformShouldRestoreNativeDisplayId() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        player.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, 49);
        eng.apply(player, player, SHEEP);
        eng.auras().unapply(player, SHEEP);
        assertEquals(49, player.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
    }

    @Test
    void applyWhenZeroDisplayShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        player.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, 49);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                119, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_TRANSFORM,
                0, 0, 0, 0, 0f, 1280));
        assertEquals(49, player.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        new AuraEngine().apply(null, SHEEP);
        new AuraEngine().unapply(null, SHEEP);
    }
}
