package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.spell.SpellTraits;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-420 to 429: talents and buffs whose answer only the server knows, and what answers a tick. */
class DummyProcsTest extends NpcScriptFixture {
    private static final int FOE = 6;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int PARTY = 20;
    private static final int FIRE = 4;
    private static final int SHADOW = 32;
    private static final int MANA = 0;
    private static final int DOT = 70_700;
    private static final int HOT = 70_701;
    private static final int MEND = 70_702;
    private static final int IGNITE = 11119;
    private static final int IGNITE_BURNS = 12654;
    private static final int ELEMENTS = 29074;
    private static final int ELEMENTS_MANA = 29077;
    private static final int ABSORPTION = 29441;
    private static final int ABSORPTION_MANA = 29442;
    private static final int COMBUSTION = 11129;
    private static final int COMBUSTION_BONUS = 28682;
    private static final int SECOND_WIND = 29834;
    private static final int SECOND_WIND_RAGE = 29841;
    private static final int NIGHTFALL = 18094;
    private static final int SHADOW_TRANCE = 17941;
    private static final int EMBRACE = 15286;
    private static final int EMBRACE_HEALS = 15290;
    private static final int TOUCH = 34914;
    private static final int TOUCH_MANA = 34919;
    private static final int ATTUNEMENT = 31785;
    private static final int ATTUNED = 31786;
    private static final int SWEEPING = 12328;
    private static final int SECOND_BLADE = 12723;
    private static final int RETALIATION = 20230;
    private static final int RETALIATES = 20240;
    private static final int MECHANIC_STUN = 12;
    private static final int CAN_PROC_FROM_PROCS = 0x04000000;
    private static final long[] ANY = new long[3];

    private Creature foe;

