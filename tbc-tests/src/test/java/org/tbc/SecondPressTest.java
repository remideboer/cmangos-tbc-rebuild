package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-30: pressing a button while a cast bar runs must not start the cast again. */
class SecondPressTest extends NpcScriptFixture {
    private static final int SLOW = 990_930;
    private static final int QUICK = 990_931;
    private static final int CAST_MS = 3_000;
    private static final int SPELL_IN_PROGRESS = 0x64;

    @Test
    void theBarRunsOnWhenTheSameSpellIsPressedAgain() {
        spell(SLOW, SpellEngine.EFFECT_HEAL, 0, 100, CAST_MS);
        p.spells.add(SLOW);
        client.castSpell(world, SLOW, 1, p.guid);
        run(2_000);
        client.clear();

        client.castSpell(world, SLOW, 2, p.guid);

        assertEquals(SPELL_IN_PROGRESS, reason());
        assertFalse(client.saw(Opcodes.SMSG_SPELL_START));
        run(1_100);
        assertEquals(1, packets(Opcodes.SMSG_SPELL_GO).size(), "three seconds after the first press");
    }

    @Test
    void anotherSpellDoesNotReplaceTheOneThatRuns() {
        spell(SLOW, SpellEngine.EFFECT_HEAL, 0, 100, CAST_MS);
        spell(QUICK, SpellEngine.EFFECT_HEAL, 0, 100);
        p.spells.add(SLOW);
        p.spells.add(QUICK);
        client.castSpell(world, SLOW, 1, p.guid);
        run(500);
        client.clear();

        client.castSpell(world, QUICK, 2, p.guid);

        assertEquals(SPELL_IN_PROGRESS, reason());
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        run(2_600);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        client.clear();
        client.castSpell(world, QUICK, 3, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO), "the bar is over");
    }

    private int reason() {
        byte[] refused = client.payload(Opcodes.SMSG_CAST_RESULT);
        return refused.length < 5 ? 0 : refused[4] & 0xFF;
    }
}
