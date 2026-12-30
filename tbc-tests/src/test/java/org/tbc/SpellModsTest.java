package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Passives;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInterrupts;
import org.tbc.world.spell.SpellModifiers;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-205 to 210: talents and buffs that change some spells of their owner. */
class SpellModsTest extends NpcScriptFixture {
    private static final int MAGE_CLASS = 8;
    private static final int MAGE = 3;
    private static final int FIRE = 1 << 0;
    private static final int FROST = 1 << 5;
    private static final int FIREBALL = 70_700;
    private static final int FROSTBOLT = 70_701;
    private static final int BURN = 70_702;
    private static final int SHIELD = 70_703;
    private static final int TALENT = 70_710;
    private static final int TALENT_2 = 70_711;
    private static final int BUFF = 70_720;
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int COST = 100;

    private Creature foe;

    @BeforeEach
    void mage() {
        foe = npc(MONSTER, 20);
        foe.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.setInt(UpdateFields.UNIT_FIELD_BYTES_0, 1 | MAGE_CLASS << 8);
        p.powerType = Player.POWER_MANA;
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 5_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 5_000);
        spell(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 3_500, FOE, FIRE);
        spell(FROSTBOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 3_500, FOE, FROST);
        spell(SHIELD, SpellEngine.EFFECT_APPLY_AURA, 69, 100, 0, SELF, FROST);
        List.of(FIREBALL, FROSTBOLT, SHIELD).forEach(p.spells::add);
    }

    @Test
    void aTalentQuickensItsOwnSpellOnly() {
        talent(TALENT, 1, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_CASTING_TIME, -500, FIRE);
        assertEquals(3_000, castBar(FIREBALL));
        run(3_600);
        assertEquals(3_500, castBar(FROSTBOLT));
    }

    @Test
    void theClientIsToldOnceAndAgainWhenTheTalentIsGone() {
        talent(TALENT, 1, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_CASTING_TIME, -500, FIRE | FROST);
        List<byte[]> told = packets(Opcodes.SMSG_SET_FLAT_SPELL_MODIFIER);
        assertEquals(List.of("0:10:-500", "5:10:-500"), told.stream().map(SpellModsTest::told).toList());
        client.clear();
        run(500);
        assertFalse(client.saw(Opcodes.SMSG_SET_FLAT_SPELL_MODIFIER));
        p.spells.remove(Integer.valueOf(TALENT));
        run(100);
        assertEquals(List.of("0:10:0", "5:10:0"), packets(Opcodes.SMSG_SET_FLAT_SPELL_MODIFIER).stream()
                .map(SpellModsTest::told).toList());
        assertEquals(3_500, castBar(FIREBALL));
    }

    @Test
    void onlyTheBestRankCounts() {
        talent(TALENT, 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_COST, -10, FIRE);
        talent(TALENT_2, 2, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_COST, -20, FIRE);
        instant(FIREBALL);
        assertEquals(COST * 80 / 100, paid(FIREBALL));
    }

    @Test
    void damageCooldownRangeAndCritFollowTheTalent() {
        instant(FIREBALL);
        assertEquals(200, dealt(FIREBALL));
        talent(TALENT, 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_DAMAGE, 10, FIRE);
        assertEquals(220, dealt(FIREBALL));
        talent(TALENT_2, "crit", 1, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_CRITICAL_CHANCE, 200, FIRE);
        assertEquals(330, dealt(FIREBALL));
        talent(TALENT + 5, "crit damage", 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_CRIT_DAMAGE_BONUS, 100, FIRE);
        assertEquals(440, dealt(FIREBALL));
        foe.relocate(p.x + 33, p.y, p.z, 0);
        client.clear();
        client.castSpell(world, FIREBALL, 1, foe.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO), "30 yards");
        talent(TALENT + 6, "range", 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_RANGE, 20, FIRE);
        assertEquals(440, dealt(FIREBALL));
    }

    @Test
    void aBurnIsWorthMoreAndLastsLonger() {
        spell(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 50, 0, FOE, FIRE);
        world.spells.catalog.putTemplate(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 4, COST,
                50, 50, 30f, 0, 0, 0, 6_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2_000, 0, 0, 0);
        p.spells.add(BURN);
        talent(TALENT, "dot", 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_DOT, 20, FIRE);
        talent(TALENT_2, "time", 1, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_DURATION, 4_000, FIRE);
        int before = foe.health();
        client.castSpell(world, BURN, 1, foe.guid);
        run(12_000);
        assertEquals(before - 5 * 60, foe.health());
    }

    @Test
    void aShieldIsWorthMore() {
        talent(TALENT, 1, SpellModifiers.SPELLMOD_PCT, SpellModifiers.SPELLMOD_ALL_EFFECTS, 25, FROST);
        client.castSpell(world, SHIELD, 1, p.guid);
        assertEquals(125, p.shields.schoolAbsorbs().getFirst().amount());
    }

    @Test
    void aBuffForOneCastIsUsedUpByTheSpellItCovers() {
        buff(BUFF, SpellModifiers.SPELLMOD_COST, -100, FIRE);
        instant(FIREBALL);
        instant(FROSTBOLT);
        client.castSpell(world, BUFF, 1, p.guid);
        run(1_600);
        assertEquals(COST, paid(FROSTBOLT));
        assertTrue(p.hasAura(BUFF));
        assertEquals(0, paid(FIREBALL));
        run(1_600);
        assertFalse(p.hasAura(BUFF));
        assertEquals(COST, paid(FIREBALL));
    }

    @Test
    void aFreeCastFromATalentIsForTheNextSpell() {
        buff(BUFF, SpellModifiers.SPELLMOD_COST, -100, FIRE);
        instant(FIREBALL);
        world.spells.rules.procRules.put(new ProcRules.Rule(TALENT, "Clearcasting:3", 0, true,
                ProcRules.DEAL_HARMFUL_SPELL, 100, 0, 0, -1, 0,
                List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, BUFF, 0, 0L)),
                ProcRules.Event.NONE));
        p.spells.add(TALENT);
        assertEquals(COST, paid(FIREBALL));
        assertTrue(p.hasAura(BUFF));
        run(1_600);
        p.spells.remove(Integer.valueOf(TALENT));
        assertEquals(0, paid(FIREBALL));
        run(1_600);
        assertFalse(p.hasAura(BUFF));
    }

    @Test
    void theCooldownOfABuffForOneCastBeginsWhenItIsUsed() {
        buff(BUFF, SpellModifiers.SPELLMOD_COST, -100, FIRE);
        world.spells.catalog.putTemplate(BUFF, SpellEngine.EFFECT_APPLY_AURA, SpellModifiers.SPELLMOD_PCT, 1, 0, -100, -100, 0f,
                0, 0, 180_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, SpellModifiers.SPELLMOD_COST, 0, 0);
        world.spells.rules.noteDuration(BUFF, 21);
        world.spells.rules.interrupts.put(BUFF, new SpellInterrupts.Row(0, 0, true));
        instant(FIREBALL);
        client.castSpell(world, BUFF, 1, p.guid);
        run(60_000);
        assertTrue(p.hasAura(BUFF));
        assertFalse(client.saw(Opcodes.SMSG_COOLDOWN_EVENT), "the button waits for its use");
        client.castSpell(world, FIREBALL, 1, foe.guid);
        run(200);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_COOLDOWN_EVENT));
        assertEquals(BUFF, b.getU32());
        assertEquals(p.guid, b.getU64());
        run(179_500);
        assertFalse(p.cooldowns.isSpellReady(BUFF, world.nowMs()));
        run(1_000);
        assertTrue(p.cooldowns.isSpellReady(BUFF, world.nowMs()));
    }

    private int castBar(int spell) {
        client.clear();
        client.castSpell(world, spell, 1, foe.guid);
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_START));
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU8();
        b.getU16();
        return b.getU32();
    }

    private int paid(int spell) {
        p.cooldowns.clearIf(id -> true);
        int before = p.getInt(UpdateFields.UNIT_FIELD_POWER1);
        client.castSpell(world, spell, 1, foe.guid);
        return before - p.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    private int dealt(int spell) {
        run(1_600);
        foe.setHealth(HEALTH);
        client.castSpell(world, spell, 1, foe.guid);
        return HEALTH - foe.health();
    }

    private static String told(byte[] packet) {
        WowBuffer b = new WowBuffer(packet);
        return b.getU8() + ":" + b.getU8() + ":" + b.getU32();
    }

    /** TP-SL34-381: Shield Block stops one blow, and with its talent two. */
    @Test
    void aBuffForOneBlowLastsTwoWithItsTalent() {
        world.spells.rules.procRules.putSpent(new ProcRules.Rule(SHIELD, "Shield Block:4", 1, false, ProcRules.TAKE_SWING,
                100, 1, 0, -1, 0, List.of(new ProcRules.Effect(69, 0, 0, 0L)), ProcRules.Event.NONE));
        assertEquals(1, blowsThatEndTheShield());
        talent(TALENT, 1, SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_CHARGES, 1, FROST);
        assertEquals(2, blowsThatEndTheShield());
    }

    private int blowsThatEndTheShield() {
        run(1_600);
        client.castSpell(world, SHIELD, 1, p.guid);
        assertTrue(p.hasAura(SHIELD));
        int blows = 0;
        while (p.hasAura(SHIELD) && blows < 5) {
            world.creatureMeleeHit(foe, p);
            blows++;
            run(100);
        }
        return blows;
    }

    private void instant(int id) {
        spell(id, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 200, 0, FOE, id == FIREBALL ? FIRE : FROST);
    }

    private void spell(int id, int effect, int aura, int amount, int castMs, int target, long flags) {
        world.spells.catalog.putTemplate(id, effect, aura, 4, COST, amount, amount, 30f, castMs, 0, 0, aura >= 107 ? 0 : 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, aura == 69 ? 127 : 0, 0, 0);
        world.spells.rules.put(id, new SpellRules.Row(MAGE, flags, 0, 1f, 0f, 1, 0));
        world.spells.rules.traits.put(id, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0, 0));
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private void talent(int id, int rank, int type, int op, int amount, long covers) {
        talent(id, "Talent", rank, type, op, amount, covers);
    }

    private void talent(int id, String line, int rank, int type, int op, int amount, long covers) {
        modifier(id, type, op, amount, 0, covers);
        world.spells.rules.passives.put(id, new Passives.Row(line + ":3", rank, -1, 0, 0));
        p.spells.add(id);
        client.clear();
        run(100);
    }

    private void buff(int id, int op, int amount, long covers) {
        modifier(id, SpellModifiers.SPELLMOD_PCT, op, amount, 1, covers);
        p.spells.add(id);
    }

    private void modifier(int id, int type, int op, int amount, int casts, long covers) {
        spell(id, SpellEngine.EFFECT_APPLY_AURA, type, amount, 0, SELF, 0);
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, type, 1, 0, amount, amount, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, op, 0, 0);
        world.spells.rules.mods.put(id, casts, covers);
    }
}
