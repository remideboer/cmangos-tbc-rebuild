package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-316 — SPELL_AURA_ARENA_PREPARATION (215).
 * CMaNGOS HandleArenaPreparation → UNIT_FLAG_PREPARATION; max HP/mana/energy; rage 0 on unapply.
 */
class AuraEngineArenaPreparationTest {
    private static final SpellEngine.SpellInfo PREP = new SpellEngine.SpellInfo(
            999215, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_ARENA_PREPARATION, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenArenaPreparationShouldSetFlagAndMaxPowers() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_ARENA_PREPARATION));
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        player.setInt(UpdateFields.UNIT_FIELD_HEALTH, 50);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 300);
        player.setInt(UpdateFields.UNIT_FIELD_POWER1, 10);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER4, 100);
        player.setInt(UpdateFields.UNIT_FIELD_POWER4, 20);
        eng.apply(player, player, PREP);
        assertTrue(player.hasAura(999215));
        assertEquals(Unit.UNIT_FLAG_PREPARATION,
                player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PREPARATION);
        assertEquals(200, player.getInt(UpdateFields.UNIT_FIELD_HEALTH));
        assertEquals(300, player.getInt(UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(100, player.getInt(UpdateFields.UNIT_FIELD_POWER4));
    }

    @Test
    void unapplyWhenArenaPreparationShouldClearFlagAndZeroRage() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 200);
        player.setInt(UpdateFields.UNIT_FIELD_HEALTH, 200);
        player.setInt(UpdateFields.UNIT_FIELD_POWER2, 500);
        eng.apply(player, player, PREP);
        eng.auras().unapply(player, PREP);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PREPARATION);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_POWER2));
    }

    @Test
    void applyWhenTargetMissingShouldNoOp() {
        new AuraEngine().apply(null, PREP);
        new AuraEngine().unapply(null, PREP);
    }
}
