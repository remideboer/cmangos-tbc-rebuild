package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-346 — SPELL_AURA_PERIODIC_DUMMY (226).
 * CMaNGOS PeriodicDummyTick Haunting Spirits 7057: roll_chance_i(33) CastSpell(amount).
 */
class AuraEnginePeriodicDummyTest {
    /** CMaNGOS Spell.dbc / PeriodicDummyTick case. */
    private static final int HAUNTING_SPIRITS = 7057;
    private static final int TRIGGER_HEAL = 900_346;

    private static SpellEngine engine(DoubleSupplier roll) {
        SpellEngine eng = new SpellEngine(roll);
        eng.catalog.putTemplate(HAUNTING_SPIRITS, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_DUMMY,
                0, 0, TRIGGER_HEAL, TRIGGER_HEAL, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        eng.catalog.putTemplate(TRIGGER_HEAL, SpellEngine.EFFECT_HEAL, 0,
                0, 0, 20, 20, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        return eng;
    }

    @Test
    void applyAuraWhenPeriodicDummyShouldBeCataloged() {
        SpellEngine eng = engine(() -> 0.0);
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_PERIODIC_DUMMY));
        Player player = new Player();
        eng.apply(player, player, eng.catalog.info(HAUNTING_SPIRITS));
        assertTrue(player.hasAura(HAUNTING_SPIRITS));
    }

    @Test
    void tickPeriodicWhenHauntingSpiritsRollHitsShouldCastAmountSpell() {
        // 0.0 * 100 < 33 → CastSpell(amount)
        SpellEngine eng = engine(() -> 0.0);
        Player target = new Player();
        target.guid = 1L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(40);
        PeriodicAuraTicks.tick(eng, target, target, eng.catalog.info(HAUNTING_SPIRITS), (op, payload) -> { });
        assertEquals(60, target.health());
    }

    @Test
    void tickPeriodicWhenHauntingSpiritsRollMissesShouldNoOp() {
        // 0.50 * 100 >= 33 → no cast
        SpellEngine eng = engine(() -> 0.50);
        Player target = new Player();
        target.guid = 1L;
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        target.setHealth(40);
        PeriodicAuraTicks.tick(eng, target, target, eng.catalog.info(HAUNTING_SPIRITS), (op, payload) -> { });
        assertEquals(40, target.health());
    }

    @Test
    void tickPeriodicWhenUnknownPeriodicDummyShouldNoOp() {
        SpellEngine eng = new SpellEngine(() -> 0.0);
        eng.catalog.putTemplate(900_347, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_PERIODIC_DUMMY,
                0, 0, 10, 10, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        Player target = new Player();
        target.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        target.setHealth(40);
        PeriodicAuraTicks.tick(eng, target, target, eng.catalog.info(900_347), (op, payload) -> { });
        assertEquals(40, target.health());
    }
}
