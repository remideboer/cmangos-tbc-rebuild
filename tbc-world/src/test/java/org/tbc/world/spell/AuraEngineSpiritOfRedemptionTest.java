package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-283 — SPELL_AURA_SPIRIT_OF_REDEMPTION (176).
 * CMaNGOS HandleSpiritOfRedemption — damage immune on apply; die at aura end.
 */
class AuraEngineSpiritOfRedemptionTest {
    private static final SpellEngine.SpellInfo SOR = new SpellEngine.SpellInfo(
            999176, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_SPIRIT_OF_REDEMPTION, 0, 0, 0, 0, 0f);

    @Test
    void applyAuraWhenSpiritOfRedemptionShouldSetFlagAndDamageImmune() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_SPIRIT_OF_REDEMPTION));
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        player.setPower(50);
        eng.apply(player, player, SOR);
        assertTrue(player.hasAura(999176));
        assertTrue(player.hasSpiritOfRedemption());
        assertTrue(player.isImmuneToDamage(255));
        assertEquals(200, player.power());
    }

    @Test
    void unapplyWhenSpiritOfRedemptionShouldClearAndDie() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        player.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 200);
        eng.apply(player, player, SOR);
        eng.auras().unapply(player, SOR);
        assertFalse(player.hasSpiritOfRedemption());
        assertFalse(player.isImmuneToDamage(255));
        assertEquals(0, player.health());
    }

    @Test
    void applyWhenNonPlayerOrAlreadyDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, SOR);
        assertFalse(dead.hasSpiritOfRedemption());

        Creature mob = new Creature();
        mob.setHealth(100);
        eng.apply(mob, mob, SOR);
        assertFalse(mob.hasSpiritOfRedemption());
        new AuraEngine().apply(null, SOR);
        new AuraEngine().unapply(null, SOR);
    }
}
