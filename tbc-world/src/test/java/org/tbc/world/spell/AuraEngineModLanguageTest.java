package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-229 — SPELL_AURA_MOD_LANGUAGE (75).
 * CMaNGOS HandleNoImmediateEffect; HandleMessagechatOpcode overwrites lang with miscvalue.
 */
class AuraEngineModLanguageTest {
    /** Demon language misc 8 (SharedDefines LANG_DEMONIC). */
    private static final SpellEngine.SpellInfo DEMONIC = new SpellEngine.SpellInfo(
            999177, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_LANGUAGE, 0, 0, 0, 0, 0f, 8);

    @Test
    void applyAuraWhenModLanguageShouldStoreOverride() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_LANGUAGE));
        Player player = new Player();
        player.setHealth(100);

        eng.apply(player, player, DEMONIC);

        assertTrue(player.hasAura(999177));
        assertEquals(8, player.modLanguage());
        assertTrue(player.hasModLanguage());
    }

    @Test
    void unapplyWhenModLanguageShouldClearOverride() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, DEMONIC);
        eng.auras().unapply(player, DEMONIC);
        assertEquals(0, player.modLanguage());
    }

    @Test
    void applyWhenUniversalMiscZeroShouldStillOverride() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999178, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_LANGUAGE,
                0, 0, 0, 0, 0f, 0));
        // LANG_UNIVERSAL 0 — aura present, override active (CMaNGOS uses miscvalue as-is).
        assertEquals(0, player.modLanguage());
        assertTrue(player.hasModLanguage());
    }

    @Test
    void applyWhenDeadShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, DEMONIC);
        assertEquals(0, dead.modLanguage());
        assertTrue(!dead.hasModLanguage());
        new AuraEngine().apply(null, DEMONIC);
        new AuraEngine().unapply(null, DEMONIC);
    }
}
