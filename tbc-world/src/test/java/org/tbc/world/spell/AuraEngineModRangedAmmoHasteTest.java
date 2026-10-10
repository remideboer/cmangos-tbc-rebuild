package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-262 — SPELL_AURA_MOD_RANGED_AMMO_HASTE (141).
 * CMaNGOS HandleRangedAmmoHaste — highest ammo mod → ApplyAttackTimePercentMod(RANGED).
 */
class AuraEngineModRangedAmmoHasteTest {
    private static final SpellEngine.SpellInfo AMMO_HASTE = new SpellEngine.SpellInfo(
            999284, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE, 0, 0, 15, 15, 0f);

    private static final SpellEngine.SpellInfo AMMO_HASTE_LOW = new SpellEngine.SpellInfo(
            999285, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE, 0, 0, 10, 10, 0f);

    @Test
    void applyAuraWhenRangedAmmoHasteShouldShortenRangedAttackTimeViaHighest() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE));
        Player player = new Player();
        player.setHealth(100);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
        eng.apply(player, player, AMMO_HASTE);
        assertTrue(player.hasAura(999284));
        assertEquals(15, player.highestAmmoMod());
        assertEquals(Math.round(2000 * 100.0f / 115.0f),
                player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void applyWhenLowerAmmoHasteShouldNotReplaceHigher() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AMMO_HASTE);
        int afterHigh = player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME);
        eng.apply(player, player, AMMO_HASTE_LOW);
        assertEquals(15, player.highestAmmoMod());
        assertEquals(afterHigh, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));
    }

    @Test
    void unapplyWhenRangedAmmoHasteShouldRestoreRangedAttackTime() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, AMMO_HASTE);
        eng.auras().unapply(player, AMMO_HASTE);
        assertEquals(0, player.highestAmmoMod());
        assertEquals(2000.0, player.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME), 1.0);
    }

    @Test
    void applyWhenDeadOrZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, AMMO_HASTE);
        assertEquals(0, dead.highestAmmoMod());
        assertEquals(2000, dead.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999286, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RANGED_AMMO_HASTE,
                0, 0, 0, 0, 0f));
        assertEquals(0, player.highestAmmoMod());
        new AuraEngine().apply(null, AMMO_HASTE);
        new AuraEngine().unapply(null, AMMO_HASTE);
    }
}
