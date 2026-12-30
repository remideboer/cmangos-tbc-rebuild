package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.spell.SpellWatchers;
import org.tbc.world.world.CreatureCasts;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-441 to 449: talents and gear that watch some spells of their owner. */
class SpellWatchersTest extends NpcScriptFixture {
    private static final int TRIGGERS = AuraEngine.SPELL_AURA_ADD_TARGET_TRIGGER;
    private static final int SCRIPT = AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS;
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int FIRE = 4;
    private static final int FROST = 16;
    private static final int SHADOW = 32;
    private static final int MAGE = 3;
    private static final int WARLOCK = 5;
    private static final int ROGUE = 8;
    private static final int HUNTER = 9;
    private static final int PRIEST = 6;
    private static final int SHAMAN = 11;

    private static final int SCORCH = 70_900;
    private static final int OTHER = 70_901;
    private static final int ROOT = 70_902;
    private static final int DOT = 70_903;
    private static final int DRAIN = 70_904;
    private static final int VULNERABLE = 22959;
    private static final int TALENT = 70_910;
    private static final int BETTER_TALENT = 70_911;
    private static final int ICE_LANCE = 30455;
    private static final int DAMAGE = 100;
    private static final int DUMMY = 4;

    private Creature foe;

    @BeforeEach
    void spells() {
        damage(SCORCH, FIRE, MAGE, 0x10L);
        damage(OTHER, FIRE, MAGE, 0x20L);
        foe = npc(MONSTER, 10);
    }

    /** TP-SL34-441: Improved Scorch, a debuff that stacks up to its limit. */
    @Test
    void aTalentPutsItsDebuffOnWhoeverTheWatchedSpellHits() {
        put(VULNERABLE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, FIRE, 10, FIRE);
        target(VULNERABLE, FOE);
        world.spells.rules.enchants.putStackLimit(VULNERABLE, 2);
        talent(TALENT, 1, MAGE, trigger(VULNERABLE, 100, 0f, 0x10L));

        cast(OTHER, foe);
        assertFalse(foe.hasAura(VULNERABLE), "not a spell it watches");
        assertEquals(DAMAGE, lost(foe));

        cast(SCORCH, foe);
        assertTrue(foe.hasAura(VULNERABLE));
        assertEquals(1, casts(p, VULNERABLE));
        lost(foe);
        cast(OTHER, foe);
        assertEquals(DAMAGE * 110 / 100, lost(foe));

        cast(SCORCH, foe);
        cast(SCORCH, foe);
        lost(foe);
        assertEquals(2, foe.auras.stream().filter(a -> a.spellId() == VULNERABLE).findFirst().orElseThrow().stacks());
        cast(OTHER, foe);
        assertEquals(DAMAGE * 110 / 100 * 110 / 100, lost(foe));
    }

    /** TP-SL34-441: a small chance does not go off on every hit, and only the best rank counts. */
    @Test
    void onlyTheBestRankRollsItsChance() {
        put(VULNERABLE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DAMAGE_PERCENT_TAKEN, FIRE, 10, FIRE);
        target(VULNERABLE, FOE);
        talent(TALENT, 1, MAGE, trigger(VULNERABLE, 5, 0f, 0x10L));
        cast(SCORCH, foe);
        assertFalse(foe.hasAura(VULNERABLE));
        talent(BETTER_TALENT, 2, MAGE, trigger(VULNERABLE, 100, 0f, 0x10L));
        cast(SCORCH, foe);
        assertEquals(1, casts(p, VULNERABLE));
    }

    /** TP-SL34-442: Relentless Strikes. */
    @Test
    void aFinisherGivesEnergyBackForItsComboPoints() {
        int energy = 14181;
        put(energy, SpellEngine.EFFECT_ENERGIZE, 0, 1, 25, 3);
        target(energy, SELF);
        world.spells.rules.put(SCORCH, new SpellRules.Row(ROGUE, 0x20000L, 0, 1f, 0f, 0, 0));
        talent(TALENT, 1, ROGUE, trigger(energy, 0, 20f, 0x20000L));
        p.usePower(3);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + 3, 100);
        p.setPower(10);

