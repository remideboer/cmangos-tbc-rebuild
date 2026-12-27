package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class MountsTest {
    @Test
    void castWhenMountedShouldFailWithNotMounted() {
        SpellEngine eng = new SpellEngine();
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1;
        p.level = 1;
        p.spells.add(SpellEngine.SPELL_STEALTH);
        p.mount(2402, true);
        List<byte[]> sent = new ArrayList<>();
        assertFalse(eng.cast(p, null, 1_000, SpellEngine.SPELL_STEALTH, 1, new WowBuffer(new byte[4]),
                (op, payload) -> sent.add(payload)));
        WowBuffer fail = new WowBuffer(sent.getFirst());
        assertEquals(SpellEngine.SPELL_STEALTH, fail.getU32());
        assertEquals(Mounts.SPELL_FAILED_NOT_MOUNTED, fail.getU8());
    }
}
