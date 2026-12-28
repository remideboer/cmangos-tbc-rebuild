package org.tbc.world.content;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

/** Gossip encodings owned by the Gossip split out of Content (plan cycle 5.2). */
class GossipTest {

    @Test
    void encodeBinderConfirmShouldSendRawGuid() {
        Creature c = new Creature();
        c.guid = 0xF13000000000000AL;
        c.setHealth(1);
        c.npcFlags = Content.UNIT_NPC_FLAG_GOSSIP;

        byte[] out = Gossip.encodeBinderConfirm(c);

        WowBuffer expected = new WowBuffer(8);
        expected.putU64(c.guid);
        assertArrayEquals(expected.array(), out);
    }

    @Test
    void encodeGossipPoiShouldWriteFlagsPosIconDataName() {
        PointOfInterest poi = new PointOfInterest(1, 1.5f, -2.5f, 6, 7, 3, "Bank");

        WowBuffer b = new WowBuffer(Gossip.encodeGossipPoi(poi));

        assertEquals(7, b.getU32());
        assertEquals(1.5f, b.getFloat());
        assertEquals(-2.5f, b.getFloat());
        assertEquals(6, b.getU32());
        assertEquals(3, b.getU32());
        assertEquals("Bank", b.getCString());
    }

    /** TP-SL34-552 and 553: the answers of a pet trainer and a stable master. */
    @Test
    void selectShouldListTheStableAndNameThePriceToForget() {
        ObjectMgr mgr = new ObjectMgr();
        Content gossip = new Content(mgr);
        Player p = new Player();
        p.guid = 7;
        p.setHealth(100);
        p.clazz = Player.CLASS_HUNTER;
        GameMap map = new GameMap(0, 0);
        Creature c = new Creature();
        c.guid = 0xF13000000000000AL;
        c.setHealth(1);
        c.npcFlags = Content.UNIT_NPC_FLAG_GOSSIP;
        map.creatures.put(c.guid, c);
        List<Integer> seen = new ArrayList<>();

        select(gossip, p, map, c, ObjectMgr.GOSSIP_OPTION_STABLEPET, seen);
        assertEquals(List.of(Opcodes.MSG_LIST_STABLED_PETS), seen);

        seen.clear();
        select(gossip, p, map, c, ObjectMgr.GOSSIP_OPTION_UNLEARNPETSKILLS, seen);
        assertEquals(List.of(Opcodes.SMSG_GOSSIP_COMPLETE), seen, "without a pet there is no price");
    }

    private static void select(Content gossip, Player p, GameMap map, Creature c, int option, List<Integer> seen) {
        p.prepareGossipMenu(5, new int[] {option}, new int[1], new int[1]);
        WowBuffer b = new WowBuffer(16);
        b.putU64(c.guid);
        b.putU32(5);
        b.putU32(0);
        gossip.gossipSelect(p, map, new WowBuffer(b.array()), (op, payload) -> seen.add(op));
    }
}
