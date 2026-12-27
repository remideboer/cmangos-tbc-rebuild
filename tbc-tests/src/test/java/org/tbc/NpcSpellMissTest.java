package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-309 (D-35): the player hears of a creature's spell that missed. */
class NpcSpellMissTest extends NpcScriptFixture {
    @TempDir
    Path dir;

    /** With the dice of the real server. */
    @Override
    World create() {
        try {
            Path conf = Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void everyBoltShowsAsDamageOrAsAMiss() {
        Creature c = npc(MONSTER, 3);
        int missed = 0;
        for (int i = 0; i < 400; i++) {
            int health = p.health();
            client.clear();
            world.creatureCast(c, p, BOLT);
            boolean hurt = p.health() < health;
            assertEquals(hurt ? 1 : 0, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size());
            assertEquals(hurt ? 0 : 1, SpellGo.missed(client, BOLT, p.guid) == SpellEngine.SPELL_MISS_RESIST ? 1 : 0);
            assertTrue(packets(Opcodes.SMSG_SPELLLOGMISS).isEmpty(), "the client takes that for a damage shield");
            // TP-SL34-796 (D-57): without a target the client launches no missile, and then it logs no miss either.
            assertEquals(p.guid, SpellGo.all(client).getFirst().aimedAt());
            assertEquals(p.guid, startsAt());
            if (!hurt) {
                missed++;
            }
        }
        assertTrue(missed > 0 && missed < 100, "about 4 in 100");
    }

    /** The unit in the target block of SMSG_SPELL_START, or 0. */
    private long startsAt() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_START));
        b.getPackedGuid();
        b.getPackedGuid();
        b.getU32();
        b.getU8();
        b.getU16();
        b.getU32();
        return (b.getU32() & 0x2) != 0 ? b.getPackedGuid() : 0;
    }
}
