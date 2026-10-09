package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-242 — SPELL_AURA_MOD_TOTAL_THREAT (103).
 * CMaNGOS HandleAuraModTotalThreat → HostileRefManager::threatTemporaryFade.
 */
class AuraEngineModTotalThreatTest {
    /** Blessing of Salvation–style −30 flat threat fade on player. */
    private static final SpellEngine.SpellInfo SALVATION = new SpellEngine.SpellInfo(
            1038, SpellEngine.EFFECT_APPLY_AURA,
            AuraEngine.SPELL_AURA_MOD_TOTAL_THREAT, 0, 0, -30, -30, 0f);

    @Test
    void applyAuraWhenModTotalThreatShouldBeCataloged() {
        SpellEngine eng = new SpellEngine();
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_MOD_TOTAL_THREAT));
        Player player = new Player();
        player.guid = 1L;
        player.setHealth(100);
        eng.apply(player, player, SALVATION);
        assertTrue(player.hasAura(1038));
    }

    @Test
    void applyWhenModTotalThreatShouldFadeThreatOnHostileCreatures() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.guid = 1L;
        player.setHealth(100);
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(player, 100f);
        assertEquals(100f, mob.threatManager.threatOf(player));

        eng.apply(player, player, SALVATION);

        assertEquals(70f, mob.threatManager.threatOf(player));
    }

    @Test
    void unapplyWhenModTotalThreatShouldRestoreThreat() {
        SpellEngine eng = new SpellEngine();
        Player player = new Player();
        player.guid = 1L;
        player.setHealth(100);
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(player, 100f);
        eng.apply(player, player, SALVATION);
        eng.auras().unapply(player, player, SALVATION);
        assertEquals(100f, mob.threatManager.threatOf(player));
    }

    @Test
    void applyWhenDeadPlayerOrNullCasterOrNonPlayerShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        Player dead = new Player();
        dead.guid = 1L;
        dead.setHealth(0);
        Creature mob = new Creature();
        mob.guid = 10L;
        mob.setHealth(100);
        mob.threatManager.add(dead, 50f);
        eng.apply(dead, dead, SALVATION);
        assertEquals(50f, mob.threatManager.threatOf(dead));

        Player player = new Player();
        player.guid = 2L;
        player.setHealth(100);
        mob.threatManager.add(player, 50f);
        eng.apply(null, player, SALVATION);
        assertEquals(50f, mob.threatManager.threatOf(player));

        Creature creatureTarget = new Creature();
        creatureTarget.guid = 11L;
        creatureTarget.setHealth(100);
        eng.apply(player, creatureTarget, SALVATION);
        assertEquals(50f, mob.threatManager.threatOf(player));
        new AuraEngine().apply(null, SALVATION);
        new AuraEngine().unapply(null, SALVATION);
    }
}