    @BeforeEach
    void target() {
        foe = enemy();
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 200, FOE, 0);
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 100);
        p.spells.add(BOLT);
    }

    private Creature enemy() {
        Creature c = npc(MONSTER, 3);
        c.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        c.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        return c;
    }

    /** TP-SL34-420 */
    @Test
    void igniteBurnsForAPartOfACriticalHitAndRolls() {
        dot(IGNITE_BURNS, FIRE, 1, 4_000, 2_000);
        talent(IGNITE, ProcRules.DEAL_HARMFUL_SPELL, 1, event(FIRE, ProcRules.CRIT));
        bolt();
        assertFalse(foe.hasAura(IGNITE_BURNS), "an ordinary hit");
        alwaysCrit();
        int before = foe.health();
        bolt();
        int crit = before - foe.health();
        assertTrue(crit > 200);
        assertTrue(foe.hasAura(IGNITE_BURNS));
        int struck = foe.health();
        run(2_100);
        int tick = struck - foe.health();
        assertEquals(crit * 4 / 100, tick);
        client.castSpell(world, BOLT, 1, foe.guid);
        struck = foe.health();
        run(2_100);
        assertEquals(tick + tick / 2, struck - foe.health(), "one tick of the first was left, over two new ones");
    }

    /** TP-SL34-421 */
    @Test
    void aCriticalFireSpellPaysAPartOfItsManaBack() {
        world.spells.catalog.putTemplate(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 50, 20, 20, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        spell(ELEMENTS_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 64, 1, SELF, MANA);
        talent(ELEMENTS, ProcRules.DEAL_HARMFUL_SPELL, 10, event(20, ProcRules.CRIT));
        alwaysCrit();
        bolt();
        assertEquals(100 - 50 + 5, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertTrue(client.saw(Opcodes.SMSG_SPELLENERGIZELOG));
    }

    /** TP-SL34-422 */
    @Test
    void combustionGrowsWithEveryHitAndEndsAfterThreeCriticalOnes() {
        world.spells.rules.put(BOLT, new SpellRules.Row(3, 1L, 0, 1f, 0f, 1, 0));
        world.spells.catalog.putTemplate(COMBUSTION, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, FIRE, 0, 0, 0,
                0f, 0, 0, 0, -1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.catalog.putTemplate(COMBUSTION_BONUS, SpellEngine.EFFECT_APPLY_AURA, 107, FIRE, 0, 10, 10, 0f, 0, 0, 0, -1,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 7, 0, 0);
        world.spells.rules.enchants.putStackLimit(COMBUSTION_BONUS, 10);
        world.spells.rules.mods.put(COMBUSTION_BONUS, 0, 1L);
        world.spells.rules.put(COMBUSTION_BONUS, new SpellRules.Row(3, 0L, 0, 1f, 0f, 1, 0));
        targets(COMBUSTION, SELF);
        targets(COMBUSTION_BONUS, SELF);
        ProcRules.Rule rule = new ProcRules.Rule(COMBUSTION, "Combustion:3", 0, false, ProcRules.DEAL_HARMFUL_SPELL, 100,
                3, 0, -1, 0, List.of(new ProcRules.Effect(4, 0, 0, 0L)),
                new ProcRules.Event(0, 3, new long[] {1L, 0, 0}, 0, 0, 0f, 0f, 0));
        world.spells.rules.procRules.put(rule);
        world.spells.rules.procRules.putSpent(rule);
        p.spells.add(COMBUSTION);
        world.spells.rules.traits.put(BOLT, new SpellTraits.Trait(1, 0, 0, 0));
        p.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 2, 85f);
        client.castSpell(world, COMBUSTION, 1, p.guid);
        for (int hit = 1; hit <= 5; hit++) {
            assertTrue(p.hasAura(COMBUSTION), "hit " + hit);
            int before = foe.health();
            bolt();
            assertEquals(hit >= 3, before - foe.health() > 250, "ten percent more for each hit, so the third is critical");
            assertEquals(hit, stacks(COMBUSTION_BONUS));
            run(1_600);
        }
        assertFalse(p.hasAura(COMBUSTION), "three critical hits");
        assertFalse(p.hasAura(COMBUSTION_BONUS));
        int before = foe.health();
        bolt();
        assertTrue(before - foe.health() < 250);
    }

    /** TP-SL34-423 */
    @Test
    void secondWindAnswersAStunButNoOtherSpell() {
        spell(SECOND_WIND_RAGE, SpellEngine.EFFECT_ENERGIZE, 0, 1, 20, SELF, MANA);
        talent(SECOND_WIND, ProcRules.TAKE_HARMFUL_SPELL, 0, event(127, 0x10000));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(0, casts(p, SECOND_WIND_RAGE));
        world.spells.rules.immunity.putSpell(BOLT, false, MECHANIC_STUN);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(1, casts(p, SECOND_WIND_RAGE));
    }

    /** TP-SL34-424 */
    @Test
    void aSpellThatIsResistedGivesTheMageMana() {
        spell(ABSORPTION_MANA, SpellEngine.EFFECT_ENERGIZE, 0, 1, 1, SELF, MANA);
        talent(ABSORPTION, ProcRules.TAKE_HARMFUL_SPELL, 5, event(127, ProcRules.RESIST));
        world.engage(foe, p);
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(0, casts(p, ABSORPTION_MANA), "it landed");
        world.spells.rules.resists.put(BOLT, 1, 1, 0, 0, 0);
        spell(BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_DEBUFF_RESISTANCE, 1, 200, SELF, 1);
        world.spells.apply(p, p, world.spells.catalog.info(BUFF));
        new CreatureCasts(world, map).cast(foe, p, BOLT);
        assertEquals(150, mana(p));
    }

    /** TP-SL34-425 */
    @Test
    void aTickOfCorruptionBringsShadowTranceForOneCast() {
        dot(DOT, SHADOW, 40, 12_000, 3_000);
        world.spells.rules.put(DOT, new SpellRules.Row(5, 2L, 0, 1f, 0f, 1, 0));
        spell(SHADOW_TRANCE, SpellEngine.EFFECT_APPLY_AURA, 108, SHADOW, -100, SELF, 10);
        world.spells.rules.mods.put(SHADOW_TRANCE, 0, 1L);
        world.spells.rules.put(SHADOW_TRANCE, new SpellRules.Row(5, 0L, 0, 1f, 0f, 1, 0));
        world.spells.rules.put(BOLT, new SpellRules.Row(5, 1L, 0, 1f, 0f, 1, 0));
        talent(NIGHTFALL, ProcRules.DEAL_HARMFUL_SPELL | ProcRules.DEAL_PERIODIC, 0,
                new ProcRules.Event(0, 5, new long[] {2L, 0, 0}, 0, 0, 0f, 0f, 0));
        p.spells.add(DOT);
        client.castSpell(world, DOT, 1, foe.guid);
        AuraRemoval.cancel(p, SHADOW_TRANCE);
        AuraRemoval.unapply(world.spells, p, SHADOW_TRANCE);
        run(3_100);
        assertTrue(p.hasAura(SHADOW_TRANCE));
        bolt();
        run(200);
        assertFalse(p.hasAura(SHADOW_TRANCE), "the next cast uses it up");
    }

    /** TP-SL34-426 */
    @Test
    void theShadowDamageOfThePriestHealsAndRestoresTheParty() {
        Player ally = enter(new World.Account(2, "ALLY", new byte[40], 3, 1, "Win", "x86"), "Ally", 1)
                .session().player();
        ally.x = p.x + 5;
        ally.setHealth(500);
        ally.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        ally.setInt(UpdateFields.UNIT_FIELD_POWER1, 0);
        Group group = new Group();
        group.members.addAll(List.of(p, ally));
        p.group = group;
        ally.group = group;
        p.setHealth(500);
        dummy(EMBRACE, 15);
        dummy(TOUCH, 5);
        spell(EMBRACE_HEALS, SpellEngine.EFFECT_HEAL, 0, SHADOW, 1, PARTY, 0);
        spell(TOUCH_MANA, SpellEngine.EFFECT_ENERGIZE, 0, SHADOW, 1, PARTY, MANA);
        foe.auras.add(new Unit.Aura(EMBRACE, 0, 1, 0, 0, 0, 0, p.guid));
        foe.auras.add(new Unit.Aura(TOUCH, 0, 1, 0, 0, 0, 0, p.guid));
        bolt();
        assertEquals(500, ally.health(), "fire");
        spell(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, SHADOW, 200, FOE, 0);
        run(1_600);
        int mine = p.health();
        bolt();
        assertEquals(530, ally.health());
        assertEquals(mine + 30, p.health());
        assertEquals(10, mana(ally));
        dot(DOT, SHADOW, 100, 12_000, 3_000);
        p.spells.add(DOT);
        run(1_600);
        client.castSpell(world, DOT, 1, foe.guid);
        int before = ally.health();
        run(3_100);
        assertTrue(ally.health() >= before + 15, "a tick counts too");
        assertEquals(15, mana(ally));
    }

    /** TP-SL34-427 */
    @Test
    void whoIsHealedByAnotherGainsManaForWhatFitted() {
        spell(ATTUNED, SpellEngine.EFFECT_ENERGIZE, 0, 1, 0, SELF, MANA);
        spell(MEND, SpellEngine.EFFECT_HEAL, 0, 2, 500, FRIEND, 0);
        world.spells.catalog.putTemplate(HOT, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 2, 0, 100, 100,
                100f, 0, 0, 0, 12_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
        targets(HOT, FRIEND);
        passive(ATTUNEMENT, ProcRules.TAKE_HELPFUL_SPELL | ProcRules.TAKE_HELPFUL_ABILITY | ProcRules.TAKE_PERIODIC, 8,
                event(127, 0x40003));
        p.setHealth(p.maxHealth() - 300);
        p.spells.add(MEND);
        Creature healer = npc(35, 3);
        new CreatureCasts(world, map).cast(healer, p, MEND);
        assertEquals(p.maxHealth(), p.health());
        assertEquals(100 + 24, mana(p), "eight percent of 300");
        p.setHealth(p.maxHealth() - 300);
        client.castSpell(world, MEND, 1, p.guid);
        assertEquals(100 + 24, mana(p), "not for a heal of its own");
        p.setHealth(1_000);
        new CreatureCasts(world, map).cast(healer, p, HOT);
        run(3_100);
        assertEquals(100 + 24 + 8, mana(p));
    }

    /** TP-SL34-428 */
    @Test
    void sweepingStrikesHitsASecondEnemyAndCountsOnlyThen() {
        spell(SECOND_BLADE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 1, FOE, 0);
        ProcRules.Rule rule = buff(SWEEPING, ProcRules.DEAL_SWING | ProcRules.DEAL_ABILITY, 2);
        assertNull(p.charges.get(SWEEPING));
        world.meleeHit(p, foe);
        assertEquals(0, casts(p, SECOND_BLADE), "nobody else is near");
        Creature other = enemy();
        int before = foe.health();
        client.clear();
        world.meleeHit(p, foe);
        int blow = before - foe.health();
        assertTrue(blow > 0);
        assertEquals(blow, other.maxHealth() - other.health());
        assertTrue(other.inCombat, "it fights back");
        assertTrue(p.hasAura(SWEEPING));
        other.setHealth(1);
        world.meleeHit(p, foe);
        assertFalse(other.alive());
        assertTrue(client.saw(Opcodes.SMSG_PARTYKILLLOG));
        run(200);
        assertFalse(p.hasAura(rule.id()), "both blows are spent");
    }

    /** TP-SL34-429 */
    @Test
    void retaliationAnswersOnlyWhatComesFromTheFront() {
        spell(RETALIATES, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 40, FOE, 0);
        buff(RETALIATION, ProcRules.TAKE_SWING | ProcRules.TAKE_ABILITY, 30);
        world.engage(foe, p);
        p.o = org.tbc.world.combat.MeleeReach.angleTo(p.x, p.y, foe.x, foe.y);
        world.creatureMeleeHit(foe, p);
        assertEquals(1, casts(p, RETALIATES));
        p.o += (float) Math.PI;
        world.creatureMeleeHit(foe, p);
        assertEquals(1, casts(p, RETALIATES), "from behind");
    }

    private void bolt() {
        client.castSpell(world, BOLT, 1, foe.guid);
    }

    private void alwaysCrit() {
        world.spells.rules.traits.put(BOLT, new SpellTraits.Trait(1, 0, 0, 0));
        for (int school = 0; school < 7; school++) {
            p.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + school, 200f);
        }
        run(1_600);
    }

    private static int mana(Unit who) {
        return who.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }

    private int stacks(int spell) {
        return p.auras.stream().filter(a -> a.spellId() == spell).mapToInt(Unit.Aura::stacks).sum();
    }

    private static ProcRules.Event event(int school, int ex) {
        return new ProcRules.Event(school, 0, ANY, 0, ex, 0f, 0f, 0);
    }

    private void talent(int id, int flags, int amount, ProcRules.Event event) {
        passive(id, flags, amount, event);
        p.spells.add(id);
    }

    private void passive(int id, int flags, int amount, ProcRules.Event event) {
        world.spells.rules.procRules.put(new ProcRules.Rule(id, "line " + id, 1, true, flags, 100, 0,
                CAN_PROC_FROM_PROCS, -1, 0, List.of(new ProcRules.Effect(4, 0, amount, 0L)), event));
        if (!p.spells.contains(id)) {
            p.spells.add(id);
        }
    }

    private ProcRules.Rule buff(int id, int flags, int charges) {
        ProcRules.Rule rule = new ProcRules.Rule(id, "line " + id, 0, false, flags, 100, charges, 0, -1, 0,
                List.of(new ProcRules.Effect(4, 0, 0, 0L)), ProcRules.Event.NONE);
        world.spells.rules.procRules.put(rule);
        world.spells.rules.procRules.putSpent(rule);
        spell(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, SELF, 0);
        p.spells.add(id);
        client.castSpell(world, id, 1, p.guid);
        return rule;
    }

    private void dummy(int id, int amount) {
        spell(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, SHADOW, amount, FOE, 0);
    }

    private void dot(int id, int school, int amount, int lasts, int every) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, school, 0,
                amount, amount, 100f, 0, 0, 0, lasts, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, every, 0, 0);
        targets(id, FOE);
    }

    private void spell(int id, int effect, int aura, int school, int amount, int target, int misc) {
        world.spells.catalog.putTemplate(id, effect, aura, school, 0, amount, amount, 100f, 0, 0, 0, 10_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        targets(id, target);
    }

    private void targets(int id, int target) {
        SpellInfo sp = world.spells.catalog.info(id);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {sp.effect(), 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private long casts(Unit who, int spell) {
        return packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).filter(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == who.guid && b.getU32() == spell;
        }).count();
    }
}
