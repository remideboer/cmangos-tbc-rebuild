package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-296 — SPELL_AURA_MOD_FACTION_REPUTATION_GAIN (190).
 * CMaNGOS HandleNoImmediateEffect; CalculateReputationGain GetTotalAuraModifierByMiscValue.
 */
class AuraEngineModFactionReputationGainTest {
    private static final int FACTION_STORMWIND = 72;

    private static final SpellInfo FACTION_REP = new SpellInfo(
            999190, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_FACTION_REPUTATION_GAIN, 0, 0, 25, 25, 0f, FACTION_STORMWIND);

    @Test
    void applyAuraWhenFactionReputationGainShouldRaiseBonusForFaction() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_FACTION_REPUTATION_GAIN));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FACTION_REP);
        assertTrue(player.hasAura(999190));
        assertEquals(25, player.reputationGains.factionReputationGainBonus(FACTION_STORMWIND));
        assertEquals(0, player.reputationGains.factionReputationGainBonus(21));
    }

    @Test
    void unapplyWhenFactionReputationGainShouldClearBonus() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FACTION_REP);
        eng.auras().unapply(player, FACTION_REP);
        assertEquals(0, player.reputationGains.factionReputationGainBonus(FACTION_STORMWIND));
    }

    @Test
    void applyWhenDeadOrZeroOrFactionZeroOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FACTION_REP);
        assertEquals(0, dead.reputationGains.factionReputationGainBonus(FACTION_STORMWIND));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellInfo(
                999299, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FACTION_REPUTATION_GAIN,
                0, 0, 0, 0, 0f, FACTION_STORMWIND));
        eng.apply(player, player, new SpellInfo(
                999300, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FACTION_REPUTATION_GAIN,
                0, 0, 25, 25, 0f, 0));
        assertEquals(0, player.reputationGains.factionReputationGainBonus(FACTION_STORMWIND));
        new AuraEngine().apply(null, FACTION_REP);
        new AuraEngine().unapply(null, FACTION_REP);
    }
}
