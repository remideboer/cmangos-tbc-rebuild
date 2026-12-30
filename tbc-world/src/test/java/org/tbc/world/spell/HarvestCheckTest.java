package org.tbc.world.spell;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/** Disenchant without an item to take apart ends before the cast bar. */
class HarvestCheckTest {
    private static final int DISENCHANT = 13_262;

    @Test
    void disenchantingNothingIsRefusedWithAReason() {
        World world = World.inMemory();
        Player p = new Player();
        p.setHealth(100);
        p.spells.add(DISENCHANT);
        world.spells.catalog.putTemplate(DISENCHANT, SpellEngine.EFFECT_DISENCHANT, 0, 0, 0, 0, 0, 0f, 3_000, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        List<Integer> opcodes = new ArrayList<>();
        List<byte[]> payloads = new ArrayList<>();
        boolean started = world.spells.cast(p, world.map(0, 0), 0, DISENCHANT, 1, new WowBuffer(new byte[4]),
                (opcode, payload) -> {
                    opcodes.add(opcode);
                    payloads.add(payload);
                });
        assertFalse(started);
        assertEquals(List.of(Opcodes.SMSG_CAST_RESULT), opcodes);
        assertEquals(Harvest.SPELL_FAILED_CANT_BE_DISENCHANTED, payloads.get(0)[4]);
    }
}
