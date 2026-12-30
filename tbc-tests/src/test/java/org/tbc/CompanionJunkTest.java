package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.Deviation;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.TradeHandler;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1232 to 1235: companions sell their gray items when the player opens a vendor. */
class CompanionJunkTest extends CompanionBagsFixture {
    private static final int FRIENDLY = 35;

    private ItemTemplate gray;
    private ItemTemplate green;
    private ItemTemplate worthless;

    /** TP-SL34-1232 */
    @Test
    void openingAVendorSellsTheirGrayItems() {
        stuff();
        ItemTemplate rags = junk("Rags", 7);
        rags.inventoryType = CHEST;
        put(snap, rags, 1, CHEST_SLOT);
        have(p, gray, 2);
        int own = p.money;
        int theirs = snap.money;
        open();
        assertTrue(client.opcodes.contains(Opcodes.SMSG_LIST_INVENTORY));
        assertEquals(0, carried(snap, gray), "also what is in a bag");
        assertEquals(1, carried(snap, green));
        assertEquals(1, carried(snap, worthless), "no vendor pays for it");
        assertEquals(rags.entry, worn(CHEST_SLOT), "it stays dressed");
        assertEquals(theirs + 8 * 25, snap.money);
        assertEquals(1, told("Helper sells 8 gray items for 2 silver."));
        assertEquals(own, p.money, "the player sells with the button");
        assertEquals(2, carried(p, gray));
        client.clear();
        open();
        assertEquals(0, told("sells"), "nothing left to tell");
    }

    /** TP-SL34-1232: an innkeeper talks first. */
    @Test
    void openingItThroughAConversationSellsToo() {
        stuff();
        Creature inn = npc(FRIENDLY, 3);
        inn.npcFlags = Content.UNIT_NPC_FLAG_VENDOR;
        p.gossip.prepareGossipMenu(1, new int[] {Content.GOSSIP_OPTION_VENDOR});
        WowBuffer choice = new WowBuffer(16);
        choice.putU64(inn.guid);
        choice.putU32(1);
        choice.putU32(0);
        client.session().handle(world, Opcodes.CMSG_GOSSIP_SELECT_OPTION, choice.array());
        assertTrue(client.opcodes.contains(Opcodes.SMSG_LIST_INVENTORY));
        assertEquals(0, carried(snap, gray));
    }

    /** TP-SL34-1233 */
    @Test
    void duringATradeWithItNothingIsSold() {
        stuff();
        body.relocate(p.x + 1, p.y, p.z, 0f);
        TradeHandler.openCompanionTrade(client.session(), world, 0);
        open();
        assertEquals(8, carried(snap, gray));
    }

    /** TP-SL34-1234 */
    @Test
    void withTheSettingOffTheyKeepIt() {
        Deviation.COMPANION_SELL_JUNK.set(false);
        stuff();
        open();
        assertEquals(8, carried(snap, gray));
    }

    /** TP-SL34-1235: nothing opens, nothing is sold. */
    @Test
    void anNpcWithoutWaresBuysNothing() {
        stuff();
        Creature npc = npc(FRIENDLY, 3);
        ask(npc);
        assertEquals(8, carried(snap, gray));
    }

    private void stuff() {
        summon(Player.CLASS_PALADIN);
        gray = junk("Broken Tooth", 25);
        gray.stackable = 5;
        green = junk("Green", 100);
        green.quality = 2;
        worthless = junk("Dust", 0);
        have(snap, gray, 5);
        have(snap, green, 1);
        have(snap, worthless, 1);
        ItemTemplate pouch = template("Pouch", 1, 0);
        Item bag = put(snap, pouch, 1, Player.INVENTORY_SLOT_BAG_START);
        bag.containerSlots = 6;
        Item inside = have(snap, gray, 3);
        snap.setGuid(UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + inside.slot * 2, 0);
        inside.bag = Player.INVENTORY_SLOT_BAG_START;
        inside.slot = 0;
    }

    private ItemTemplate junk(String name, int price) {
        ItemTemplate t = template(name, 15, 0);
        t.quality = 0;
        t.sellPrice = price;
        return t;
    }

    private void open() {
        Creature vendor = npc(FRIENDLY, 3);
        vendor.npcFlags = Content.UNIT_NPC_FLAG_VENDOR;
        ask(vendor);
    }

    private void ask(Creature npc) {
        WowBuffer guid = new WowBuffer(8);
        guid.putU64(npc.guid);
        client.session().handle(world, Opcodes.CMSG_LIST_INVENTORY, guid.array());
    }
}
