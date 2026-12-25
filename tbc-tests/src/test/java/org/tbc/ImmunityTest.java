package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.Exhaustion;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-310..320: Divine Shield, Blessing of Protection and Fear Ward stop what they are for, and nothing else. */
class ImmunityTest extends NpcScriptFixture {
    private static final int DIVINE_SHIELD = 99_201;
    private static final int PROTECTION = 99_202;
    private static final int BANISH = 99_203;
    private static final int FEAR_WARD = 99_204;
    private static final int FIREBALL = 99_211;
    private static final int FEAR = 99_212;
    private static final int HEAL = 99_213;
    private static final int BURN = 99_214;
    private static final int PHYSICAL = 1;
    private static final int FIRE = 4;
    private static final int ALL = 127;
    private static final int MECHANIC_FEAR = 5;
    private static final int MECHANIC_BANISH = 18;
    private static final int MECHANIC_SHIELD = 29;
    private static final int SELF = 1;
    private static final int ENEMY = 6;
    private static final int FRIEND = 21;

    @BeforeEach
    void spells() {
        immunity(DIVINE_SHIELD, ALL, MECHANIC_SHIELD, SELF);
        immunity(PROTECTION, PHYSICAL, MECHANIC_SHIELD, FRIEND);
        immunity(BANISH, ALL, MECHANIC_BANISH, ENEMY);
        put(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, FIRE, 20, 0, 0, ENEMY);
        put(FEAR, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_FEAR, 32, 0, 0, 0, ENEMY);
        world.spells.rules.immunity.putSpell(FEAR, false, MECHANIC_FEAR);
        put(HEAL, SpellEngine.EFFECT_HEAL, 0, 2, 100, 0, 0, FRIEND);
        put(BURN, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, FIRE, 30, 0, 1_000, ENEMY);
        put(BUFF, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 2, 50, 1, 0, FRIEND);
    }

