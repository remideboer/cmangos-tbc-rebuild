package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.function.BiConsumer;

/** SMSG_CAST_RESULT encoding — spell.md extras for REQUIRES_SPELL_FOCUS / REAGENTS. */
final class SpellCastFail {

    private SpellCastFail() {
    }

    static void send(BiConsumer<Integer, byte[]> send, int spellId, int result, int castCount) {
        send(send, spellId, result, castCount, 0);
    }

    static void send(BiConsumer<Integer, byte[]> send, int spellId, int result, int castCount, int extra) {
        if (result == SpellEngine.SPELL_CAST_OK) {
            return;
        }
        WowBuffer b = new WowBuffer(20);
        b.putU32(spellId);
        b.putU8(result);
        b.putU8(castCount);
        if (result == SpellEngine.SPELL_FAILED_REQUIRES_SPELL_FOCUS
                || result == SpellEngine.SPELL_FAILED_REAGENTS) {
            b.putU32(extra);
        }
        send.accept(Opcodes.SMSG_CAST_RESULT, b.array());
    }
}
