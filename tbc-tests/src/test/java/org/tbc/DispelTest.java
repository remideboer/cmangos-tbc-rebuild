package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-405 to 408: a dispel, a cure and Spellsteal take what they are for, and nothing else. */
class DispelTest extends NpcScriptFixture {
    private static final int STANCE = 2457;
    private static final int DISPEL_MAGIC = 72_001;
    private static final int CURE_POISON = 72_002;
    private static final int TREMOR = 72_003;
    private static final int SPELLSTEAL = 72_004;
    private static final int SHOUT = 72_010;
    private static final int FORTITUDE = 72_011;
    private static final int WEAKENED = 72_012;
    private static final int VENOM = 72_013;
    private static final int FEAR = 72_014;
    private static final int MAGIC = 1;
    private static final int POISON = 4;
    private static final int MECHANIC_FEAR = 5;
    private static final int MISC_ARMOR = 1;
    private static final int FRIEND = 21;
    private static final int ENEMY = 6;

    private Creature enemy;

    @BeforeEach
    void spells() {
        enemy = npc(MONSTER, 8);
        cure(DISPEL_MAGIC, SpellEngine.EFFECT_DISPEL, MAGIC);
        cure(CURE_POISON, SpellEngine.EFFECT_DISPEL, POISON);
        cure(TREMOR, SpellEngine.EFFECT_DISPEL_MECHANIC, MECHANIC_FEAR);
        cure(SPELLSTEAL, SpellEngine.EFFECT_STEAL_BENEFICIAL_BUFF, MAGIC);
        aura(SHOUT, 30, 0, FRIEND);
        aura(FORTITUDE, 40, MAGIC, FRIEND);
        aura(WEAKENED, -10, MAGIC, ENEMY);
        aura(VENOM, -20, POISON, ENEMY);
        aura(FEAR, -5, MAGIC, ENEMY);
        world.spells.rules.immunity.putSpell(FEAR, false, MECHANIC_FEAR);
    }

    private void cure(int id, int effect, int misc) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, 0, 1, 1, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        p.spells.add(id);
    }

    private void aura(int id, int amount, int dispel, int target) {
        int aura = SpellEngine.EFFECT_APPLY_AURA;
        world.spells.catalog.putTemplate(id, aura, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 1, 0, amount, amount, 40f, 0, 0, 0,
                60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, MISC_ARMOR, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {aura, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.immunity.putDispel(id, dispel);
    }

    private void wear(Unit caster, Unit target, int... spells) {
        for (int spell : spells) {
            world.spells.apply(caster, target, world.spells.catalog.info(spell), world.nowMs());
        }
    }

    private static List<Integer> worn(Unit unit) {
        return unit.auras.stream().map(Unit.Aura::spellId).filter(spell -> spell != STANCE).sorted().toList();
    }

    private int armor() {
        return p.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
    }

    @Test
    void dispelMagicTakesTheCurseOfAFriendAndLeavesTheBuffs() {
        wear(p, p, SHOUT, FORTITUDE);
        int buffed = armor();
        wear(enemy, p, WEAKENED, VENOM);
        int icon = UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(p, WEAKENED);
        client.clear();
        client.castSpell(world, DISPEL_MAGIC, 1, p.guid);
        assertEquals(List.of(SHOUT, FORTITUDE, VENOM), worn(p));
        assertEquals(0, client.valuesField(p.guid, icon), "the icon goes away");
        WowBuffer log = new WowBuffer(client.payload(Opcodes.SMSG_SPELLDISPELLOG));
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(p.guid, log.getPackedGuid());
        assertEquals(DISPEL_MAGIC, log.getU32());
        assertEquals(0, log.getU8());
        assertEquals(1, log.getU32());
        assertEquals(WEAKENED, log.getU32());

        client.castSpell(world, CURE_POISON, 1, p.guid);
        assertEquals(List.of(SHOUT, FORTITUDE), worn(p));
        assertEquals(buffed, armor());
        client.clear();
        client.castSpell(world, DISPEL_MAGIC, 1, p.guid);
        assertEquals(List.of(SHOUT, FORTITUDE), worn(p), "nothing left to dispel");
        assertFalse(client.saw(Opcodes.SMSG_SPELLDISPELLOG));
    }

    @Test
    void dispelMagicTakesTheBuffOfAnEnemyAndLeavesOurDebuffs() {
        wear(enemy, enemy, SHOUT, FORTITUDE);
        wear(p, enemy, WEAKENED);
        client.castSpell(world, DISPEL_MAGIC, 1, enemy.guid);
        assertEquals(List.of(SHOUT, WEAKENED), worn(enemy));
    }

    @Test
    void aCureOfAMechanicEndsFearWithWhatItDid() {
        int bare = armor();
        wear(enemy, p, WEAKENED, FEAR);
        client.castSpell(world, TREMOR, 1, p.guid);
        assertEquals(List.of(WEAKENED), worn(p));
        assertEquals(bare - 10, armor());
    }

    @Test
    void spellstealTakesABuffAndGivesItForTwoMinutesAtMost() {
        int bare = armor();
        wear(enemy, enemy, SHOUT, FORTITUDE);
        wear(p, enemy, WEAKENED);
        client.clear();
        client.castSpell(world, SPELLSTEAL, 1, enemy.guid);
        assertEquals(List.of(SHOUT, WEAKENED), worn(enemy));
        assertEquals(List.of(FORTITUDE), worn(p));
        assertEquals(bare + 40, armor());
        assertTrue(client.saw(Opcodes.SMSG_SPELLSTEALLOG));
        run(61_000);
        assertEquals(List.of(), worn(p));
    }
}
