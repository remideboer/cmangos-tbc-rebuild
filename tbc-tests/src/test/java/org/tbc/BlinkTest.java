package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.Leaps;
import org.tbc.world.spell.SpellEngine;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-191: Blink moves the mage in its client, not only its mana. */
class BlinkTest extends NpcScriptFixture {
    private static final int LEAP = 990_911;
    private static final int AHEAD = 55;

    private void blink(int target) {
        spell(LEAP, SpellEngine.EFFECT_LEAP, 0, 0);
        world.spells.rules.leaps.put(LEAP, new Leaps.Row(target, 20f));
        p.spells.add(LEAP);
        client.castSpell(world, LEAP, 1, p.guid);
    }

    @Test
    void theClientMovesTwentyYardsAhead() {
        float x = p.x;
        float y = p.y;
        client.heartbeat(world, x, y, p.z, (float) Math.PI / 2);
        client.clear();

        blink(AHEAD);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertFalse(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK), "first the end of the spell, then the jump");
        run(100);

        WowBuffer ack = new WowBuffer(client.payload(Opcodes.MSG_MOVE_TELEPORT_ACK));
        assertEquals(p.guid, ack.getPackedGuid());
        ack.getU32();
        MovementInfo to = MovementInfo.readC2s(ack);
        assertEquals(x, to.x, 0.01f);
        assertEquals(y + 20, to.y, 0.01f);
        assertEquals(Math.PI / 2, to.o, 0.01f);
        assertEquals(y + 20, p.y, 0.01f);
    }

    @Test
    void theOtherJumpsOfTheGameGoBackLeftAndRight() {
        Map.of(48, new float[] {-20, 0}, 49, new float[] {0, 20}, 50, new float[] {0, -20}).forEach((target, way) -> {
            float x = p.x;
            float y = p.y;
            client.heartbeat(world, x, y, p.z, 0f);
            world.advanceMs(5_000);
            blink(target);
            run(100);
            assertEquals(x + way[0], p.x, 0.01f);
            assertEquals(y + way[1], p.y, 0.01f);
        });
    }

    @Test
    void anEnemyThatBlinksIsSeenInItsNewPlace() {
        Creature mage = npc(MONSTER, 30f);
        spell(LEAP, SpellEngine.EFFECT_LEAP, 0, 0);
        world.spells.rules.leaps.put(LEAP, new Leaps.Row(47, 10f));
        float x = mage.x;

        world.spells.apply(mage, mage, world.spells.catalog.info(LEAP));
        run(100);

        WowBuffer seen = new WowBuffer(client.payload(Opcodes.MSG_MOVE_TELEPORT));
        assertEquals(mage.guid, seen.getPackedGuid());
        assertEquals(x - 10, MovementInfo.readC2s(seen).x, 0.01f);
    }
}
