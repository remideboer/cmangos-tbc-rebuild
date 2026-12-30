package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** Find Minerals / Track Beasts must push the minimap mask, not only the in-memory bit. */
class TrackAuraValuesTest {
    private static final int MINERAL_BIT = 1 << (3 - 1);
    private static final int HERB_BIT = 1 << (2 - 1);
    private static final int BEAST_BIT = 1 << (1 - 1);
    /** Spell.dbc Find Herbs. */
    private static final int FIND_HERBS = 2383;

    @Test
    void castWhenFindMineralsShouldPushTrackResourcesAndClearOnUnapply() {
        SpellEngine eng = SpellEngine.alwaysHit();
        Player p = player();
        p.spells.add(SpellEngine.FIND_MINERALS);
        List<Captured> sent = new ArrayList<>();
        eng.cast(p, new GameMap(0, 0), 0, SpellEngine.FIND_MINERALS, 1, new WowBuffer(new byte[4]),
                (op, payload) -> sent.add(new Captured(op, payload)));
        assertEquals(MINERAL_BIT, trackField(sent, p.guid, UpdateFields.PLAYER_TRACK_RESOURCES));
        sent.clear();
        AuraRemoval.unapply(eng, p, SpellEngine.FIND_MINERALS);
        AuraRemoval.sendValues(eng, p, SpellEngine.FIND_MINERALS, (op, payload) -> sent.add(new Captured(op, payload)));
        assertEquals(0, trackField(sent, p.guid, UpdateFields.PLAYER_TRACK_RESOURCES));
    }

    @Test
    void castWhenFindHerbsAndTrackBeastsShouldPushTheirMasks() {
        SpellEngine eng = SpellEngine.alwaysHit();
        eng.catalog.putTemplate(FIND_HERBS, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_TRACK_RESOURCES,
                0, 0, 0, 0, 0f, 0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 2, 0, 0);
        Player p = player();
        p.spells.add(FIND_HERBS);
        p.spells.add(SpellEngine.TRACK_BEASTS);
        List<Captured> sent = new ArrayList<>();
        eng.cast(p, new GameMap(0, 0), 0, FIND_HERBS, 1, new WowBuffer(new byte[4]),
                (op, payload) -> sent.add(new Captured(op, payload)));
        assertEquals(HERB_BIT, trackField(sent, p.guid, UpdateFields.PLAYER_TRACK_RESOURCES));
        sent.clear();
        eng.cast(p, new GameMap(0, 0), 2_000, SpellEngine.TRACK_BEASTS, 1, new WowBuffer(new byte[4]),
                (op, payload) -> sent.add(new Captured(op, payload)));
        assertEquals(BEAST_BIT, trackField(sent, p.guid, UpdateFields.PLAYER_TRACK_CREATURES));
    }

    private static Player player() {
        Player p = new Player();
        p.setHealth(100);
        p.guid = 42;
        return p;
    }

    private static int trackField(List<Captured> sent, long guid, int field) {
        for (Captured c : sent) {
            byte[] raw = inflate(c.opcode, c.payload);
            Integer v = decodeValuesField(raw, guid, field);
            if (v != null) {
                return v;
            }
        }
        assertNotNull(null, "values field " + field);
        return 0;
    }

    private static byte[] inflate(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT || payload == null || payload.length < 4) {
            return null;
        }
        int size = u32le(payload, 0);
        byte[] out = new byte[size];
        Inflater inf = new Inflater();
        inf.setInput(payload, 4, payload.length - 4);
        try {
            inf.inflate(out);
        } catch (DataFormatException e) {
            return null;
        } finally {
            inf.end();
        }
        return out;
    }

    private static int u32le(byte[] raw, int at) {
        return (raw[at] & 0xFF) | ((raw[at + 1] & 0xFF) << 8)
                | ((raw[at + 2] & 0xFF) << 16) | ((raw[at + 3] & 0xFF) << 24);
    }

    private static Integer decodeValuesField(byte[] raw, long guid, int field) {
        if (raw == null || raw.length < 8) {
            return null;
        }
        WowBuffer b = new WowBuffer(raw);
        int blocks = b.getU32();
        if (blocks <= 0 || blocks > 8) {
            return null;
        }
        b.getU8();
        for (int i = 0; i < blocks && b.remaining() > 0; i++) {
            if (b.getU8() != UpdateBuilder.UPDATETYPE_VALUES) {
                return null;
            }
            long seen = b.getPackedGuid();
            int nblocks = b.getU8();
            int[] mask = new int[nblocks];
            for (int k = 0; k < nblocks; k++) {
                mask[k] = b.getU32();
            }
            Integer value = null;
            for (int f = 0; f < nblocks * 32 && b.remaining() >= 4; f++) {
                if ((mask[f / 32] & (1 << (f % 32))) != 0) {
                    int v = b.getU32();
                    if (f == field && seen == guid) {
                        value = v;
                    }
                }
            }
            if (value != null) {
                return value;
            }
        }
        return null;
    }

    private record Captured(int opcode, byte[] payload) {}
}
