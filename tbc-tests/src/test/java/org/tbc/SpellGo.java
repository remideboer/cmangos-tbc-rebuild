package org.tbc;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** SMSG_SPELL_GO as the client reads it. Its miss list is where an ordinary miss gets into the combat log. */
record SpellGo(long caster, int spell, List<Long> hits, Map<Long, Integer> misses, int mask, long aimedAt) {
    private static final int REFLECT = 11;
    private static final int UNIT = 0x2;

    static SpellGo read(byte[] packet) {
        WowBuffer b = new WowBuffer(packet);
        b.getPackedGuid();
        long caster = b.getPackedGuid();
        int spell = b.getU32();
        b.getU16();
        b.getU32();
        List<Long> hits = IntStream.range(0, b.getU8()).mapToObj(i -> b.getU64()).toList();
        Map<Long, Integer> misses = new LinkedHashMap<>();
        int missed = b.getU8();
        for (int i = 0; i < missed; i++) {
            long target = b.getU64();
            int why = b.getU8();
            misses.put(target, why);
            if (why == REFLECT) {
                b.getU8();
            }
        }
        int mask = b.getU32();
        return new SpellGo(caster, spell, hits, misses, mask, (mask & UNIT) != 0 ? b.getPackedGuid() : 0);
    }

    static List<SpellGo> all(WowClientDouble client) {
        return IntStream.range(0, client.opcodes.size()).filter(i -> client.opcodes.get(i) == Opcodes.SMSG_SPELL_GO)
                .mapToObj(client.payloads::get).map(SpellGo::read).toList();
    }

    /** Why the last {@code spell} that missed did not land on {@code target}; 0 when none missed. */
    static int missed(WowClientDouble client, int spell, long target) {
        return all(client).stream().filter(go -> go.spell == spell && go.misses.containsKey(target))
                .mapToInt(go -> go.misses.get(target)).reduce(0, (first, last) -> last);
    }

    /** Why the last spell that missed did not land, whatever it was. */
    static int missed(WowClientDouble client) {
        return all(client).stream().flatMap(go -> go.misses.values().stream()).reduce(0, (first, last) -> last);
    }
}
