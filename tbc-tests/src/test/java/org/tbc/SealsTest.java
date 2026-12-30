package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-430 to 434, 671 and 672: judging every seal, and what Seal of Blood and Seal of Vengeance do. */
class SealsTest extends NpcScriptFixture {
    private static final int JUDGEMENT = 20271;
    private static final int SEAL_OF_LIGHT = 20165;
    private static final int LIGHT = 20185;
    private static final int LIGHT_HEALS = 20267;
    private static final int SEAL_OF_WISDOM = 20166;
    private static final int WISDOM = 20186;
    private static final int WISDOM_MANA = 20268;
    private static final int SEAL_OF_BLOOD = 31892;
    private static final int BLOOD = 31893;
    private static final int BLOOD_COSTS = 32221;
    private static final int JUDGEMENT_OF_BLOOD = 31898;
    private static final int JUDGEMENT_OF_BLOOD_COSTS = 32220;
    private static final int SEAL_OF_VENGEANCE = 31801;
    private static final int HOLY_VENGEANCE = 31803;
    private static final int FULL_VENGEANCE = 42463;
    private static final int JUDGEMENT_OF_VENGEANCE = 31804;
    private static final int PROC = SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL;
    private static final int DUMMY = SpellEngine.SPELL_AURA_DUMMY;
    private static final int FOE = 6;
    private static final int SELF = 1;

    private Creature foe;

