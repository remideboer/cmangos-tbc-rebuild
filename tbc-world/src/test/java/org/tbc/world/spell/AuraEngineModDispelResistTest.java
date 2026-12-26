package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-345 — SPELL_AURA_MOD_DISPEL_RESIST (235).
 * CMaNGOS ProcessDispelList: miss_chance += buff caster GetTotalAuraModifier(235).
 */
class AuraEngineModDispelResistTest {
    private static final SpellEngine.SpellInfo DISPEL = new SpellEngine.SpellInfo(
                527, SpellEngine.EFFECT_DISPEL, 0, 0, 0, 1, 1, 30f);
    private static final int RESIST_SPELL = 900_235;
    private static final SpellEngine.SpellInfo RESIST_100 = new SpellEngine.SpellInfo(
            RESIST_SPELL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DISPEL_RESIST,
            0, 0, 100, 100, 0f, 0);
    private static final SpellEngine.SpellInfo RESIST_40 = new SpellEngine.SpellInfo(
            900_236, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DISPEL_RESIST,
            0, 0, 40, 40, 0f, 0);

    @Test
    void applyAuraWhenModDispelResistShouldBeCatalogedAndTrackBonus() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_DISPEL_RESIST));
        Player player = new Player();
        player.guid = 1L;
        eng.apply(player, player, RESIST_100);
        assertEquals(100, player.dispelResistBonus());
        assertTrue(player.hasAura(RESIST_SPELL));
    }

    @Test
    void dispelWhenCasterResistAndRollHitsShouldKeepBuff() {
        // nextDouble 0.0 → 0 < 100 miss_chance → resist (fail dispel)
        SpellEngine eng = new SpellEngine(() -> 0.0);
        Player player = new Player();
        player.guid = 1L;
        eng.apply(player, player, RESIST_100);
        eng.apply(player, player, eng.info(SpellEngine.BATTLE_SHOUT));
        eng.apply(player, player, DISPEL);
        assertTrue(player.hasAura(SpellEngine.BATTLE_SHOUT));
        assertTrue(player.hasAura(RESIST_SPELL));
    }

    @Test
    void dispelWhenNoResistModShouldRemoveBuff() {
        SpellEngine eng = new SpellEngine(() -> 0.0);
        Player player = new Player();
        player.guid = 1L;
        eng.apply(player, player, eng.info(SpellEngine.BATTLE_SHOUT));
        eng.apply(player, player, DISPEL);
        assertFalse(player.hasAura(SpellEngine.BATTLE_SHOUT));
    }

    @Test
    void dispelWhenForeignCasterGuidShouldIgnoreTargetResist() {
        // Other caster offline/unresolved → miss_chance 0 (CMaNGOS null GetCaster)
        SpellEngine eng = new SpellEngine(() -> 0.0);
        Player player = new Player();
        player.guid = 1L;
        eng.apply(player, player, RESIST_100);
        eng.apply(player, player, eng.info(SpellEngine.BATTLE_SHOUT));
        player.auras.set(player.auras.size() - 1, new org.tbc.world.entity.Unit.Aura(
                SpellEngine.BATTLE_SHOUT, 120_000, 1, 0, 0, 0, 0, 99L));
        eng.apply(player, player, DISPEL);
        assertFalse(player.hasAura(SpellEngine.BATTLE_SHOUT));
    }

    @Test
    void dispelWhenRollMissesResistShouldRemoveBuff() {
        // 40% resist; roll 0.50 → 50 >= 40 → dispel succeeds
        SpellEngine eng = new SpellEngine(() -> 0.50);
        Player player = new Player();
        player.guid = 1L;
        eng.apply(player, player, RESIST_40);
        eng.apply(player, player, eng.info(SpellEngine.BATTLE_SHOUT));
        eng.apply(player, player, DISPEL);
        assertFalse(player.hasAura(SpellEngine.BATTLE_SHOUT));
    }

    @Test
    void unapplyWhenModDispelResistShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        eng.apply(player, player, RESIST_100);
        eng.auras().unapply(player, RESIST_100);
        assertEquals(0, player.dispelResistBonus());
    }

    @Test
    void applyWhenZeroOrNullShouldNoOp() {
        new AuraEngine().apply(null, RESIST_100);
        Player player = new Player();
        new AuraEngine().apply(player, new SpellEngine.SpellInfo(
                900_237, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DISPEL_RESIST,
                0, 0, 0, 0, 0f, 0));
        assertEquals(0, player.dispelResistBonus());
    }
}
