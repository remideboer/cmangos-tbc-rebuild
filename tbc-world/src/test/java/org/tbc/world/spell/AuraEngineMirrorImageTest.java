package org.tbc.world.spell;

import org.tbc.world.companion.CompanionAppearance;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-330 — SPELL_AURA_MIRROR_IMAGE (247).
 * CMaNGOS HandleAuraMirrorImage → copy caster BYTES_0, UNIT_FLAG2_CLONED, display.
 */
class AuraEngineMirrorImageTest {
    private static final SpellEngine.SpellInfo MIRROR = new SpellEngine.SpellInfo(
            999247, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MIRROR_IMAGE,
            0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenMirrorImageShouldCloneCasterOnCreature() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MIRROR_IMAGE));
        Player caster = new Player();
        caster.guid = 0x100L;
        caster.race = 1;
        caster.clazz = 1;
        caster.gender = 0;
        caster.powerType = 1;
        caster.setInt(UpdateFields.UNIT_FIELD_BYTES_0,
                (caster.race) | (caster.clazz << 8) | (caster.gender << 16) | (caster.powerType << 24));
        caster.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        caster.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, 49);
        Creature clone = new Creature();
        clone.applyTemplate(6, "Kobold", 169, 7, 40, 1);
        clone.unitClass = 1;
        eng.apply(caster, clone, MIRROR);
        assertTrue(clone.hasAura(999247));
        assertEquals(caster.getInt(UpdateFields.UNIT_FIELD_BYTES_0),
                clone.getInt(UpdateFields.UNIT_FIELD_BYTES_0));
        assertEquals(Unit.UNIT_FLAG2_CLONED,
                clone.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_CLONED);
        assertEquals(CompanionAppearance.UNIT_FLAG2_CLONED, Unit.UNIT_FLAG2_CLONED);
        assertEquals(49, clone.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(0x100L, clone.mirrorImageCasterGuid);
    }

    @Test
    void unapplyWhenMirrorImageShouldRestoreCreatureAppearance() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 0x100L;
        caster.setInt(UpdateFields.UNIT_FIELD_BYTES_0, 0x01000101);
        caster.setInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, 49);
        Creature clone = new Creature();
        clone.applyTemplate(6, "Kobold", 169, 7, 40, 1);
        clone.unitClass = 1;
        eng.apply(caster, clone, MIRROR);
        eng.auras().unapply(clone, MIRROR);
        assertEquals(0, clone.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_CLONED);
        assertEquals(169, clone.getInt(UpdateFields.UNIT_FIELD_DISPLAYID));
        assertEquals(1 << 8, clone.getInt(UpdateFields.UNIT_FIELD_BYTES_0));
        assertEquals(0L, clone.mirrorImageCasterGuid);
    }

    @Test
    void applyWhenPlayerOrNullCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, MIRROR);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_CLONED);
        Creature clone = new Creature();
        clone.applyTemplate(6, "Kobold", 169, 7, 40, 1);
        eng.apply(null, clone, MIRROR);
        assertEquals(0, clone.getInt(UpdateFields.UNIT_FIELD_FLAGS_2) & Unit.UNIT_FLAG2_CLONED);
        new AuraEngine().apply(null, MIRROR);
        new AuraEngine().unapply(null, MIRROR);
    }
}
