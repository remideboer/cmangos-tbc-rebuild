package org.tbc.world.session;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** A chest spawn beside the player is created with the template display and type. */
class RevealGameObjectTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int DISPLAY = 269;
    private static final int ENTRY = 1618;

    @Test
    void revealNearbyWhenChestSpawnBesidePlayerShouldCreateWithTemplateDisplayAndType() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player p = sink.session.player();
        float ox = p.x;
        float oy = p.y;
        p.relocate(20000f, 20000f, 50f, 0f);
        GameMap map = world.map(p.mapId, p.instanceId);
        map.reindex(p, ox, oy);
        int[] data = new int[24];
        world.objectMgr.gameObjects.put(ENTRY, new GameObjectTemplate(
                ENTRY, GameObjectUse.TYPE_CHEST, DISPLAY, "Peacebloom", "", "", "", data, 1f));
        GameObject go = world.objectMgr.spawnGameObject(
                new Spawn(77, ENTRY, p.mapId, p.x + 2f, p.y, p.z, 0f));
        map.add(go);
        sink.payloads.clear();
        sink.session.revealNearby(world);
        int[] values = gameObjectValues(sink.payloads, go.guid);
        assertNotNull(values, "chest create");
        assertEquals(DISPLAY, values[UpdateFields.GAMEOBJECT_DISPLAYID]);
        assertEquals(GameObjectUse.TYPE_CHEST, values[UpdateFields.GAMEOBJECT_TYPE_ID]);
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Herbalist", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.session = s;
        return sink;
    }

    private static int[] gameObjectValues(List<byte[]> payloads, long guid) {
        for (byte[] raw : payloads) {
            int[] values = gameObjectValues(raw, guid);
            if (values != null) {
                return values;
            }
        }
        return null;
    }

    private static int[] gameObjectValues(byte[] update, long guid) {
        if (update == null || update.length < 6) {
            return null;
        }
        WowBuffer b = new WowBuffer(update);
        int blocks = b.getU32();
        if (blocks <= 0 || blocks > 64) {
            return null;
        }
        b.getU8();
        for (int i = 0; i < blocks && b.remaining() > 0; i++) {
            int updateType = b.getU8();
            if (updateType != 2 && updateType != 3) {
                return null;
            }
            long seen = b.getPackedGuid();
            int typeId = b.getU8();
            int flags = b.getU8();
            if ((flags & 0x40) != 0 && (flags & 0x20) == 0) {
                b.getFloat();
                b.getFloat();
                b.getFloat();
                b.getFloat();
            }
            if ((flags & 0x08) != 0) {
                b.getU32();
            }
            if ((flags & 0x10) != 0) {
                b.getU32();
            }
            int nblocks = b.getU8();
            int[] mask = new int[nblocks];
            for (int m = 0; m < nblocks; m++) {
                mask[m] = b.getU32();
            }
            int[] values = new int[nblocks * 32];
            for (int f = 0; f < values.length; f++) {
                if ((mask[f / 32] & (1 << (f % 32))) != 0) {
                    values[f] = b.getU32();
                }
            }
            if (seen == guid && typeId == GameObject.TYPEID_GAMEOBJECT) {
                return values;
            }
        }
        return null;
    }

    private static final class Sink implements PacketSink {
        final List<byte[]> payloads = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            byte[] raw = updatePayload(opcode, payload);
            if (raw != null) {
                payloads.add(raw);
            }
        }

        @Override
        public void close() {
        }
    }

    private static byte[] updatePayload(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT || payload == null || payload.length < 4) {
            return null;
        }
        int size = (payload[0] & 0xFF) | ((payload[1] & 0xFF) << 8)
                | ((payload[2] & 0xFF) << 16) | ((payload[3] & 0xFF) << 24);
        if (size <= 0 || size > 1_000_000) {
            return null;
        }
        try {
            Inflater inflater = new Inflater();
            inflater.setInput(payload, 4, payload.length - 4);
            byte[] out = new byte[size];
            inflater.inflate(out);
            inflater.end();
            return out;
        } catch (Exception e) {
            return null;
        }
    }
}
