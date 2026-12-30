package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-450 to 452: what a blow is worth against one victim: a mark, a kind of creature, a totem that protects. */
class VersusTest extends NpcScriptFixture {
    private static final int UNDEAD = 6;
    private static final int UNDEAD_MASK = 1 << UNDEAD - 1;
    private static final int MARK = 14325;
    private static final int HUNTER = 9;
    private static final int SEED = 70_930;

    private Creature foe;

    @BeforeEach
    void foe() {
        foe = npc(MONSTER, 3);
        foe.creatureType = UNDEAD;
        foe.level = p.level;
    }

    /** TP-SL34-450 */
    @Test
    void theMarkHelpsShotsAndGrowsWithEachOfThem() {
        world.spells.catalog.putTemplate(MARK, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STALKED, 64, 0, 0, 0,
                100f, 0, 0, 0, 60_000, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, 110, 110, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(MARK, new AuraTargets.Row(0, 0, 0, new int[] {6, 6, 6}, new int[] {6, 6, 6},
                new int[3]));
        world.spells.rules.put(MARK, new SpellRules.Row(HUNTER, 0x400L, 0, 1f, 0f, 0, 0));
        int plain = shot();
        p.spells.add(MARK);
        client.castSpell(world, MARK, 1, foe.guid);
        int marked = shot();
        assertTrue(marked > plain, plain + " then " + marked);
        for (int i = 0; i < 40; i++) {
            assertEquals(Math.min(440, 110 + 11 * i), foe.damageTaken.rangedAttackPowerAttackerBonus());
            world.spells.rules.procs.fire(world.spells, map, new Procs.Blow(p, foe, null, ProcRules.DEAL_SHOT,
                    ProcRules.TAKE_SHOT, ProcRules.HIT, 10, 0, Unit.RANGED_ATTACK, false), world.nowMs());
        }
        assertTrue(shot() > marked);
        run(61_000);
        assertEquals(0, foe.damageTaken.rangedAttackPowerAttackerBonus());
        assertEquals(plain, shot());
    }

    /** TP-SL34-451: a weapon against the undead, Monster Slaying, and spell damage against a kind. */
    @Test
    void bonusesAgainstAKindCountForThatKindAlone() {
        int plain = swing(p, foe);
        apply(AuraEngine.SPELL_AURA_MOD_MELEE_ATTACK_POWER_VERSUS, 140, UNDEAD_MASK);
        assertEquals(plain + 20, swing(p, foe), "140 attack power is ten a second, and unarmed that is two seconds");
        apply(AuraEngine.SPELL_AURA_MOD_DAMAGE_DONE_VERSUS, 50, UNDEAD_MASK);
        assertEquals((plain + 20) * 3 / 2, swing(p, foe));
        foe.creatureType = 1;
        assertEquals(plain, swing(p, foe));

        world.spells.catalog.putTemplate(SEED, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 100, 100, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putScaling(SEED, 0.5f, 0);
        apply(AuraEngine.SPELL_AURA_MOD_FLAT_SPELL_DAMAGE_VERSUS, 40, UNDEAD_MASK);
        assertEquals(100, blast());
        foe.creatureType = UNDEAD;
        assertEquals(180, blast());
    }

    /** TP-SL34-452: Stoneskin Totem, and a buff against blows. */
    @Test
    void theVictimCanTakeLessFromBlows() {
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 100f);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 100f);
        int plain = swing(foe, p);
        apply(AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN, -43, 0);
        int less = swing(foe, p);
        assertTrue(less < plain * 6 / 10 + 1, plain + " then " + less);
        apply(AuraEngine.SPELL_AURA_MOD_MELEE_DAMAGE_TAKEN_PCT, -50, 0);
        assertEquals(less / 2.0, swing(foe, p), 1);
    }

    private int next = 70_940;

    private void apply(int aura, int amount, int misc) {
        int id = next++;
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        world.spells.apply(p, p, world.spells.catalog.info(id), world.nowMs());
    }

    private static int swing(Unit from, Unit to) {
        return MeleeTable.alwaysHit().rollOne(from, to, 100, 100).damage();
    }

    private int shot() {
        return lost(() -> MeleeAbility.autoShot(world.spells, p, p, foe));
    }

    private int blast() {
        return lost(() -> world.spells.apply(p, foe, world.spells.catalog.info(SEED), world.nowMs()));
    }

    private int lost(Runnable blow) {
        foe.setHealth(HEALTH);
        blow.run();
        return HEALTH - foe.health();
    }
}
