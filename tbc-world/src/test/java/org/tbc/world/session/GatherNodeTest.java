package org.tbc.world.session;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.Locks;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Herb Gathering on a chest uses the template loot id and then the node respawns. */
class GatherNodeTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    /** Spell.dbc Herb Gathering. */
    private static final int HERB_GATHERING = 2366;
    private static final int LOOT_ID = 1618;
    private static final int ENTRY = 1618;

    @Test
    void castWhenHerbalismAndNodeBesidePlayerShouldLootThenRespawn() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player p = sink.session.player();
        p.skills.learnSkill(Content.SKILL_HERBALISM, 1, 75, 1);
        p.spells.add(HERB_GATHERING);
        world.spells.catalog.putTemplate(HERB_GATHERING, SpellEngine.EFFECT_OPEN_LOCK, 0, 0, 0, 0, 0, 5f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, Locks.LOCKTYPE_HERBALISM, 0, 0);
        float ox = p.x;
        float oy = p.y;
        p.relocate(20000f, 20000f, 50f, 0f);
        GameMap map = world.map(p.mapId, p.instanceId);
        map.reindex(p, ox, oy);
        int[] data = new int[24];
        data[1] = LOOT_ID;
        data[3] = 1;
        world.objectMgr.gameObjects.put(ENTRY, new GameObjectTemplate(
                ENTRY, GameObjectUse.TYPE_CHEST, 269, "Peacebloom", "", "", "", data, 1f));
        world.objectMgr.gameObjectLoot.put(LOOT_ID, List.of(
                new LootRow(Content.ITEM_REFRESHING_SPRING_WATER, 100f, 1, 1)));
        GameObject go = world.objectMgr.spawnGameObject(
                new Spawn(77, ENTRY, p.mapId, p.x + 2f, p.y, p.z, 0f));
        go.respawnDelayMs = 1000;
        map.add(go);
        sink.payloads.clear();
        WowBuffer cast = new WowBuffer(32);
        cast.putU32(HERB_GATHERING);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.GAMEOBJECT);
        cast.putPackedGuid(go.guid);
        sink.session.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
        byte[] loot = sink.payload(Opcodes.SMSG_LOOT_RESPONSE);
        assertNotNull(loot, "gather loot");
        WowBuffer b = new WowBuffer(loot);
        assertEquals(go.guid, b.getU64());
        assertEquals(2, b.getU8());
        b.getU32();
        assertEquals(1, b.getU8());
        b.getU8();
        assertEquals(Content.ITEM_REFRESHING_SPRING_WATER, b.getU32());
        assertEquals(2, p.skills.skillValue(Content.SKILL_HERBALISM));
        WowBuffer release = new WowBuffer(8);
        release.putU64(go.guid);
        sink.session.handle(world, Opcodes.CMSG_LOOT_RELEASE, release.array());
        assertTrue(go.spawned, "the herb is still in it");
        WowBuffer take = new WowBuffer(1);
        take.putU8(0);
        p.lootGuid = go.guid;
        sink.session.handle(world, Opcodes.CMSG_AUTOSTORE_LOOT_ITEM, take.array());
        release = new WowBuffer(8);
        release.putU64(go.guid);
        sink.session.handle(world, Opcodes.CMSG_LOOT_RELEASE, release.array());
        assertFalse(go.spawned);
        assertTrue(sink.opcodes.contains(Opcodes.SMSG_DESTROY_OBJECT));
        world.advanceMs(go.respawnDelayMs + 5);
        int before = sink.payloads.size();
        world.tick(1);
        assertTrue(go.spawned);
        assertNotNull(updateFor(sink, before, go.guid), "respawned node create");
    }

    @Test
    void castWhenHerbalismMissingShouldNotOpenTheNode() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player p = sink.session.player();
        p.spells.add(HERB_GATHERING);
        world.spells.catalog.putTemplate(HERB_GATHERING, SpellEngine.EFFECT_OPEN_LOCK, 0, 0, 0, 0, 0, 5f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, Locks.LOCKTYPE_HERBALISM, 0, 0);
        int[] data = new int[24];
        data[1] = LOOT_ID;
        data[3] = 1;
        world.objectMgr.gameObjects.put(ENTRY, new GameObjectTemplate(
                ENTRY, GameObjectUse.TYPE_CHEST, 269, "Peacebloom", "", "", "", data, 1f));
        world.objectMgr.gameObjectLoot.put(LOOT_ID, List.of(
                new LootRow(Content.ITEM_REFRESHING_SPRING_WATER, 100f, 1, 1)));
        GameObject go = world.objectMgr.spawnGameObject(
                new Spawn(78, ENTRY, p.mapId, p.x + 2f, p.y, p.z, 0f));
        world.map(p.mapId, p.instanceId).add(go);
        sink.payloads.clear();
        WowBuffer cast = new WowBuffer(32);
        cast.putU32(HERB_GATHERING);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.GAMEOBJECT);
        cast.putPackedGuid(go.guid);
        sink.session.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
        assertEquals(0, p.skills.skillValue(Content.SKILL_HERBALISM));
        assertTrue(go.spawned);
        assertFalse(sink.opcodes.contains(Opcodes.SMSG_LOOT_RESPONSE));
    }

    private static byte[] updateFor(Sink sink, int from, long guid) {
        for (int i = from; i < sink.payloads.size(); i++) {
            Captured c = sink.payloads.get(i);
            byte[] raw = inflate(c.opcode, c.payload);
            if (raw != null && containsGuid(raw, guid)) {
                return raw;
            }
        }
        return null;
    }

    private static byte[] inflate(int opcode, byte[] payload) {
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

    private static boolean containsGuid(byte[] payload, long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putPackedGuid(guid);
        byte[] packed = b.array();
        for (int i = 0; i + packed.length <= payload.length; i++) {
            boolean match = true;
            for (int j = 0; j < packed.length; j++) {
                if (payload[i + j] != packed[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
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

    private static final class Captured {
        final int opcode;
        final byte[] payload;

        Captured(int opcode, byte[] payload) {
            this.opcode = opcode;
            this.payload = payload;
        }
    }

    private static final class Sink implements PacketSink {
        final List<Captured> payloads = new ArrayList<>();
        final List<Integer> opcodes = new ArrayList<>();
        WorldSession session;

        byte[] payload(int opcode) {
            for (int i = payloads.size() - 1; i >= 0; i--) {
                if (payloads.get(i).opcode == opcode) {
                    return payloads.get(i).payload;
                }
            }
            return null;
        }

        @Override
        public void send(int opcode, byte[] payload) {
            opcodes.add(opcode);
            payloads.add(new Captured(opcode, payload));
        }

        @Override
        public void close() {
        }
    }
}
