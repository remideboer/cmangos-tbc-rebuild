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
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-350 to 355: Spell Reflection sends the next spell back to whoever cast it. */
class ReflectionTest extends NpcScriptFixture {
    private static final int REFLECTION = 23920;
    private static final int FIREBALL = 99_381;
    private static final int POLYMORPH = 99_382;
    private static final int MORTAL_BLAST = 99_383;
    private static final int MAGIC = 1;
    private static final int SELF = 1;
    private static final int ENEMY = 6;
    private static final int REFLECT = 11;
    private static final int IMMUNE = 7;

    private Creature mage;

    @BeforeEach
    void spells() {
        put(REFLECTION, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_REFLECT_SPELLS, 100, SELF);
        world.spells.rules.procRules.putSpent(new ProcRules.Rule(REFLECTION, "Spell Reflection", 1, false,
                ProcRules.TAKE_HARMFUL_SPELL, 100, 1, 0, -1, 0,
                List.of(new ProcRules.Effect(AuraEngine.SPELL_AURA_REFLECT_SPELLS, 0, 0, 0L)), ProcRules.Event.NONE));
        put(FIREBALL, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 500, ENEMY);
        put(POLYMORPH, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CONFUSE, 1, ENEMY);
        put(MORTAL_BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 900_000, ENEMY);
        for (int spell : new int[] {FIREBALL, POLYMORPH, MORTAL_BLAST}) {
            world.spells.rules.reflection.put(spell, MAGIC, 0, 0);
        }
        mage = npc(MONSTER, 8);
    }

    private void put(int id, int effect, int aura, int amount, int target) {
        p.spells.add(id);
        world.spells.catalog.putTemplate(id, effect, aura, 4, 0, amount, amount, 40f, 0, 0, 0, 8_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    private void raise(Unit who) {
        world.creatureCast(mage, mage, REFLECTION);
        if (who == p) {
            mage.auras.clear();
            mage.answers.applyReflectSpells(100, false);
            client.castSpell(world, REFLECTION, 1, p.guid);
        }
        client.clear();
    }

    /** SMSG_SPELL_GO: nobody hit, one missed: {@code target}, by reflection. */
    private void assertReflected(int spell, long caster, long target, int result) {
        WowBuffer go = new WowBuffer(packets(Opcodes.SMSG_SPELL_GO).getFirst());
        go.getPackedGuid();
        assertEquals(caster, go.getPackedGuid());
        assertEquals(spell, go.getU32());
        go.getU16();
        go.getU32();
        assertEquals(0, go.getU8());
        assertEquals(1, go.getU8());
        assertEquals(target, go.getU64());
        assertEquals(REFLECT, go.getU8());
        assertEquals(result, go.getU8());
    }

    /** TP-SL34-350 */
    @Test
    void aBoltGoesBackOnceAndTheNextOneLands() {
        raise(p);
        int mine = p.health();
        int its = mage.health();
        world.creatureCast(mage, p, FIREBALL);
        assertReflected(FIREBALL, mage.guid, p.guid, 0);
        assertEquals(mine, p.health());
        assertEquals(its - 500, mage.health());
        WowBuffer log = new WowBuffer(packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).getFirst());
        assertEquals(mage.guid, log.getPackedGuid(), "the log shows the mage hit itself");
        assertEquals(mage.guid, log.getPackedGuid());
        assertFalse(client.saw(Opcodes.SMSG_SPELLLOGMISS));

        world.creatureCast(mage, p, FIREBALL);
        assertTrue(p.health() < mine, "at the same moment the second one lands");
        run(200);
        assertFalse(p.hasAura(REFLECTION));
    }

    /** TP-SL34-351 */
    @Test
    void aSheepSpellTurnsItsCasterIntoOne() {
        raise(p);
        world.creatureCast(mage, p, POLYMORPH);
        assertFalse(p.hasAura(POLYMORPH));
        assertTrue(mage.hasAura(POLYMORPH));
        assertTrue((mage.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_CONFUSED) != 0);
    }

    /** TP-SL34-352 */
    @Test
    void whatIsNoSpellOrMayNotBeReflectedLands() {
        world.spells.catalog.putTemplate(BOLT, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 4, 0, 20, 20, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(BOLT, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 0}, new int[] {ENEMY, 0, 0}, new int[3]));
        world.spells.rules.reflection.put(BOLT, 2, 0, 0);
        world.spells.rules.reflection.put(BOLT, MAGIC, 0x10, 0);
        world.spells.rules.reflection.put(BOLT, MAGIC, 0, 0x80);
        raise(p);
        int mine = p.health();
        world.creatureCast(mage, p, BOLT);
        assertTrue(p.health() < mine);
        run(200);
        assertTrue(p.hasAura(REFLECTION), "and the reflection waits on");
    }

    /** TP-SL34-353 */
    @Test
    void anEnemyThatDiesOfItsOwnSpellIsAKill() {
        raise(p);
        hit(mage);
        run(3_000);
        assertEquals(p.guid, mage.taggedBy);
        client.clear();
        world.creatureCast(mage, p, MORTAL_BLAST);
        assertFalse(mage.alive());
        assertTrue(p.alive());
        assertTrue(client.saw(Opcodes.SMSG_LOG_XPGAIN) || mage.corpseExpireAtMs > 0, "it is a corpse with an owner");
    }

    /** TP-SL34-354 */
    @Test
    void anEnemyReflectsTheSpellOfThePlayer() {
        raise(mage);
        int its = mage.health();
        int mine = p.health();
        client.castSpell(world, FIREBALL, 1, mage.guid);
        assertReflected(FIREBALL, p.guid, mage.guid, 0);
        assertEquals(its, mage.health());
        assertEquals(mine - 500, p.health());
        run(200);
        assertTrue(mage.inCombat, "it is an attack all the same");

        world.creatureCast(mage, mage, REFLECTION);
        client.castSpell(world, MORTAL_BLAST, 1, mage.guid);
        assertFalse(p.alive());
        assertEquals(p.guid, client.session().player().guid);
    }

    /** TP-SL34-355 */
    @Test
    void aCasterWhoIsImmuneTakesNothingOfItsOwnSpell() {
        raise(p);
        world.spells.rules.immunity.putCreature(mage.entry, 1 << 16, 0);
        world.spells.rules.immunity.putSpell(POLYMORPH, false, 17);
        world.creatureCast(mage, p, POLYMORPH);
        assertReflected(POLYMORPH, mage.guid, p.guid, IMMUNE);
        assertFalse(mage.hasAura(POLYMORPH));
        assertFalse(p.hasAura(POLYMORPH));
    }
}