        p.combo.addComboPoints(foe, 4);
        cast(SCORCH, foe);
        assertEquals(0, casts(p, energy), "80 percent, and the roll was high");
        p.combo.addComboPoints(foe, 1);
        cast(SCORCH, foe);
        assertEquals(1, casts(p, energy));
        assertEquals(35, p.power());
        assertEquals(1, packets(Opcodes.SMSG_SPELLENERGIZELOG).size());
    }

    /** TP-SL34-443: Improved Sprint. */
    @Test
    void improvedSprintFreesTheRogueFromRoots() {
        int free = 30918;
        put(free, SpellEngine.EFFECT_SCRIPT, 0, 1, 1, 0);
        target(free, SELF);
        put(OTHER, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_INCREASE_SPEED, 1, 40, 0);
        target(OTHER, SELF);
        world.spells.rules.put(OTHER, new SpellRules.Row(ROGUE, 0x40L, 0, 1f, 0f, 0, 0));
        put(ROOT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, FROST, 1, 0);
        target(ROOT, FOE);
        new CreatureCasts(world, map).cast(foe, p, ROOT);
        assertTrue(p.hasAura(ROOT));
        cast(OTHER, p);
        assertTrue(p.hasAura(ROOT), "without the talent");
        talent(TALENT, 1, ROGUE, trigger(free, 100, 0f, 0x40L));
        cast(OTHER, p);
        assertFalse(p.hasAura(ROOT));
        assertTrue(p.hasAura(OTHER));
    }

    /** TP-SL34-444: Shatter and Ice Lance. */
    @Test
    void frozenEnemiesTakeCriticalHitsAndTripleIceLances() {
        damage(ICE_LANCE, FROST, MAGE, 0x20000L);
        put(ROOT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, FROST, 1, 0);
        target(ROOT, FOE);
        cast(ICE_LANCE, foe);
        assertEquals(DAMAGE, lost(foe));
        cast(ROOT, foe);
        cast(ICE_LANCE, foe);
        assertEquals(3 * DAMAGE, lost(foe));

        // Every roll is high here, so the sheet brings the chance to half and the talent the rest.
        world.spells.rules.traits.put(OTHER, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0, 0));
        p.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2, 51f);
        talent(TALENT, 5, MAGE, script(913, 1, 0x20L));
        cast(OTHER, foe);
        assertEquals(DAMAGE * 3 / 2, lost(foe));
        foe.auras.clear();
        cast(OTHER, foe);
        assertEquals(DAMAGE, lost(foe));
    }

    /** TP-SL34-445: Molten Fury under a fifth of the health, Dirty Deeds under 35 percent, in ticks too. */
    @Test
    void woundedEnemiesTakeMoreDamage() {
        talent(TALENT, 2, MAGE, script(4920, 20, 0x10L));
        wound(HEALTH / 5);
        cast(SCORCH, foe);
        assertEquals(DAMAGE, lost(foe));
        wound(HEALTH / 5 - 1);
        cast(SCORCH, foe);
        assertEquals(DAMAGE * 120 / 100, lost(foe));

        world.spells.catalog.putTemplate(DOT, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 1, 0, DAMAGE,
                DAMAGE, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        target(DOT, FOE);
        world.spells.rules.put(DOT, new SpellRules.Row(ROGUE, 0x100L, 0, 1f, 0f, 0, 0));
        talent(BETTER_TALENT, 1, ROGUE, new SpellWatchers.Effect(107, 14, -10, 0f, 0L), script(6427, 0, 0x100L));
        wound(HEALTH / 3);
        cast(DOT, foe);
        wound(HEALTH);
        run(3_100);
        assertEquals(DAMAGE * 110 / 100, lost(foe));
    }

    /** TP-SL34-446: Soul Siphon. */
    @Test
    void drainLifeGrowsWithTheAfflictionsOnTheVictim() {
        damage(DRAIN, SHADOW, WARLOCK, 0x8L);
        talent(TALENT, 1, WARLOCK, new SpellWatchers.Effect(4, 0, 20, 0f, 0L), script(4992, 24, 0x8L));
        cast(DRAIN, foe);
        assertEquals(DAMAGE, lost(foe));
        affliction(OTHER);
        cast(DRAIN, foe);
        assertEquals(DAMAGE * 120 / 100, lost(foe));
        affliction(ROOT);
        cast(DRAIN, foe);
        assertEquals(DAMAGE * 124 / 100, lost(foe), "no more than its limit");
    }

    /** TP-SL34-447: Improved Hunter's Mark. */
    @Test
    void theMarkAlsoCountsInMelee() {
        int mark = 14325;
        world.spells.catalog.putTemplate(mark, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STALKED, 64, 0, 0, 0,
                100f, 0, 0, 0, 60_000, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_RANGED_ATTACK_POWER_ATTACKER_BONUS, 110, 110, SpellEngine.EFFECT_APPLY_AURA,
                AuraEngine.SPELL_AURA_MELEE_ATTACK_POWER_ATTACKER_BONUS, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(mark, new AuraTargets.Row(0, 0, 0, new int[] {6, 6, 6},
                new int[] {FOE, FOE, FOE}, new int[3]));
        world.spells.rules.put(mark, new SpellRules.Row(HUNTER, 0x400L, 0, 1f, 0f, 0, 0));
        cast(mark, foe);
        assertEquals(110, foe.damageTaken.rangedAttackPowerAttackerBonus());
        assertEquals(0, foe.damageTaken.meleeAttackPowerAttackerBonus());
        talent(TALENT, 3, HUNTER, script(5238, 60, 0L));
        cast(mark, foe);
        assertEquals(110, foe.damageTaken.rangedAttackPowerAttackerBonus());
        assertEquals(66, foe.damageTaken.meleeAttackPowerAttackerBonus());
    }

    /** TP-SL34-448: Reflective Shield. */
    @Test
    void theShieldThrowsDamageBack() {
        int shield = 25218;
        int back = 33619;
        put(shield, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 2, 15, 127);
        target(shield, FRIEND);
        world.spells.rules.put(shield, new SpellRules.Row(PRIEST, 0x1L, 0, 1f, 0f, 0, 0));
        put(back, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 2, 1, 0);
        target(back, FOE);
        target(BOLT, FOE);
        cast(shield, p);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(0, lost(foe));
        talent(TALENT, 5, PRIEST, script(5061, 40, 0L));
        cast(shield, p);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(6, lost(foe), "40 percent of the 15 it took");
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(0, lost(foe), "the shield is gone");
    }

    /** TP-SL34-449: librams, totems and idols, and Healing Way. */
    @Test
    void gearAddsPowerToSomeSpellsAndHealingWayStrengthensHealingWave() {
        int wave = 70_920;
        int way = 29203;
        world.spells.catalog.putTemplate(wave, SpellEngine.EFFECT_HEAL, 0, 8, 0, DAMAGE, DAMAGE, 100f, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putScaling(wave, 0.5f, 0);
        target(wave, FRIEND);
        world.spells.rules.put(wave, new SpellRules.Row(SHAMAN, 0x40L, 0, 1f, 0f, 0, 0));
        p.setHealth(1_000);
        cast(wave, p);
        assertEquals(1_000 + DAMAGE, p.health());

        SpellWatchers.Row totem = new SpellWatchers.Row(TALENT, "totem", 0, SHAMAN, false,
                List.of(script(3736, 80, 0x40L)));
        world.spells.rules.watchers.put(totem);
        p.gear.spells.add(TALENT);
        p.setHealth(1_000);
        cast(wave, p);
        assertEquals(1_000 + DAMAGE + 40, p.health());
        p.gear.spells.clear();

        put(way, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 8, 6, 0);
        target(way, FRIEND);
        world.spells.rules.enchants.putStackLimit(way, 3);
        talent(BETTER_TALENT, 3, SHAMAN, trigger(way, 100, 0f, 0x40L));
        cast(wave, p);
        cast(wave, p);
        p.setHealth(1_000);
        cast(wave, p);
        assertEquals(1_000 + DAMAGE * 112 / 100, p.health());
    }

    private void affliction(int id) {
        put(id, SpellEngine.EFFECT_APPLY_AURA, DUMMY, SHADOW, 1, 0);
        target(id, FOE);
        world.spells.rules.put(id, new SpellRules.Row(WARLOCK, 0x2L, 0, 1f, 0f, 0, 0));
        cast(id, foe);
        lost(foe);
    }

    private void damage(int id, int school, int family, long flags) {
        put(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, school, DAMAGE, 0);
        target(id, FOE);
        world.spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 0, 0));
        world.spells.rules.traits.put(id, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0x20000000, 0));
    }

    private void put(int id, int effect, int aura, int school, int amount, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
    }

    private void target(int id, int who) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {world.spells.catalog.info(id).effect(), 0, 0}, new int[] {who, 0, 0}, new int[3]));
    }

    private static SpellWatchers.Effect trigger(int spell, int chance, float perCombo, long mask) {
        return new SpellWatchers.Effect(TRIGGERS, spell, chance, perCombo, mask);
    }

    private static SpellWatchers.Effect script(int number, int amount, long mask) {
        return new SpellWatchers.Effect(SCRIPT, number, amount, 0f, mask);
    }

    private void talent(int id, int rank, int family, SpellWatchers.Effect... effects) {
        world.spells.rules.watchers.put(new SpellWatchers.Row(id, "line" + family, rank, family, true, List.of(effects)));
        p.spells.add(id);
    }

    private void cast(int spell, Unit at) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, at.guid);
    }

    /** Health lost since the last call. */
    private int lost(Creature c) {
        int gone = before - c.health();
        before = c.health();
        return gone;
    }

    private int before = HEALTH;

    private void wound(int health) {
        foe.setHealth(health);
        before = health;
    }

    private long casts(Unit who, int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == who.guid && b.getU32() == spell;
        }).count();
    }
}
