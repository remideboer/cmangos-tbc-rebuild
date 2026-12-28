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

/** SMSG_LIST_INVENTORY encoding owned by the Vendor split out of Content (plan cycle 5.2). */
class VendorTest {

    @Test
    void encodeVendorListWhenNoStockShouldSendGuidAndTwoZeroBytes() {
        ObjectMgr mgr = new ObjectMgr();
        Vendor vendor = new Vendor(mgr, (p, map, entry, count, send) -> { });
        Creature c = new Creature();
        c.guid = 0xF130000000000008L;
        c.entry = 424242;

        byte[] out = vendor.encodeVendorList(new Player(), c);

        WowBuffer expected = new WowBuffer(10);
        expected.putU64(c.guid);
        expected.putU8(0);
        expected.putU8(0);
        assertArrayEquals(expected.array(), out);
    }

    @Test
    void encodeVendorListWhenSeededVendorShouldListStockWithDisplayAndPrice() {
        ObjectMgr mgr = new ObjectMgr();
        mgr.load(null, null);
        Vendor vendor = new Vendor(mgr, (p, map, entry, count, send) -> { });
        Creature c = new Creature();
        c.guid = 8;
        c.entry = Content.NPC_CORINA_STEELE;

        WowBuffer b = new WowBuffer(vendor.encodeVendorList(new Player(), c));
        b.getU64();
        int count = b.getU8();
        int slot = b.getU32();
        int itemId = b.getU32();

        assertEquals(mgr.itemsForVendor(c.entry).size(), count);
        assertEquals(1, slot);
        assertEquals(mgr.itemsForVendor(c.entry).get(0), itemId);
    }

    @Test
    void encodeVendorListWhenAmmoShouldAdvertiseAStackOf200() {
        ObjectMgr mgr = ammoVendor();
        Vendor vendor = new Vendor(mgr, (p, map, entry, count, send) -> { });
        Creature c = vendorCreature();
        WowBuffer b = new WowBuffer(vendor.encodeVendorList(new Player(), c));
        b.getU64();
        b.getU8();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        b.getU32();
        assertEquals(200, b.getU32());
    }

    @Test
    void buyWhenOneAmmoPurchaseShouldGrantTwoHundred() {
        ObjectMgr mgr = ammoVendor();
        Vendor vendor = new Vendor(mgr, (p, map, entry, count, send) -> { });
        GameMap map = new GameMap(0, 0);
        Creature c = vendorCreature();
        c.npcFlags = Content.UNIT_NPC_FLAG_VENDOR;
        c.setHealth(1);
        map.add(c);
        Player buyer = new Player();
        buyer.guid = 1;
        buyer.setHealth(100);
        buyer.setMoney(10);
        WowBuffer buy = new WowBuffer(16);
        buy.putU64(c.guid);
        buy.putU32(2512);
        buy.putU8(1);
        vendor.buy(buyer, map, buy, false, () -> 50L, (op, bytes) -> { });
        assertEquals(0, buyer.money);
        assertEquals(1, buyer.items.size());
        assertEquals(200, buyer.items.values().iterator().next().count);
    }

    private static ObjectMgr ammoVendor() {
        ObjectMgr mgr = new ObjectMgr();
        ItemTemplate arrows = new ItemTemplate();
        arrows.entry = 2512;
        arrows.name = "Rough Arrow";
        arrows.buyPrice = 10;
        arrows.buyCount = 200;
        arrows.stackable = 200;
        arrows.displayId = 5996;
        mgr.items.put(2512, arrows);
        mgr.vendorItems.put(7, new ArrayList<>(List.of(2512)));
        return mgr;
    }

    private static Creature vendorCreature() {
        Creature c = new Creature();
        c.guid = 9;
        c.entry = 7;
        return c;
    }
}
