package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.ReputationMgr;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-261 — SPELL_AURA_FORCE_REACTION (139).
 * CMaNGOS HandleForceReaction → ReputationMgr::ApplyForceReaction.
 */
class AuraEngineForceReactionTest {
    /** SharedDefines REP_FRIENDLY = 4. */
    private static final int REP_FRIENDLY = 4;

    private static final SpellEngine.SpellInfo FORCE_SW = new SpellEngine.SpellInfo(
            999282, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_FORCE_REACTION, 0, 0, REP_FRIENDLY, REP_FRIENDLY, 0f,
            ReputationMgr.FACTION_STORMWIND);

    @Test
    void applyAuraWhenForceReactionShouldStoreForcedRank() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_FORCE_REACTION));
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FORCE_SW);
        assertTrue(player.hasAura(999282));
        assertEquals(REP_FRIENDLY, player.reputations.forcedReactionRank(ReputationMgr.FACTION_STORMWIND));
    }

    @Test
    void unapplyWhenForceReactionShouldClearForcedRank() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, FORCE_SW);
        eng.auras().unapply(player, FORCE_SW);
        assertEquals(-1, player.reputations.forcedReactionRank(ReputationMgr.FACTION_STORMWIND));
    }

    @Test
    void applyWhenDeadOrNonPlayerOrMiscZeroShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.setHealth(0);
        eng.apply(dead, dead, FORCE_SW);
        assertEquals(-1, dead.reputations.forcedReactionRank(ReputationMgr.FACTION_STORMWIND));

        Player player = new Player();
        player.setHealth(100);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999283, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FORCE_REACTION,
                0, 0, REP_FRIENDLY, REP_FRIENDLY, 0f, 0));
        assertEquals(-1, player.reputations.forcedReactionRank(ReputationMgr.FACTION_STORMWIND));
        new AuraEngine().apply(null, FORCE_SW);
        new AuraEngine().unapply(null, FORCE_SW);
    }
}
