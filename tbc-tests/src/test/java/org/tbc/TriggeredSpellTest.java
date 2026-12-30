package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellImmunity;
import org.tbc.world.spell.SpellRules;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-150: a spell that triggers a second one, as spell_template stores it (effect 64). */
class TriggeredSpellTest extends NpcScriptFixture {
    private static final int FIRST = 99_501;
    private static final int SECOND = 99_502;
    private static final int THIRD = 99_503;
    private static final int STEALTH_3 = 1786;
    private static final int OFFHAND_ONLY = 0x01000000;

    @Test
    void theStunOfTheSecondSpellLandsAndShowsItsOwnIcon() {
        Creature foe = npc(MONSTER, 3f);
        spell(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 1);
        first(SpellEngine.EFFECT_SCHOOL_DAMAGE, 5, SECOND);

        client.castSpell(world, FIRST, 1, foe.guid);

        assertTrue(wears(foe, SECOND));
        List<byte[]> go = packets(Opcodes.SMSG_SPELL_GO);
        assertEquals(List.of(FIRST, SECOND), go.stream().map(TriggeredSpellTest::spellOfGo).toList());
        assertEquals(SECOND, client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_AURA + slot(foe)));
    }

    /** Shadowburn: the mark comes first, the damage of effect 2 still shows. */
    @Test
    void damageAfterTheTriggerShowsInTheCombatLog() {
        Creature foe = npc(MONSTER, 3f);
        spell(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1);
        world.spells.catalog.putTemplate(FIRST, SpellEngine.EFFECT_TRIGGER_SPELL, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40, 40, 0, 0, 0, 0, 0, 0, SECOND, 0, 0);
        p.spells.add(FIRST);

        client.castSpell(world, FIRST, 1, foe.guid);

        assertEquals(HEALTH - 40, foe.health());
        assertEquals(1, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
        assertEquals(HEALTH - 40, client.valuesField(foe.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(wears(foe, SECOND));
    }

    /** Bloodrage: the second spell goes to the caster and keeps giving rage. */
    @Test
    void aSecondSpellForTheCasterStaysWithTheCaster() {
        Creature foe = npc(MONSTER, 3f);
        spell(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 30);
        targets(SECOND, 1);
        first(SpellEngine.EFFECT_SCHOOL_DAMAGE, 5, SECOND);

        client.castSpell(world, FIRST, 1, foe.guid);

        assertTrue(wears(p, SECOND));
        assertFalse(wears(foe, SECOND));
    }

    /** Whirlwind and Mutilate strike with the other hand only when it holds a weapon. */
    @Test
    void theOffhandHalfNeedsAnOffhandWeapon() {
        Creature foe = npc(MONSTER, 3f);
        spell(SECOND, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 30);
        world.spells.rules.putAbility(SECOND, new SpellRules.Ability(false, 0, 0, 0, OFFHAND_ONLY, 2, 0, false));
        first(SpellEngine.EFFECT_DUMMY, 0, SECOND);

        client.castSpell(world, FIRST, 1, foe.guid);
        assertEquals(HEALTH, foe.health());

        Item knife = new Item(99_600L, 99_600);
        knife.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        knife.itemClass = 2;
        p.items.put(99_600, knife);
        client.castSpell(world, FIRST, 2, foe.guid);
        assertEquals(HEALTH - 30, foe.health());
    }

    /** The second spell may trigger a third, but never itself. */
    @Test
    void aChainEnds() {
        Creature foe = npc(MONSTER, 3f);
        spell(THIRD, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 7);
        trigger(SECOND, SpellEngine.EFFECT_TRIGGER_SPELL, 0, SECOND, THIRD);
        first(SpellEngine.EFFECT_DUMMY, 0, SECOND);

        client.castSpell(world, FIRST, 1, foe.guid);

        assertEquals(HEALTH - 7, foe.health());
        assertEquals(List.of(FIRST, SECOND, THIRD),
                packets(Opcodes.SMSG_SPELL_GO).stream().map(TriggeredSpellTest::spellOfGo).toList());
    }

    /** VanishRogue: the rogue ends up in the highest Stealth it knows, although that one is on cooldown. */
    @Test
    void vanishStealthsTheRogue() {
        spell(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1);
        spell(STEALTH_3, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 1);
        first(SpellEngine.EFFECT_DUMMY, 0, SECOND);
        world.spells.rules.put(FIRST, new SpellRules.Row(8, 0x800L, 0, 1f, 0f, 0, 0));
        p.spells.addAll(List.of(SpellEngine.SPELL_STEALTH, STEALTH_3));

        client.castSpell(world, FIRST, 1, p.guid);

        assertTrue(wears(p, STEALTH_3));
        assertFalse(wears(p, SpellEngine.SPELL_STEALTH));
        assertEquals(1, packets(Opcodes.SMSG_SPELL_GO).stream().filter(g -> spellOfGo(g) == STEALTH_3).count());
    }

    @Test
    void anEnemyCastsItsSecondSpellToo() {
        spell(SECOND, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 11);
        trigger(FIRST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 5, SECOND, 0);
        Creature foe = npc(MONSTER, 3f, row(EventAi.EVENT_TIMER_IN_COMBAT, 1, 0, 0, 60_000, 60_000,
                act(EventAi.ACTION_CAST, FIRST, 1, 0)));
        world.engage(foe, p);
        client.clear();
        run(1_000);

        assertEquals(List.of(FIRST, SECOND), packets(Opcodes.SMSG_SPELL_GO).stream().map(TriggeredSpellTest::spellOfGo)
                .filter(s -> s == FIRST || s == SECOND).toList());
    }

    /** Shadowstep: the third effect is a speed buff for the rogue. */
    @Test
    void anExtraEffectForTheCasterStaysWithTheCaster() {
        Creature foe = npc(MONSTER, 3f);
        world.spells.catalog.putTemplate(FIRST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 5, 5, 100f, 0, 0, 0, 3_000,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 30, 30, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(FIRST, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_SCHOOL_DAMAGE, SpellEngine.EFFECT_APPLY_AURA, 0}, new int[] {6, 1, 0},
                new int[3]));
        p.spells.add(FIRST);

        client.castSpell(world, FIRST, 1, foe.guid);

        assertTrue(wears(p, FIRST));
        assertFalse(wears(foe, FIRST));
    }

    /** Moonkin Form: its crit aura leaves with the form. */
    @Test
    void theAuraOfAFormEndsWithTheForm() {
        spell(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 30);
        trigger(FIRST, SpellEngine.EFFECT_APPLY_AURA, 0, SECOND, 0, AuraEngine.SPELL_AURA_MOD_SHAPESHIFT);
        p.spells.add(FIRST);
        client.castSpell(world, FIRST, 1, p.guid);
        assertTrue(wears(p, SECOND));
        client.clear();

        WowBuffer cancel = new WowBuffer(4);
        cancel.putU32(FIRST);
        client.handle(world, Opcodes.CMSG_CANCEL_AURA, cancel.array());

        assertFalse(wears(p, SECOND));
        assertFalse(wears(p, FIRST));
        assertEquals(-1, slotOf(p, SECOND));
    }

    /** Cloak of Shadows: the second spell makes the rogue immune for a moment and takes magic debuffs away. */
    @Test
    void anImmunityEndsTheDebuffsOfItsSchools() {
        int slow = 99_504;
        int bleed = 99_505;
        int curse = 99_506;
        for (int debuff : new int[] {slow, bleed, curse}) {
            world.spells.catalog.putTemplate(debuff, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE,
                    debuff == bleed ? 1 : 16, 0, -5, -5, 100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0);
            targets(debuff, 6);
            world.spells.apply(npc(MONSTER, 3f), p, world.spells.catalog.info(debuff), world.nowMs());
        }
        world.spells.rules.immunity.putSpell(curse, true, 0);
        world.spells.catalog.putTemplate(SECOND, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_SCHOOL_IMMUNITY, 1, 0, 0,
                0, 0f, 0, 0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 126, 0, 0);
        targets(SECOND, 1);
        world.spells.rules.immunity.putPurge(SECOND);
        first(SpellEngine.EFFECT_DUMMY, 0, SECOND);

        client.castSpell(world, FIRST, 1, p.guid);

        assertFalse(wears(p, slow));
        assertTrue(wears(p, bleed));
        assertTrue(wears(p, curse), "no immunity stops this one");
    }

    /** Vanish and Blessing of Freedom end a root, whatever its school. */
    @Test
    void aMechanicImmunityEndsRoots() {
        int root = 99_504;
        int other = 99_505;
        spell(root, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 1);
        spell(other, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1);
        world.spells.rules.immunity.putSpell(root, false, 7);
        world.spells.rules.immunity.putSpell(other, false, 0, new SpellImmunity.Effect(6, 22, 11));
        Creature foe = npc(MONSTER, 3f);
        for (int aura : new int[] {AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY,
                AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY_MASK}) {
            world.spells.apply(foe, p, world.spells.catalog.info(root), world.nowMs());
            world.spells.apply(foe, p, world.spells.catalog.info(other), world.nowMs());
            assertTrue(p.rooted());
            int misc = aura == AuraEngine.SPELL_AURA_MECHANIC_IMMUNITY ? 7 : 1 << 6;
            world.spells.catalog.putTemplate(SECOND, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, 0, 0, 0f, 0, 0, 0, 1_000,
                    0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
            world.spells.rules.immunity.putPurge(SECOND);
            first(SpellEngine.EFFECT_DUMMY, 0, SECOND);
            client.castSpell(world, FIRST, 1, p.guid);
            assertFalse(p.rooted());
            assertTrue(wears(p, other));
        }
    }

    private void first(int effect, int amount, int triggered) {
        trigger(FIRST, effect, amount, triggered, 0);
        p.spells.add(FIRST);
    }

    private void trigger(int id, int effect, int amount, int second, int third) {
        trigger(id, effect, amount, second, third, 0);
    }

    private void trigger(int id, int effect, int amount, int second, int third, int aura) {
        world.spells.catalog.putTemplate(id, effect, aura, 1, 0, amount, amount, 100f, 0, 0, 0, 0,
                SpellEngine.EFFECT_TRIGGER_SPELL, 0, 0, 0, third == 0 ? 0 : SpellEngine.EFFECT_TRIGGER_SPELL, 0, 0, 0,
                0, 0, effect == SpellEngine.EFFECT_TRIGGER_SPELL ? second : 0, second, third);
    }

    private void targets(int spell, int who) {
        world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {who, 0, 0}, new int[3]));
    }

    private static boolean wears(Unit unit, int spell) {
        return unit.auras.stream().anyMatch(a -> a.spellId() == spell);
    }

    private static int spellOfGo(byte[] go) {
        WowBuffer b = new WowBuffer(go);
        b.getPackedGuid();
        b.getPackedGuid();
        return b.getU32();
    }

    private static int slot(Unit unit) {
        return slotOf(unit, SECOND);
    }

    private static int slotOf(Unit unit, int spell) {
        for (int i = 0; i < 56; i++) {
            if (unit.getInt(UpdateFields.UNIT_FIELD_AURA + i) == spell) {
                return i;
            }
        }
        return -1;
    }
}
