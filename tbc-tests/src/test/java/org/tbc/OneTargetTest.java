package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-393: Polymorph and the like lie on one target at a time. */
class OneTargetTest extends NpcScriptFixture {
    private static final int SHEEP = 70_700;
    private static final int PIG = 70_701;
    private static final int MARK = 70_702;
    private static final int WARLOCK_FEAR = 70_703;
    private static final int MAGE = 3;
    private static final int HUNTER = 9;
    private static final int ENEMY = 6;

    private Creature first;
    private Creature second;

    @BeforeEach
    void spells() {
        curse(SHEEP, MAGE, 0x1000000L);
        curse(PIG, MAGE, 0x1000000L);
        curse(MARK, HUNTER, 0x400L);
        curse(WARLOCK_FEAR, 5, 0x400L);
        for (int spell : new int[] {SHEEP, PIG, MARK, WARLOCK_FEAR}) {
            world.spells.rules.oneTarget.put(spell);
        }
        first = npc(MONSTER, 6);
        second = npc(MONSTER, 9);
    }

    private void curse(int id, int family, long flags) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_CONFUSE, 1, 0, 1, 1, 40f,
                0, 0, 0, 30_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {ENEMY, 0, 0}, new int[3]));
        world.spells.rules.put(id, new SpellRules.Row(family, flags, 0, 1f, 0f, 1, 0));
        p.spells.add(id);
    }

    private static boolean confused(Creature c) {
        return (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & 0x400000) != 0;
    }

    @Test
    void theSecondSheepFreesTheFirst() {
        client.castSpell(world, SHEEP, 1, first.guid);
        assertTrue(confused(first));
        int icon = UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(first, SHEEP);
        client.clear();
        client.castSpell(world, SHEEP, 1, second.guid);
        assertFalse(first.hasAura(SHEEP));
        assertFalse(confused(first), "it can fight again");
        assertTrue(second.hasAura(SHEEP));
        assertEquals(0, client.valuesField(first.guid, icon), "its icon is gone");
    }

    @Test
    void aPigCountsAsASheepAndOtherSpellsDoNot() {
        client.castSpell(world, SHEEP, 1, first.guid);
        client.castSpell(world, MARK, 1, second.guid);
        client.castSpell(world, WARLOCK_FEAR, 1, first.guid);
        assertTrue(first.hasAura(SHEEP));
        assertTrue(second.hasAura(MARK));
        assertTrue(first.hasAura(WARLOCK_FEAR), "same bits, other class");
        client.castSpell(world, PIG, 1, second.guid);
        assertFalse(first.hasAura(SHEEP));
        assertTrue(second.hasAura(PIG));
        assertTrue(second.hasAura(MARK));
    }

    @Test
    void theSameTargetAgainKeepsItAndAnotherCasterIsLeftAlone() {
        Creature mage = npc(MONSTER, 12);
        world.spells.apply(mage, first, world.spells.catalog.info(SHEEP), world.nowMs());
        client.castSpell(world, SHEEP, 1, second.guid);
        assertTrue(first.hasAura(SHEEP), "that of the other mage");
        client.castSpell(world, SHEEP, 1, second.guid);
        assertTrue(second.hasAura(SHEEP));
    }
}
