package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Channels;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CreatureCasts;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-480 to 487: what a drain gives back, haste on channels, and talents for chains. */
class DrainsTest extends NpcScriptFixture {
    private static final int COIL = 73_100;
    private static final int BURN = 73_101;
    private static final int DRAIN = 73_102;
    private static final int SIPHON = 73_103;
    private static final int SHIELD = 73_104;
    private static final int FUNNEL = 73_105;
    private static final int MISSILES = 73_106;
    private static final int MISSILE = 73_107;
    private static final int CHAIN = 73_108;
    private static final int IGNITE = 73_109;
    private static final int TALENT = 73_110;
    private static final int TALENT_2 = 73_111;
    private static final int FAMILY = 5;
    private static final int COVERED = 0x10;
    private static final int SHADOW = 32;
    private static final int ENEMY = 6;
    private static final int SELF = 1;
    /** What a player gets back by itself in these few seconds. */
    private static final double REGENERATED = 20;

    private Creature foe;

    @BeforeEach
    void scene() {
        foe = npc(MONSTER, 40);
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 5_000);
        p.setPower(1_000);
        foe.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 5_000);
        foe.setPower(1_000);
        p.setHealth(1_000);
    }

    /** TP-SL34-480 */
    @Test
    void aLeechGivesBackMoreOrLessThanItTakes() {
        put(COIL, SpellEngine.EFFECT_HEALTH_LEECH, 0, 100, 0, 0);
        cast(COIL, foe);
        assertEquals(HEALTH - 100, foe.health());
        assertEquals(1_100, p.health());
        WowBuffer heal = new WowBuffer(packets(Opcodes.SMSG_SPELLHEALLOG).getLast());
        assertEquals(p.guid, heal.getPackedGuid());
        heal.getPackedGuid();
        assertEquals(COIL, heal.getU32());
        assertEquals(100, heal.getU32());

        talent(TALENT, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_MULTIPLE_VALUE, 20);
        cast(COIL, foe);
        assertEquals(1_220, p.health());

        world.spells.rules.drains.put(COIL, 3f);
        p.setHealth(5_000);
        foe.setHealth(1_000);
        new CreatureCasts(world, map).cast(foe, p, COIL);
        assertEquals(4_900, p.health());
        assertEquals(1_300, foe.health());
    }

    /** TP-SL34-481 */
    @Test
    void aBurnHurtsForHalfTheMana() {
        put(BURN, SpellEngine.EFFECT_POWER_BURN, 0, 300, 0, 0);
        world.spells.rules.drains.put(BURN, 0.5f);
        cast(BURN, foe);
        assertEquals(700, foe.power());
        assertEquals(HEALTH - 150, foe.health());
        foe.setPower(100);
        cast(BURN, foe);
        assertEquals(0, foe.power());
        assertEquals(HEALTH - 200, foe.health(), "no more than there was to burn");
    }

    /** TP-SL34-482 */
    @Test
    void everyTickOfADrainGivesBackItsPart() {
        put(DRAIN, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_LEECH, 50, 0, 1_000);
        world.spells.rules.drains.put(DRAIN, 2f);
        cast(DRAIN, foe);
        run(1_100);
        assertEquals(HEALTH - 50, foe.health());
        assertEquals(1_100, p.health());

        put(SIPHON, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_MANA_LEECH, 40, 0, 1_000);
        world.spells.rules.drains.put(SIPHON, 0f);
        int mana = p.power();
        cast(SIPHON, foe);
        run(1_100);
        WowBuffer tick = new WowBuffer(packets(Opcodes.SMSG_PERIODICAURALOG).getLast());
        assertEquals(foe.guid, tick.getPackedGuid());
        tick.getPackedGuid();
        assertEquals(SIPHON, tick.getU32());
        tick.getU32();
        tick.getU32();
        tick.getU32();
        assertEquals(40, tick.getU32());
        assertEquals(mana, p.power(), "this one only takes");
    }

    /** TP-SL34-483 */
    @Test
    void aManaShieldCostsLessWithTheTalentAndAFreeOneNothing() {
        put(SHIELD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MANA_SHIELD, 500, 127, 0);
        world.spells.rules.drains.put(SHIELD, 2f);
        cast(SHIELD, p);
        struck(100);
        assertEquals(800, p.power());
        assertEquals(1_000, p.health());

        talent(TALENT, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_MULTIPLE_VALUE, -20);
        cast(SHIELD, p);
        p.setPower(1_000);
        struck(100);
        assertEquals(840, p.power());

        world.spells.rules.drains.put(SHIELD, 0f);
        cast(SHIELD, p);
        struck(100);
        assertEquals(840, p.power());
        assertEquals(1_000, p.health());
    }

    /** TP-SL34-484 */
    @Test
    void aFunnelTakesHealthEverySecondUntilThereIsNone() {
        put(FUNNEL, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0, 0, 0);
        world.spells.rules.noteChannel(FUNNEL, 0x4);
        world.spells.rules.drains.putHealthPerSecond(FUNNEL, 300);
        cast(FUNNEL, p);
        int before = p.health();
        run(1_100);
        assertEquals(before - 300, p.health());
        assertEquals(before - 300, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        run(2_000);
        assertEquals(before - 900, p.health(), REGENERATED);
        assertTrue(p.channeling);
        run(1_000);
        assertFalse(p.channeling, "the last hundred are not enough");
        assertEquals(before - 900, p.health(), REGENERATED);
    }

    /** TP-SL34-485 */
    @Test
    void hasteFitsAsManyMissilesInLessTime() {
        world.spells.catalog.putTemplate(MISSILE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 0, 20, 20, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.channels.put(MISSILE, 0, 77);
        world.spells.catalog.putTemplate(MISSILES, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, SHADOW, 0, 0, 0,
                100f, 0, 0, 0, 5_000, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL,
                0, 0, 0, 0, 0, 0, 0, MISSILE, 0, 0, 0, 0, 1_000, 0);
        world.spells.rules.auraTargets.put(MISSILES, new AuraTargets.Row(0, 0, 0, new int[] {6, 6, 0},
                new int[] {ENEMY, SELF, 0}, new int[3]));
        world.spells.rules.noteChannel(MISSILES, 0x4);
        world.spells.rules.channels.put(MISSILES, Channels.BY_MOVEMENT, ENEMY);
        world.spells.rules.traits.putHasted(MISSILES);
        p.setFloat(UpdateFields.UNIT_MOD_CAST_SPEED, 0.5f);

        cast(MISSILES, foe);
        WowBuffer bar = new WowBuffer(packets(Opcodes.MSG_CHANNEL_START).getLast());
        bar.getPackedGuid();
        assertEquals(MISSILES, bar.getU32());
        assertEquals(2_500, bar.getU32());
        run(2_700);
        assertEquals(HEALTH - 100, foe.health());
        assertFalse(p.channeling);
    }

    /** TP-SL34-486 */
    @Test
    void talentsMakeAChainLongerAndStronger() {
        List<Creature> line = IntStream.range(1, 5).mapToObj(i -> npc(MONSTER, 40 + 4 * i)).toList();
        put(CHAIN, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 0, 0);
        world.spells.rules.area.put(CHAIN, new AreaTargets.Row(new int[] {ENEMY, 0, 0}, new int[3], new float[3],
                new int[] {3, 0, 0}, new float[] {0.5f, 1f, 1f}, 0, false, false));
        cast(CHAIN, foe);
        assertEquals(List.of(50, 25, 0, 0), lost(line));

        talent(TALENT, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_JUMP_TARGETS, 1);
        talent(TALENT_2, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_EFFECT_PAST_FIRST, 60);
        cast(CHAIN, foe);
        assertEquals(List.of(80, 64, 51, 0), lost(line));
    }

    /** TP-SL34-487 */
    @Test
    void anAuraBurnsManaAndATalentMakesItTickSooner() {
        put(IGNITE, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_POWER_BURN_MANA, 100, 0, 3_000);
        new CreatureCasts(world, map).cast(foe, p, IGNITE);
        run(3_100);
        assertEquals(900, p.power());
        assertEquals(900, p.health(), REGENERATED);

        talent(TALENT, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_ACTIVATION_TIME, -2_000);
        int before = foe.health();
        cast(IGNITE, foe);
        run(1_100);
        assertEquals(before - 100, foe.health());
    }

    private void struck(int damage) {
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, damage);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
    }

    /** What each lost since the last time. */
    private static List<Integer> lost(List<Creature> line) {
        List<Integer> lost = line.stream().map(c -> HEALTH - c.health()).toList();
        line.forEach(c -> c.setHealth(HEALTH));
        return lost;
    }

    private void cast(int spell, Unit at) {
        p.spells.add(spell);
        client.clear();
        client.castSpell(world, spell, 1, at.guid);
    }

    private void put(int id, int effect, int aura, int amount, int misc, int everyMs) {
        world.spells.catalog.putTemplate(id, effect, aura, SHADOW, 0, amount, amount, 100f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0, everyMs, 0, 0);
        world.spells.rules.put(id, new SpellRules.Row(FAMILY, COVERED, 0, 1f, 0f, 0, 0));
    }

    private void talent(int id, int type, int op, int amount) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, type, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, op, 0, 0);
        world.spells.rules.put(id, new SpellRules.Row(FAMILY, 0, 0, 1f, 0f, 0, 0));
        world.spells.rules.mods.put(id, 0, COVERED);
        world.spells.rules.passives.put(id, new Passives.Row("Talent " + id, 1, -1, 0, 0));
        p.spells.add(id);
        run(100);
    }
}
