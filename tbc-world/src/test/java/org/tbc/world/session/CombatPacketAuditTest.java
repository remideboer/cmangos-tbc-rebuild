package org.tbc.world.session;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatPacketAuditTest {
    private static final long PET = 0xF140000000000002L;
    private static final long MOB = 0xF130000006000010L;

    @AfterEach
    void reset() {
        CombatPacketAudit.setClientSpells(Set.of());
    }

    @Test
    void refsReadSpellAndGuidsForEveryCombatLogLayout() {
        assertRefs(Opcodes.SMSG_SPELL_START, start(PET, 635), 635, PET, 0);
        assertRefs(Opcodes.SMSG_SPELL_GO, go(PET, MOB, 133, 1), 133, PET, MOB);
        assertRefs(Opcodes.SMSG_SPELL_GO, go(PET, MOB, 133, 0), 133, PET, 0);
        for (int op : new int[] {Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, Opcodes.SMSG_PERIODICAURALOG,
                Opcodes.SMSG_SPELLHEALLOG, Opcodes.SMSG_SPELLENERGIZELOG}) {
            assertRefs(op, targetCaster(MOB, PET, 1978), 1978, PET, MOB);
        }
        assertRefs(Opcodes.SMSG_SPELLLOGMISS, miss(133, PET, MOB, 1), 133, PET, MOB);
        assertRefs(Opcodes.SMSG_SPELLLOGMISS, miss(133, PET, MOB, 0), 133, PET, 0);
        for (int op : new int[] {Opcodes.SMSG_SPELLLOGEXECUTE, Opcodes.SMSG_SPELL_FAILURE,
                Opcodes.SMSG_SPELL_FAILED_OTHER}) {
            assertRefs(op, casterSpell(PET, 6603), 6603, PET, 0);
        }
        WowBuffer melee = new WowBuffer(32);
        melee.putU32(2);
        melee.putPackedGuid(PET);
        melee.putPackedGuid(MOB);
        assertRefs(Opcodes.SMSG_ATTACKERSTATEUPDATE, melee.array(), 0, PET, MOB);
        WowBuffer kill = new WowBuffer(16);
        kill.putU64(1L);
        kill.putU64(MOB);
        assertRefs(Opcodes.SMSG_PARTYKILLLOG, kill.array(), 0, 1L, MOB);
        assertNull(CombatPacketAudit.refs(Opcodes.SMSG_MONSTER_MOVE, new byte[16]));
        assertNull(CombatPacketAudit.refs(Opcodes.SMSG_SPELL_GO, null));
        assertNull(CombatPacketAudit.refs(Opcodes.SMSG_SPELL_GO, new byte[] {(byte) 0xFF}));
    }

    @Test
    void unknownSpellIsCountedAndWarnedOnceKnownSpellIsNot() {
        CombatPacketAudit.setClientSpells(Set.of(635));

        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELL_GO, go(PET, MOB, 635, 1), true);
        assertEquals(0, CombatPacketAudit.unknownSent());

        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELL_GO, go(PET, MOB, 99999, 1), true);
        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELL_GO, go(PET, MOB, 99999, 1), false);
        assertEquals(2, CombatPacketAudit.unknownSent());
        CombatPacketAudit.onSend(null, Opcodes.SMSG_MONSTER_MOVE, new byte[8], true);
        CombatPacketAudit.onSend(null, Opcodes.SMSG_PARTYKILLLOG, new byte[16], true);
        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELL_GO, go(MOB, MOB, 635, 1), true);
        assertEquals(2, CombatPacketAudit.unknownSent());
    }

    @Test
    void petGuidWithoutPetNumberIsCountedReferenceGuidIsNot() {
        long ok = 0xF14000237C00237CL;
        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, targetCaster(MOB, ok, 133), false);
        assertEquals(0, CombatPacketAudit.petWithoutNumber());

        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, targetCaster(MOB, PET, 133), false);
        CombatPacketAudit.onSend(null, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, targetCaster(PET, MOB, 133), true);
        assertEquals(2, CombatPacketAudit.petWithoutNumber());
        assertTrue(CombatPacketAudit.petGuidWithoutNumber(PET));
        assertFalse(CombatPacketAudit.petGuidWithoutNumber(ok));
        assertFalse(CombatPacketAudit.petGuidWithoutNumber(MOB));
    }

    @Test
    void guardOffWithoutSpellDbc() {
        assertTrue(CombatPacketAudit.isClientSpell(123456));
        assertEquals(0, CombatPacketAudit.loadSpellDbc(null));
        assertEquals(0, CombatPacketAudit.loadSpellDbc(Path.of("no-such", "Spell.dbc")));
    }

    @Test
    void loadSpellDbcReadsIdColumn(@TempDir Path dir) throws Exception {
        Path dbc = dir.resolve("Spell.dbc");
        Files.write(dbc, wdbc(new int[] {6603, 635}));
        assertEquals(2, CombatPacketAudit.loadSpellDbc(dbc));
        assertTrue(CombatPacketAudit.isClientSpell(635));
        assertFalse(CombatPacketAudit.isClientSpell(99999));

        Path bad = dir.resolve("Bad.dbc");
        Files.write(bad, new byte[] {1, 2, 3});
        assertEquals(0, CombatPacketAudit.loadSpellDbc(bad));
    }

    @Test
    void petGuidAndHex() {
        assertTrue(CombatPacketAudit.isPet(PET));
        assertFalse(CombatPacketAudit.isPet(MOB));
        assertEquals("0AFF", CombatPacketAudit.hex(new byte[] {0x0A, (byte) 0xFF}));
        assertTrue(CombatPacketAudit.hex(new byte[200]).endsWith(".."));
    }

    private static void assertRefs(int op, byte[] p, int spell, long src, long dst) {
        CombatPacketAudit.Refs r = CombatPacketAudit.refs(op, p);
        assertEquals(new CombatPacketAudit.Refs(spell, src, dst), r, Opcodes.name(op));
    }

    private static byte[] start(long caster, int spell) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spell);
        b.putU8(0);
        b.putU16(2);
        b.putU32(1500);
        return b.array();
    }

    private static byte[] go(long caster, long target, int spell, int hits) {
        WowBuffer b = new WowBuffer(48);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spell);
        b.putU16(0x100);
        b.putU32(1);
        b.putU8(hits);
        if (hits > 0) {
            b.putU64(target);
        }
        b.putU8(0);
        return b.array();
    }

    private static byte[] targetCaster(long target, long caster, int spell) {
        WowBuffer b = new WowBuffer(32);
        b.putPackedGuid(target);
        b.putPackedGuid(caster);
        b.putU32(spell);
        b.putU32(10);
        return b.array();
    }

    private static byte[] miss(int spell, long caster, long target, int count) {
        WowBuffer b = new WowBuffer(32);
        b.putU32(spell);
        b.putU64(caster);
        b.putU8(0);
        b.putU32(count);
        if (count > 0) {
            b.putU64(target);
            b.putU8(1);
        }
        return b.array();
    }

    private static byte[] casterSpell(long caster, int spell) {
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(caster);
        b.putU32(spell);
        b.putU8(0);
        return b.array();
    }

    private static byte[] wdbc(int[] ids) {
        ByteBuffer b = ByteBuffer.allocate(20 + ids.length * 4 + 1).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0x43424457).putInt(ids.length).putInt(1).putInt(4).putInt(1);
        for (int id : ids) {
            b.putInt(id);
        }
        b.put((byte) 0);
        return b.array();
    }
}
