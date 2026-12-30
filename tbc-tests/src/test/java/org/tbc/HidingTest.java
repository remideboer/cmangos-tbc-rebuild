package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-152: Stealth, Vanish and Feign Death as an enemy sees them. */
class HidingTest extends NpcScriptFixture {
    private static final int STEALTH = 99_521;
    private static final int VANISH = 99_522;
    private static final int FEIGN = 99_523;
    private static final int INVISIBLE = 99_524;

    @BeforeEach
    void spells() {
        p.level = 20;
        spell(STEALTH, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 100);
        world.spells.rules.put(STEALTH, new SpellRules.Row(8, 0, 0, 1f, 0f, 20, 39));
        spell(VANISH, SpellEngine.EFFECT_SANCTUARY, 0, 0);
        spell(FEIGN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FEIGN_DEATH, 0);
        spell(INVISIBLE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 0);
        p.spells.addAll(java.util.List.of(STEALTH, VANISH, FEIGN, INVISIBLE));
    }

    /** Level 20 against rank 2 of Stealth: 30 + 19 x 5 - 100 = 25 points, or 7.5 yards. */
    @Test
    void anEnemyFindsAStealthedPlayerOnlyCloseByAndInFront() {
        cast(STEALTH);
        Creature far = guard(9f);
        run(1_000);
        assertFalse(far.inCombat, "9 yards is too far to see a rogue");

        map.remove(far);
        Creature behind = guard(4f);
        behind.o = 0f;
        run(1_000);
        assertFalse(behind.inCombat, "it looks the other way");

        map.remove(behind);
        Creature near = guard(6f);
        run(1_000);
        assertTrue(near.inCombat, "6 yards in front of it is too close");
    }

    @Test
    void withoutStealthTheSameEnemyAttacks() {
        Creature foe = guard(9f);
        run(1_000);
        assertTrue(foe.inCombat);
    }

    /** Five points per level above the level of the rank, until its highest level. */
    @Test
    void stealthGrowsWithTheLevelAndLeavesNothingBehind() {
        p.level = 30;
        cast(STEALTH);
        assertEquals(150, p.concealment.stealthStrength(0));
        AuraRemoval.cancel(p, STEALTH);
        AuraRemoval.unapply(world.spells, p, STEALTH);
        assertEquals(0, p.concealment.stealthStrength(0));
        p.level = 60;
        p.cooldowns.clearIf(id -> true);
        cast(STEALTH);
        assertEquals(195, p.concealment.stealthStrength(0));
    }

    @Test
    void vanishSendsTheEnemyHome() {
        Creature foe = fight();
        spell(STEALTH, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 300);   // with the one of Vanish
        cast(STEALTH);
        client.clear();
        cast(VANISH);
        assertFalse(foe.inCombat && foe.victim == p.guid);
        assertEquals(0f, foe.threatManager.threatOf(p));
        assertFalse(p.inCombat);
        int hp = p.health();
        run(3_000);
        assertEquals(hp, p.health(), "nobody hits the rogue any more");
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT,
                "the client shows the end of the fight");
    }

    @Test
    void feignDeathSendsTheEnemyHomeAndKeepsOthersAway() {
        Creature foe = fight();
        world.spells.rules.put(FEIGN, new SpellRules.Row(9, 0, 0, 1f, 0f, 0, 0));
        for (int i = 0; i < 50 && p.inCombat; i++) {
            AuraRemoval.cancel(p, FEIGN);
            AuraRemoval.unapply(world.spells, p, FEIGN);
            p.cooldowns.clearIf(id -> true);
            cast(FEIGN);
        }
        assertFalse(p.inCombat, "resisted 50 times in a row");
        assertEquals(0f, foe.threatManager.threatOf(p));
        Creature other = guard(5f);
        run(1_000);
        assertFalse(other.inCombat);
    }

    @Test
    void nobodyAttacksAnInvisiblePlayer() {
        cast(INVISIBLE);
        Creature foe = guard(3f);
        run(1_000);
        assertFalse(foe.inCombat);
    }

    private Creature fight() {
        Creature foe = guard(3f);
        world.engage(foe, p);
        run(500);
        assertTrue(foe.inCombat && p.inCombat);
        return foe;
    }

    private Creature guard(float away) {
        Creature c = npc(MONSTER, away);
        c.level = 20;
        return c;
    }

    private void cast(int spell) {
        client.castSpell(world, spell, 1, p.guid);
    }
}
