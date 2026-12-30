package org.tbc.world.session;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A looted beast with SkinningLootId can be skinned; a creature without that id cannot. */
class SkinCorpseTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    /** Spell.dbc Skinning. */
    private static final int SKINNING = 8613;
    private static final int LOOT_ID = 299;
    private static final int BEAST = 299;

    @Test
    void releaseWhenSkinningLootIdShouldFlagAndCastShouldReturnTheHide() {
        World world = World.inMemory();
        Sink sink = login(world);
        Player p = sink.session.player();
        p.skills.learnSkill(Content.SKILL_SKINNING, 1, 75, 1);
        p.spells.add(SKINNING);
        world.spells.catalog.putTemplate(SKINNING, SpellEngine.EFFECT_SKINNING, 0, 0, 0, 0, 0, 5f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0, 0);
        world.objectMgr.skinning.lootIdByEntry.put(BEAST, LOOT_ID);
        world.objectMgr.skinning.rows.put(LOOT_ID, List.of(
                new LootRow(Content.ITEM_REFRESHING_SPRING_WATER, 100f, 1, 1)));
        Creature beast = corpse(world, p, BEAST);
        sink.payloads.clear();
        release(sink, world, beast.guid);
        assertTrue((beast.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE) != 0);
        WowBuffer cast = new WowBuffer(24);
        cast.putU32(SKINNING);
        cast.putU8(1);
        cast.putU32(SpellCastTargets.UNIT);
        cast.putPackedGuid(beast.guid);
        sink.session.handle(world, Opcodes.CMSG_CAST_SPELL, cast.array());
        byte[] loot = sink.payload(Opcodes.SMSG_LOOT_RESPONSE);
        assertNotNull(loot, "skinning loot");
        WowBuffer b = new WowBuffer(loot);
        assertEquals(beast.guid, b.getU64());
        assertEquals(2, b.getU8());
        b.getU32();
        assertEquals(1, b.getU8());
        b.getU8();
        assertEquals(Content.ITEM_REFRESHING_SPRING_WATER, b.getU32());
        WowBuffer take = new WowBuffer(1);
        take.putU8(0);
        sink.session.handle(world, Opcodes.CMSG_AUTOSTORE_LOOT_ITEM, take.array());
        assertTrue(p.items.values().stream().anyMatch(i -> i != null
                && i.entry == Content.ITEM_REFRESHING_SPRING_WATER));
    }

    @Test
    void releaseWhenNoSkinningLootIdShouldStayUnskinnable() {
        World world = World.inMemory();
        Sink sink = login(world);
        Creature plain = corpse(world, sink.session.player(), 6);
        release(sink, world, plain.guid);
        assertEquals(0, plain.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE);
    }

    private static Creature corpse(World world, Player p, int entry) {
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + 1f, p.y, p.z, 0f, null);
        c.setHealth(0);
        c.lootable = false;
        c.lootGold = 0;
        c.lootItems.clear();
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private static void release(Sink sink, World world, long guid) {
        WowBuffer rel = new WowBuffer(8);
        rel.putU64(guid);
        sink.session.handle(world, Opcodes.CMSG_LOOT_RELEASE, rel.array());
    }

    private static Sink login(World world) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Skinner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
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
            payloads.add(new Captured(opcode, payload));
        }

        @Override
        public void close() {
        }
    }
}
