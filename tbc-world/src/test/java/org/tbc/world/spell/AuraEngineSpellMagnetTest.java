package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-239 — SPELL_AURA_SPELL_MAGNET (96).
 * CMaNGOS SelectMagnetTarget: magic school damage redirects to magnet caster.
 */
class AuraEngineSpellMagnetTest {
    private static final SpellEngine.SpellInfo MAGNET = new SpellEngine.SpellInfo(
            999198, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SPELL_MAGNET, 0, 0, 0, 0, 0f);
    private static final SpellEngine.SpellInfo FIREBALL = new SpellEngine.SpellInfo(
            SpellEngine.FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 30, 10, 10, 30f);

    @Test
    void applyAuraWhenSpellMagnetShouldRegisterMagnetCaster() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SPELL_MAGNET));
        Creature totem = new Creature();
        totem.guid = 10L;
        totem.setHealth(50);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setHealth(100);
        eng.apply(totem, ally, MAGNET);
        assertTrue(ally.hasAura(999198));
        assertTrue(ally.hasSpellMagnet());
    }

    @Test
    void applyWhenMagicDamageShouldRedirectToMagnetCaster() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Creature totem = new Creature();
        totem.guid = 10L;
        totem.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        totem.setHealth(200);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        ally.setHealth(200);
        eng.apply(totem, ally, MAGNET);

        Player mage = new Player();
        mage.guid = 1L;
        mage.setHealth(100);
        eng.apply(mage, ally, FIREBALL);

        assertEquals(200, ally.health());
        assertEquals(190, totem.health());
        assertFalse(ally.hasSpellMagnet());
    }

    @Test
    void applyWhenSchoolZeroShouldNotRedirectMagnet() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Creature totem = new Creature();
        totem.guid = 10L;
        totem.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        totem.setHealth(200);
        Player ally = new Player();
        ally.guid = 2L;
        ally.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        ally.setHealth(200);
        eng.apply(totem, ally, MAGNET);
        SpellEngine.SpellInfo physical = new SpellEngine.SpellInfo(
                2098, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0, 35, 10, 10, 5f);
        eng.apply(new Player(), ally, physical);
        assertEquals(190, ally.health());
        assertEquals(200, totem.health());
        assertTrue(ally.hasSpellMagnet());
    }

    @Test
    void unapplyWhenSpellMagnetShouldClearRedirect() {
        SpellEngine eng = new SpellEngine();
        Creature totem = new Creature();
        totem.setHealth(50);
        Player ally = new Player();
        ally.setHealth(100);
        eng.apply(totem, ally, MAGNET);
        eng.auras().unapply(ally, MAGNET);
        assertFalse(ally.hasSpellMagnet());
    }

    @Test
    void applyWhenDeadTargetOrNullCasterShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Creature totem = new Creature();
        totem.setHealth(50);
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(totem, dead, MAGNET);
        assertFalse(dead.hasSpellMagnet());
        new AuraEngine().apply(null, MAGNET);
        new AuraEngine().unapply(null, MAGNET);
    }
}