    @BeforeEach
    void paladin() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        effect(JUDGEMENT, SpellEngine.EFFECT_SCRIPT, 0, 0, 0, FOE, 0);
        p.spells.add(JUDGEMENT);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
    }

    /** TP-SL34-430 */
    @Test
    void whoStrikesAnEnemyJudgedWithLightIsHealed() {
        effect(LIGHT, SpellEngine.EFFECT_APPLY_AURA, PROC, 0, 20_000, FOE, 0);
        effect(LIGHT_HEALS, SpellEngine.EFFECT_HEAL, 0, 25, 0, SELF, 0);
        debuff(LIGHT, ProcRules.TAKE_SWING | ProcRules.TAKE_ABILITY);
        judge(SEAL_OF_LIGHT);
        assertTrue(foe.hasAura(LIGHT));
        assertTrue(client.saw(Opcodes.SMSG_SET_EXTRA_AURA_INFO), "the time that is left goes with it");
        p.setHealth(1_000);
        world.meleeHit(p, foe);
        assertEquals(1_025, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(client.saw(Opcodes.SMSG_SPELLHEALLOG));
    }

    /** TP-SL34-431 */
    @Test
    void wisdomTakesThePlaceOfLightAndStaysWhileThePaladinStrikes() {
        effect(LIGHT, SpellEngine.EFFECT_APPLY_AURA, PROC, 0, 20_000, FOE, 0);
        effect(WISDOM, SpellEngine.EFFECT_APPLY_AURA, PROC, 0, 20_000, FOE, 0);
        effect(WISDOM_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 33, 0, SELF, 0);
        debuff(WISDOM, ProcRules.TAKE_SWING | ProcRules.TAKE_HARMFUL_SPELL);
        judge(SEAL_OF_LIGHT);
        judge(SEAL_OF_WISDOM);
        assertFalse(foe.hasAura(LIGHT), "one judgement of each paladin");
        assertTrue(foe.hasAura(WISDOM));
        run(15_000);
        world.meleeHit(p, foe);
        assertEquals(133, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
        run(15_000);
        assertTrue(foe.hasAura(WISDOM), "the blow gave it its full time again");
        run(6_000);
        assertFalse(foe.hasAura(WISDOM));
    }

    /** TP-SL34-432 */
    @Test
    void sealOfBloodStrikesAgainAndHurtsThePaladin() {
        effect(BLOOD, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 0, FOE, 0);
        effect(BLOOD_COSTS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, SELF, 0);
        seal(SEAL_OF_BLOOD, 100);
        p.setHealth(1_000);
        world.meleeHit(p, foe);
        assertEquals(1, casts(BLOOD));
        assertEquals(1_000 - 20, p.health());
        effect(JUDGEMENT_OF_BLOOD, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 300, 0, FOE, 0);
        effect(JUDGEMENT_OF_BLOOD_COSTS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, SELF, 0);
        int before = foe.health();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertEquals(before - 300, foe.health());
        assertEquals(980 - 99, p.health());
    }

    /** TP-SL34-433 */
    @Test
    void thePaladinCanDieOfSealOfBlood() {
        effect(BLOOD, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 0, FOE, 0);
        effect(BLOOD_COSTS, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, SELF, 0);
        seal(SEAL_OF_BLOOD, 100);
        world.engage(foe, p);
        p.setHealth(10);
        world.meleeHit(p, foe);
        assertFalse(p.alive());
        run(500);
        assertFalse(p.inCombat);
        assertFalse(foe.inCombat, "nobody is left to fight");
    }

    /** TP-SL34-434 */
    @Test
    void vengeanceGrowsToFiveAndItsJudgementCountsThem() {
        world.spells.catalog.putTemplate(HOLY_VENGEANCE, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 2,
                0, 30, 30, 100f, 0, 0, 0, 15_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        targets(HOLY_VENGEANCE, SpellEngine.EFFECT_APPLY_AURA, FOE);
        world.spells.rules.enchants.putStackLimit(HOLY_VENGEANCE, 5);
        effect(FULL_VENGEANCE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 7, 0, FOE, 0);
        effect(JUDGEMENT_OF_VENGEANCE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 0, FOE, 0);
        seal(SEAL_OF_VENGEANCE, 100);
        int before = foe.health();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertEquals(before, foe.health(), "nothing to judge yet");
        for (int blow = 1; blow <= 5; blow++) {
            world.meleeHit(p, foe);
        }
        assertEquals(5, foe.auras.stream().filter(a -> a.spellId() == HOLY_VENGEANCE).mapToInt(Unit.Aura::stacks).sum());
        assertEquals(0, casts(FULL_VENGEANCE));
        world.meleeHit(p, foe);
        assertEquals(1, casts(FULL_VENGEANCE), "with five it burns as well");
        run(1_600);
        before = foe.health();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertEquals(before - 500, foe.health());
        before = foe.health();
        run(3_000);
        assertEquals(before - 150, foe.health());
    }

    /** TP-SL34-464: Sanctified Judgement. */
    @Test
    void sanctifiedJudgementGivesMostOfTheManaOfTheSealBack() {
        int mana = 31930;
        effect(mana, SpellEngine.EFFECT_ENERGIZE, 0, 1, 0, SELF, 0);
        effect(LIGHT, SpellEngine.EFFECT_APPLY_AURA, PROC, 0, 20_000, FOE, 0);
        world.spells.catalog.putTemplate(SEAL_OF_LIGHT, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 2, 100, 0, 0, 0f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.apply(p, p, world.spells.catalog.info(SEAL_OF_LIGHT), world.nowMs());
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 200);
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        int without = p.getInt(UpdateFields.UNIT_FIELD_POWER1);
        run(1_600);
        effect(31878, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 100, 0, SELF, 0);
        p.spells.add(31878);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 200);
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertEquals(without + 80, p.getInt(UpdateFields.UNIT_FIELD_POWER1));
    }

    private void judge(int seal) {
        effect(seal, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 0, 30_000, SELF, 0);
        p.auras.removeIf(a -> a.spellId() == SEAL_OF_LIGHT);
        world.spells.apply(p, p, world.spells.catalog.info(seal), world.nowMs());
        client.clear();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        run(1_600);
    }

    /** TP-SL34-671: Judgement would take the wrong one of two. */
    @Test
    void aSealTakesThePlaceOfEveryOther() {
        List<Integer> seals = IntStream.range(20_000, 39_000).filter(Judgement::isSeal).boxed().toList();
        assertEquals(37, seals.size());
        seals.forEach(id -> effect(id, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 0, 30_000, SELF, 0));
        p.spells.addAll(seals);
        for (int first : seals) {
            for (int second : seals) {
                world.spells.apply(p, p, world.spells.catalog.info(first), world.nowMs());
                world.spells.apply(p, p, world.spells.catalog.info(second), world.nowMs());
                assertEquals(List.of(second), p.auras.stream().map(Unit.Aura::spellId).filter(Judgement::isSeal).toList(),
                        first + " and then " + second);
            }
        }
    }

    /** TP-SL34-672 */
    @Test
    void judgementUsesTheSealThatWasCastLast() {
        seal(SEAL_OF_VENGEANCE, 0);
        seal(SEAL_OF_BLOOD, 0);
        effect(JUDGEMENT_OF_BLOOD, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 300, 0, FOE, 0);
        effect(JUDGEMENT_OF_VENGEANCE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 0, FOE, 0);
        int before = foe.health();
        client.castSpell(world, JUDGEMENT, 1, foe.guid);
        assertEquals(before - 300, foe.health());
    }

    /** TP-SL34-767: the client names the judgement after the spell in the packet. */
    @Test
    void everyJudgementShouldGoByItsOwnName() {
        for (int[] pair : new int[][] {{20154, 20187}, {27155, 27157}, {20375, 20467}, {27170, 27171}, {31892, 31898},
                {31801, 31804}}) {
            effect(pair[1], SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 100, 0, FOE, 0);
            foe.auras.add(new Unit.Aura(HOLY_VENGEANCE, 15_000, 1, 0, world.nowMs() + 15_000, 0, 0, p.guid));
            seal(pair[0], 0);
            client.clear();
            client.castSpell(world, JUDGEMENT, 1, foe.guid);
            assertEquals(1, casts(JUDGEMENT));
            assertEquals(1, casts(pair[1]));
            assertEquals(List.of(pair[1]), packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).stream().map(WowBuffer::new)
                    .map(b -> {
                        b.getPackedGuid();
                        b.getPackedGuid();
                        return (int) b.getU32();
                    }).toList(), "seal " + pair[0]);
            run(1_600);
        }
    }

    private void seal(int id, float chance) {
        effect(id, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 0, 30_000, SELF, 0);
        rule(id, DUMMY, ProcRules.DEAL_SWING, chance);
        world.spells.apply(p, p, world.spells.catalog.info(id), world.nowMs());
    }

    private void debuff(int id, int flags) {
        rule(id, PROC, flags, 100);
    }

    private void rule(int id, int aura, int flags, float chance) {
        world.spells.rules.procRules.put(new ProcRules.Rule(id, "line " + id, 1, false, flags, chance, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(aura, 0, 0, 0L)), ProcRules.Event.NONE));
    }

    private void effect(int id, int effect, int aura, int amount, int lasts, int target, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, 2, 0, amount, amount, 100f, 0, 0, 0, lasts,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        targets(id, effect, target);
    }

    private void targets(int id, int effect, int target) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private long casts(int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == p.guid && b.getU32() == spell;
        }).count();
    }
}
