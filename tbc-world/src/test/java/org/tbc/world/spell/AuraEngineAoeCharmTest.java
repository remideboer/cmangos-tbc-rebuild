package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-284 — SPELL_AURA_AOE_CHARM (177).
 * CMaNGOS HandleAoECharm — TakeCharmOf / Uncharm; not self.
 */
class AuraEngineAoeCharmTest {
    private static final int RADIUS = 15;
    private static final SpellEngine.SpellInfo AOE_CHARM = new SpellEngine.SpellInfo(
            999177, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_AOE_CHARM, 0, 0, 0, 0, 0f, RADIUS);

    @Test
    void applyAuraWhenAoeCharmOnOtherShouldSetCharmFlag() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_AOE_CHARM));
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature target = new Creature();
        target.guid = 2L;
        target.setHealth(100);
        eng.apply(caster, target, AOE_CHARM);
        assertTrue(target.hasAura(999177));
        assertTrue(target.hasAoeCharm());
        assertEquals(1L, target.aoeCharmCasterGuid());
        assertEquals(RADIUS, target.aoeCharmRadius());
    }

    @Test
    void unapplyWhenAoeCharmShouldClearCharmFlag() {
        SpellEngine eng = new SpellEngine();
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        Creature target = new Creature();
        target.guid = 2L;
        target.setHealth(100);
        eng.apply(caster, target, AOE_CHARM);
        eng.auras().unapply(target, AOE_CHARM);
        assertFalse(target.hasAoeCharm());
        assertEquals(0L, target.aoeCharmCasterGuid());
    }

    @Test
    void applyWhenSelfOrMissingCasterOrDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player self = new Player();
        self.guid = 1L;
        self.setHealth(100);
        eng.apply(self, self, AOE_CHARM);
        assertFalse(self.hasAoeCharm());

        Creature target = new Creature();
        target.guid = 2L;
        target.setHealth(100);
        eng.auras().apply(null, target, AOE_CHARM);
        assertFalse(target.hasAoeCharm());

        Creature dead = new Creature();
        dead.guid = 3L;
        dead.setHealth(0);
        Player caster = new Player();
        caster.guid = 1L;
        caster.setHealth(100);
        eng.apply(caster, dead, AOE_CHARM);
        assertFalse(dead.hasAoeCharm());
        new AuraEngine().apply(null, AOE_CHARM);
        new AuraEngine().unapply(null, AOE_CHARM);
    }
}
