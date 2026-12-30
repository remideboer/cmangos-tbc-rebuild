package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.loot.CorpseLoot;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What the client has on its map: everything within 90 yards, and nothing from further away. */
class ViewRangeTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;

    /** The creatures of the start zone, which the fixture took off the map. */
    @BeforeEach
    void dropTheOthers() {
        run(1_100);
        client.clear();
    }

    private void walk(float x) {
        client.heartbeat(world, x, p.y, p.z, p.o);
    }

    /** Every guid of the out-of-range blocks. */
    private List<Long> dropped() {
        List<Long> guids = new ArrayList<>();
        for (byte[] raw : packets(Opcodes.SMSG_UPDATE_OBJECT)) {
            WowBuffer b = new WowBuffer(raw);
            b.getU32();
            b.getU8();
            if (b.getU8() == UpdateBuilder.UPDATETYPE_OUT_OF_RANGE) {
                for (int n = b.getU32(); n > 0; n--) {
                    guids.add(b.getPackedGuid());
                }
            }
        }
        return guids;
    }

    /** TP-SL34-302: it leaves the client with the distance, and comes back as it is by then. */
    @Test
    void whatIsTooFarAwayLeavesTheClientAndComesBackFresh() {
        Creature c = npc(FRIENDLY, 10);
        float home = p.x;
        walk(home - 100);
        run(1_100);
        assertEquals(List.of(c.guid), dropped());
        assertFalse(client.session().hasSeen(c.guid));

        c.setHealth(HEALTH / 2);
        client.clear();
        walk(home);
        run(1_100);
        assertTrue(client.sawCreateObject(c.guid), "a new CREATE, not the old picture");
        assertEquals(List.of(), dropped());
    }

    /** TP-SL34-303: a patrol walks into view of a player who stands still. */
    @Test
    void whatWalksIntoViewAppearsWhileThePlayerStandsStill() {
        Creature c = npc(FRIENDLY, 100);
        client.session().destroyObject(c.guid, new byte[8]);
        client.clear();
        run(1_100);
        assertFalse(client.session().hasSeen(c.guid));

        float x = c.x;
        c.relocate(p.x + 80, p.y, p.z, 0);
        map.reindex(c, x, c.y);
        run(1_100);
        assertTrue(client.sawCreateObject(c.guid));
    }

    /** TP-SL34-304: the corpse is still there with its loot. */
    @Test
    void aCorpseIsStillThereWhenThePlayerComesBack() {
        Creature c = npc(MONSTER, 2);
        c.setHealth(0);
        world.combat.creatureDied(c, p, world.nowMs(), org.tbc.world.ai.EventAi.NOOP);
        assertTrue(c.corpseExpireAtMs > 0);
        c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, CorpseLoot.UNIT_DYNFLAG_LOOTABLE);
        c.taggedBy = p.guid;
        float home = p.x;
        walk(home - 100);
        run(1_100);
        assertTrue(dropped().contains(c.guid));

        client.clear();
        walk(home);
        assertTrue(client.sawCreateObject(c.guid));
        assertEquals(CorpseLoot.dynamicFlagsFor(c, p), client.valuesField(c.guid, UpdateFields.UNIT_DYNAMIC_FLAGS));
    }

    /** TP-SL34-305: the player's own pet never drops out of the client. */
    @Test
    void thePetOfThePlayerStays() {
        Creature c = npc(FRIENDLY, 10);
        c.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, p.guid);
        walk(p.x - 100);
        run(1_100);
        assertTrue(client.session().hasSeen(c.guid));
        assertEquals(List.of(), dropped());
    }

    /** TP-SL34-306: what was taken off the map while the player was away does not linger on the client. */
    @Test
    void whatIsNoLongerThereIsDropped() {
        Creature c = npc(FRIENDLY, 10);
        map.remove(c);
        run(1_100);
        assertEquals(List.of(c.guid), dropped());
    }
}
