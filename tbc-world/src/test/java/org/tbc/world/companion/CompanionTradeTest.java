package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.SocialHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-010 / TP-COMP-011 / TP-COMP-015 — companion ↔ owner stock trade opcodes.
 */
class CompanionTradeTest {
    private static final World.Account ACC =
            new World.Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int ITEM_ENTRY = 25;
    private static final int ITEM_DISPLAY = 1542;

    @BeforeEach
    void resetConfig() {
        CompanionConfig.reset();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void tpComp010CompanionTradeWhenOwnerOffersItemAndGoldShouldCompleteAndPersist() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(1_000);

        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setMoney(200);
        world.characters.save(alt);

        Item gift = bagItem(world, owner, Player.INVENTORY_SLOT_ITEM_START);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));

        byte[] open = sink.last.get(Opcodes.SMSG_TRADE_STATUS);
        assertNotNull(open);
        assertEquals(SocialHandler.TRADE_OPEN, u32le(open, 0));
        assertTrue(owner.trade.companionTrade);
        assertEquals(owner.companion.snapshot(), owner.trade.partner);

        sink.last.clear();
        setTradeItem(sink, world, 0, 0, Player.INVENTORY_SLOT_ITEM_START);
        setTradeGold(sink, world, 100);
        acceptTrade(sink, world);

        assertEquals(SocialHandler.TRADE_COMPLETE, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
        assertNull(owner.trade);
        assertNull(owner.itemAt(0, Player.INVENTORY_SLOT_ITEM_START));
        assertEquals(900, owner.money);

        Player snap = owner.companion.snapshot();
        assertNull(snap.trade);
        assertEquals(300, snap.money);
        assertNotNull(snap.items.get(Guid.low(gift.guid)));
        assertEquals(ITEM_ENTRY, snap.items.get(Guid.low(gift.guid)).entry);

        Player stored = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertNotNull(stored);
        assertEquals(300, stored.money);
        assertNotNull(stored.items.get(Guid.low(gift.guid)));
    }

    @Test
    void tpComp010InitiateTradeWhenBodyGuidShouldOpenWindow() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));

        WowBuffer init = new WowBuffer(8);
        init.putU64(owner.companion.worldBody().guid);
        sink.last.clear();
        sink.tradeStatuses.clear();
        sink.session.handle(world, Opcodes.CMSG_INITIATE_TRADE, init.array());

        assertCompanionTradeOpened(sink, owner.companion.sourceGuid());
        assertTrue(owner.trade.companionTrade);
    }

    @Test
    void tpComp015OpenTradeWhenCompanionShouldBeginWithSourceGuidThenOpen() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(100);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));

        sink.last.clear();
        sink.tradeStatuses.clear();
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));

        assertCompanionTradeOpened(sink, owner.companion.sourceGuid());
        assertTrue(owner.trade.companionTrade);
        assertNotNull(sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED));
        assertEquals(1, sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED)[0] & 0xFF);

        sink.last.clear();
        acceptTrade(sink, world);
        assertEquals(SocialHandler.TRADE_COMPLETE, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
        assertNull(owner.trade);
    }

    @Test
    void tpComp011CompanionTradeOfferViaAddonShouldReachOwnerAndTransferOnAccept() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(50);

        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setMoney(500);
        Item loot = bagItem(world, alt, Player.INVENTORY_SLOT_ITEM_START);
        world.characters.save(alt);

        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        Player snap = owner.companion.snapshot();
        assertNotNull(snap.itemAt(0, Player.INVENTORY_SLOT_ITEM_START));

        sendAddon(sink, world, "enable");
        sink.last.clear();
        sink.tradeStatuses.clear();
        sendAddon(sink, world, "Trade");
        assertCompanionTradeOpened(sink, owner.companion.sourceGuid());

        sink.last.clear();
        sendAddon(sink, world, "TradeOffer;0;" + Player.INVENTORY_SLOT_ITEM_START + ";0");
        sendAddon(sink, world, "TradeGold;250");

        byte[] ext = sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED);
        assertNotNull(ext);
        assertEquals(1, ext[0] & 0xFF);
        assertEquals(250, u32le(ext, 13));
        assertEquals(0, ext[21] & 0xFF);
        assertEquals(ITEM_ENTRY, u32le(ext, 22));
        assertEquals(ITEM_DISPLAY, u32le(ext, 26));
        assertEquals(1, u32le(ext, 30));

        acceptTrade(sink, world);

        assertNull(owner.trade);
        assertNull(snap.itemAt(0, Player.INVENTORY_SLOT_ITEM_START));
        assertNotNull(owner.items.get(Guid.low(loot.guid)));
        assertEquals(300, owner.money);
        assertEquals(250, snap.money);

        Player stored = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertEquals(250, stored.money);
        assertNull(stored.items.get(Guid.low(loot.guid)));
    }

    @Test
    void tpComp010OpenTradeWhenNoCompanionShouldReportNone() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        assertEquals(CompanionService.ERR_NONE, world.companions.openTrade(world, sink.session.player()));
    }

    @Test
    void tpComp010InitiateTradeWhenTooFarFromBodyShouldReject() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        owner.companion.worldBody().x = owner.x + 50f;

        WowBuffer init = new WowBuffer(8);
        init.putU64(owner.companion.worldBody().guid);
        sink.last.clear();
        sink.session.handle(world, Opcodes.CMSG_INITIATE_TRADE, init.array());

        assertEquals(SocialHandler.TRADE_TOO_FAR, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
        assertNull(owner.trade);
    }

    @Test
    void tpComp010CancelTradeShouldClearBothSides() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        world.companions.openTrade(world, owner);
        Player snap = owner.companion.snapshot();

        sink.last.clear();
        sink.session.handle(world, Opcodes.CMSG_CANCEL_TRADE, new byte[0]);

        assertEquals(SocialHandler.TRADE_CANCELED, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
        assertNull(owner.trade);
        assertNull(snap.trade);
    }

    @Test
    void tpComp010DismissWhileTradingShouldCancelOpenTrade() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.companions.summon(world, owner, "Alt");
        world.companions.openTrade(world, owner);
        assertNotNull(owner.trade);

        sink.last.clear();
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));

        assertEquals(SocialHandler.TRADE_CANCELED, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
        assertNull(owner.trade);
        assertNull(owner.companion);
    }

    @Test
    void tpComp011TradeClearShouldRemoveCompanionOfferSlot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        bagItem(world, alt, Player.INVENTORY_SLOT_ITEM_START);
        world.characters.save(alt);
        world.companions.summon(world, owner, "Alt");
        sendAddon(sink, world, "enable");
        sendAddon(sink, world, "Trade");
        sendAddon(sink, world, "TradeOffer;0;" + Player.INVENTORY_SLOT_ITEM_START + ";0");
        assertNotNull(owner.companion.snapshot().trade.slots[0]);

        sink.last.clear();
        sendAddon(sink, world, "TradeClear;0");
        assertNull(owner.companion.snapshot().trade.slots[0]);
        byte[] ext = sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED);
        assertNotNull(ext);
        assertEquals(0, u32le(ext, 22));
    }

    private static Item bagItem(World world, Player p, int slot) {
        Item it = new Item(world.nextItemGuid(), ITEM_ENTRY);
        it.bag = 0;
        it.slot = slot;
        it.count = 1;
        it.displayId = ITEM_DISPLAY;
        it.ownerGuid = Guid.low(p.guid);
        p.items.put(Guid.low(it.guid), it);
        return it;
    }

    private static void setTradeItem(Sink sink, World world, int tradeSlot, int bag, int slot) {
        WowBuffer packet = new WowBuffer(3);
        packet.putU8(tradeSlot);
        packet.putU8(bag);
        packet.putU8(slot);
        sink.session.handle(world, Opcodes.CMSG_SET_TRADE_ITEM, packet.array());
    }

    private static void setTradeGold(Sink sink, World world, int copper) {
        WowBuffer packet = new WowBuffer(4);
        packet.putU32(copper);
        sink.session.handle(world, Opcodes.CMSG_SET_TRADE_GOLD, packet.array());
    }

    private static void acceptTrade(Sink sink, World world) {
        WowBuffer packet = new WowBuffer(4);
        packet.putU32(1);
        sink.session.handle(world, Opcodes.CMSG_ACCEPT_TRADE, packet.array());
    }

    /** TP-COMP-015: BEGIN(sourceGuid) then OPEN on the wire. */
    private static void assertCompanionTradeOpened(Sink sink, long sourceGuid) {
        assertTrue(sink.tradeStatuses.size() >= 2, "expected BEGIN then OPEN");
        byte[] begin = sink.tradeStatuses.get(0);
        assertEquals(SocialHandler.TRADE_BEGIN, u32le(begin, 0));
        assertEquals(sourceGuid, u64le(begin, 4));
        byte[] open = sink.tradeStatuses.get(1);
        assertEquals(SocialHandler.TRADE_OPEN, u32le(open, 0));
        assertEquals(SocialHandler.TRADE_OPEN, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
    }

    private static void sendAddon(Sink sink, World world, String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(CompanionPartyAddon.LANG_ADDON);
        packet.putCString(sink.session.player().name);
        packet.putCString(CompanionPartyAddon.PREFIX + "\t" + body);
        sink.session.handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    private static Sink login(World world, String name) {
        Sink sink = new Sink();
        WorldSession s = new WorldSession(sink, ACC.id());
        s.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer g = new WowBuffer(8);
        g.putU64(created.guid);
        s.handle(world, Opcodes.CMSG_PLAYER_LOGIN, g.array());
        sink.ops.clear();
        sink.last.clear();
        sink.session = s;
        return sink;
    }

    private static int u32le(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }

    private static long u64le(byte[] b, int o) {
        return (u32le(b, o) & 0xFFFFFFFFL) | ((long) u32le(b, o + 4) << 32);
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        final List<byte[]> tradeStatuses = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            last.put(opcode, payload);
            if (opcode == Opcodes.SMSG_TRADE_STATUS) {
                tradeStatuses.add(payload);
            }
        }

        @Override
        public void close() {
        }
    }
}
