package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/** Packets of spells cast by a script. Spell::cast sends the outer SMSG_SPELL_GO first, so they wait. */
final class CastWire {
    private record Packet(boolean toSet, int opcode, byte[] payload) {
    }

    private final List<Packet> held = new ArrayList<>();

    /** Only the caster's client. */
    void own(int opcode, byte[] payload) {
        held.add(new Packet(false, opcode, payload));
    }

    /** Everyone in range, the caster included. */
    void toSet(int opcode, byte[] payload) {
        held.add(new Packet(true, opcode, payload));
    }

    void flush(BiConsumer<Integer, byte[]> own, BiConsumer<Integer, byte[]> toSet) {
        for (Packet p : held) {
            (p.toSet() ? toSet : own).accept(p.opcode(), p.payload());
        }
        held.clear();
    }
}