    @Test
    void divineShieldStopsSwingsAndSpellsAndTheClientSaysImmune() {
        Creature c = npc(MONSTER, 2);
        world.engage(c, p);
        client.castSpell(world, DIVINE_SHIELD, 1, p.guid);
        client.clear();
        int health = p.health();
        world.creatureMeleeHit(c, p);
        assertEquals(health, p.health());
        assertEquals(Combat.VICTIM_IS_IMMUNE, victimState());
        world.creatureCast(c, p, FIREBALL);
        assertEquals(health, p.health());
        assertImmune(FIREBALL, c.guid, p.guid);
        assertTrue(packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).isEmpty());
        world.creatureCast(c, p, FEAR);
        assertFalse(p.hasAura(FEAR));
    }

    @Test
    void theShieldEndsAndTheBlowsLandAgain() {
        Creature c = npc(MONSTER, 2);
        client.castSpell(world, DIVINE_SHIELD, 1, p.guid);
        cancel(DIVINE_SHIELD);
        int health = p.health();
        world.creatureMeleeHit(c, p);
        assertTrue(p.health() < health);
        world.creatureCast(c, p, FEAR);
        assertTrue(p.hasAura(FEAR));
    }

    @Test
    void blessingOfProtectionStopsOnlyThePhysical() {
        Creature c = npc(MONSTER, 2);
        client.castSpell(world, PROTECTION, 1, p.guid);
        int health = p.health();
        world.creatureMeleeHit(c, p);
        assertEquals(health, p.health());
        world.creatureCast(c, p, FIREBALL);
        assertEquals(health - 20, p.health());
    }

    @Test
    void healsAndBlessingsStillReachWhoeverIsShielded() {
        client.castSpell(world, DIVINE_SHIELD, 1, p.guid);
        p.setHealth(1_000);
        client.castSpell(world, HEAL, 1, p.guid);
        assertTrue(p.health() > 1_000);
        client.castSpell(world, BUFF, 1, p.guid);
        assertTrue(p.hasAura(BUFF));
    }

    @Test
    void aBanishedEnemyCanBeNeitherHurtNorHealed() {
        Creature c = npc(MONSTER, 10);
        client.castSpell(world, BURN, 1, c.guid);
        client.castSpell(world, BANISH, 1, c.guid);
        assertTrue(c.hasAura(BANISH));
        c.setHealth(5_000);
        client.clear();
        run(1_500);
        assertEquals(5_000, c.health(), "what burned before does nothing now");
        WowBuffer tick = new WowBuffer(packets(Opcodes.SMSG_SPELLORDAMAGE_IMMUNE).getFirst());
        assertEquals(List.of(p.guid, c.guid), List.of(tick.getU64(), tick.getU64()));
        assertEquals(BURN, tick.getU32());
        client.castSpell(world, FIREBALL, 1, c.guid);
        assertImmune(FIREBALL, p.guid, c.guid);
        world.creatureCast(c, c, HEAL);
        assertEquals(5_000, c.health());
        world.spells.rules.immunity.putSpell(FIREBALL, true, 0);
        client.castSpell(world, FIREBALL, 1, c.guid);
        assertTrue(c.health() < 5_000, "a spell that no immunity stops");
    }

    /** TP-SL34-315: it takes the fear that comes, and any other spell leaves it alone. */
    @Test
    void fearWardIsSpentOnOneFear() {
        put(FEAR_WARD, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY, 2, 0, MECHANIC_FEAR, 0, FRIEND);
        world.spells.rules.procRules.putSpent(new ProcRules.Rule(FEAR_WARD, "Fear Ward", 1, false,
                ProcRules.TAKE_HARMFUL_SPELL, 100, 1, 0, -1, 0,
                List.of(new ProcRules.Effect(AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY, 0, 0, 0L)), ProcRules.Event.NONE));
        Creature c = npc(MONSTER, 3);
        client.castSpell(world, FEAR_WARD, 1, p.guid);
        world.creatureCast(c, p, FIREBALL);
        run(200);
        assertTrue(p.hasAura(FEAR_WARD));
        client.clear();
        world.creatureCast(c, p, FEAR);
        assertImmune(FEAR, c.guid, p.guid);
        assertFalse(p.hasAura(FEAR));
        run(200);
        assertFalse(p.hasAura(FEAR_WARD));
        world.creatureCast(c, p, FEAR);
        assertTrue(p.hasAura(FEAR));
    }

    /** TP-SL34-316: HostileRefManager::HandleSuppressed. */
    @Test
    void anEnemyLeavesTheShieldedForTheNextItHates() {
        WowClientDouble other = enter(new org.tbc.world.world.World.Account(2, "SECOND", new byte[40], 3, 1, "Win", "x86"),
                "Second", 1);
        Creature c = npc(MONSTER, 2);
        world.engage(c, p);
        c.threatManager.add(p, 1_000f);
        c.threatManager.add(other.session().player(), 10f);
        run(200);
        assertEquals(p.guid, c.victim);
        client.castSpell(world, DIVINE_SHIELD, 1, p.guid);
        run(200);
        assertEquals(other.session().player().guid, c.victim);
        c.threatManager.add(p, 500f);
        run(200);
        assertEquals(other.session().player().guid, c.victim, "however hard the shielded one hits");
        cancel(DIVINE_SHIELD);
        world.meleeHit(p, c);
        run(200);
        assertEquals(p.guid, c.victim);
    }

    /** TP-SL34-317: Stoneform ends a poison and keeps the next one off. */
    @Test
    void stoneformIsImmuneToPoison() {
        int stoneform = 99_205;
        int poison = 4;
        put(stoneform, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_DISPEL_IMMUNITY, 1, 0, poison, 0, SELF);
        world.spells.rules.immunity.putPurge(stoneform);
        world.spells.rules.immunity.putDispel(BURN, poison);
        Creature c = npc(MONSTER, 3);
        world.creatureCast(c, p, BURN);
        assertTrue(p.hasAura(BURN));
        client.castSpell(world, stoneform, 1, p.guid);
        assertFalse(p.hasAura(BURN));
        client.clear();
        world.creatureCast(c, p, BURN);
        assertFalse(p.hasAura(BURN));
        assertImmune(BURN, c.guid, p.guid);
        int health = p.health();
        world.creatureCast(c, p, FIREBALL);
        assertEquals(health - 20, p.health());
    }

    /** TP-SL34-318: Divine Shield brings Forbearance, and no second shield goes up while it lasts. */
    @Test
    void forbearanceKeepsTheNextShieldOff() {
        int forbearance = 25771;
        debuff(forbearance, 25);
        world.spells.rules.exhaustion.put(DIVINE_SHIELD, Exhaustion.FORBEARANCE, 0);
        world.spells.rules.exhaustion.put(PROTECTION, 0, Exhaustion.FORBEARANCE);
        client.castSpell(world, DIVINE_SHIELD, 1, p.guid);
        assertTrue(p.hasAura(DIVINE_SHIELD));
        assertTrue(p.hasAura(forbearance));
        int bit = 1 << Exhaustion.FORBEARANCE - 1;
        assertEquals(bit, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE) & bit, "greys the buttons");
        cancel(DIVINE_SHIELD);
        run(2_000);
        assertRefused(DIVINE_SHIELD, 0x14);
        assertRefused(PROTECTION, 0x6A);
        run(5_000);
        assertFalse(p.hasAura(forbearance));
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE) & bit);
        client.castSpell(world, PROTECTION, 1, p.guid);
        assertTrue(p.hasAura(PROTECTION));
    }

    /** TP-SL34-319: Power Word: Shield brings Weakened Soul, on the one it protects. */
    @Test
    void weakenedSoulIsOnTheShieldedNotOnThePriest() {
        int weakened = 6788;
        int shield = 99_206;
        debuff(weakened, 19);
        put(shield, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_ABSORB, 2, 50, ALL, 0, FRIEND);
        world.spells.rules.immunity.putSpell(shield, false, 19);
        world.spells.rules.exhaustion.put(shield, 0, Exhaustion.WEAKENED_SOUL);
        Player other = enter(new org.tbc.world.world.World.Account(2, "SECOND", new byte[40], 3, 1, "Win", "x86"),
                "Second", 1).session().player();
        client.castSpell(world, shield, 1, other.guid);
        assertTrue(other.hasAura(shield));
        assertTrue(other.hasAura(weakened));
        assertFalse(p.hasAura(weakened));
        run(2_000);
        client.castSpell(world, shield, 1, p.guid);
        assertTrue(p.hasAura(shield), "somebody else can have one");
    }

    /** TP-SL34-320 */
    @Test
    void aSecondBandageDoesNothingForAMinute() {
        int recently = 11196;
        debuff(recently, Exhaustion.MECHANIC_BANDAGE);
        world.spells.rules.immunity.putSpell(HEAL, false, Exhaustion.MECHANIC_BANDAGE);
        world.spells.rules.exhaustion.putBandage(HEAL);
        p.setHealth(1_000);
        client.castSpell(world, HEAL, 1, p.guid);
        assertTrue(p.hasAura(recently));
        int bandaged = p.health();
        assertTrue(bandaged > 1_000);
        client.clear();
        client.castSpell(world, HEAL, 1, p.guid);
        assertEquals(bandaged, p.health());
        assertImmune(HEAL, p.guid, p.guid);
    }

    /** Six seconds long, and Divine Shield does not stop it. */
    private void debuff(int id, int mechanic) {
        world.spells.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY, 2, 0, 0, 0,
                40f, 0, 0, 0, 6_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, mechanic, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0x24000000, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {25, 0, 0}, new int[3]));
        world.spells.rules.immunity.putSpell(id, true, mechanic);
    }

    /** SMSG_CAST_RESULT: spell, reason. */
    private void assertRefused(int spell, int why) {
        client.clear();
        client.castSpell(world, spell, 1, p.guid);
        WowBuffer result = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        assertEquals(spell, result.getU32());
        assertEquals(why, result.getU8());
        assertFalse(p.hasAura(spell));
    }

    private void cancel(int spell) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(spell);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, b.array());
        assertFalse(p.hasAura(spell));
    }

    private void immunity(int id, int schools, int mechanic, int target) {
        put(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY, 2, 0, schools, 0, target);
        world.spells.rules.immunity.putSpell(id, false, mechanic);
    }

    private void put(int id, int effect, int aura, int school, int amount, int misc, int everyMs, int target) {
        p.spells.add(id);
        world.spells.putTemplate(id, effect, aura, school, 0, amount, amount, 40f, 0, 0, 0, 12_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0, everyMs, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    /** The last SMSG_ATTACKERSTATEUPDATE. */
    private int victimState() {
        WowBuffer b = new WowBuffer(packets(Opcodes.SMSG_ATTACKERSTATEUPDATE).getLast());
        b.getU32();
        b.getPackedGuid();
        b.getPackedGuid();
        assertEquals(0, b.getU32());
        b.getU8();
        for (int i = 0; i < 5; i++) {
            b.getU32();
        }
        return b.getU32();
    }

    private void assertImmune(int spell, long caster, long target) {
        WowBuffer miss = new WowBuffer(packets(Opcodes.SMSG_SPELLLOGMISS).getLast());
        assertEquals(spell, miss.getU32());
        assertEquals(caster, miss.getU64());
        miss.getU8();
        assertEquals(1, miss.getU32());
        assertEquals(target, miss.getU64());
        assertEquals(SpellEngine.SPELL_MISS_IMMUNE, miss.getU8());
    }
}
