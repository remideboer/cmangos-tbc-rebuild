package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.TradeHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-COMP-010 / TP-COMP-011 / TP-COMP-015 / TP-COMP-017 — companion deposit via addon + CharacterStore.
 */
class CompanionTradeTest {
    private static final Account ACC =
            new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int ITEM_ENTRY = 25;
    private static final int ITEM_DISPLAY = 1542;

    @BeforeEach
    void resetConfig() {
        CompanionConfig.reset();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
        CrossFaction.setEnabled(true);
    }

    @Test
    void tpComp010CompanionTradeWhenOwnerGivesItemAndGoldShouldCompleteAndPersist() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(1_000);

        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setMoney(200);
        world.characters.save(alt);

        Item gift = bagItem(world, owner, Player.INVENTORY_SLOT_ITEM_START);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        sendAddon(sink, world, "enable");
        sink.last.clear();
        sink.ops.clear();
        sink.payloads.clear();
        sink.tradeStatuses.clear();
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));

        assertCompanionDepositOpened(sink, owner);
        assertEquals(owner.companion.snapshot(), owner.trade.partner);

        sendAddon(sink, world, "GiveItem;0;" + Player.INVENTORY_SLOT_ITEM_START + ";0");
        assertEquals("TradeSlot;0;" + ITEM_ENTRY + ";1", lastAddonBody(sink, "TradeSlot;"));
        sendAddon(sink, world, "GiveGold;100");
        sendAddon(sink, world, "TradeAccept");

        assertEquals("TradeDone;1", lastAddonBody(sink, "TradeDone;"));
        assertNull(owner.trade);
        assertNull(owner.itemAt(0, Player.INVENTORY_SLOT_ITEM_START));
        assertEquals(900, owner.money);
        assertTrue(sink.ops.contains(Opcodes.SMSG_DESTROY_OBJECT));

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
    void tpComp010InitiateTradeWhenBodyGuidShouldOpenDepositSession() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));

        WowBuffer init = new WowBuffer(8);
        init.putU64(owner.companion.worldBody().guid);
        sink.last.clear();
        sink.ops.clear();
        sink.payloads.clear();
        sink.tradeStatuses.clear();
        sink.session.handle(world, Opcodes.CMSG_INITIATE_TRADE, init.array());

        assertCompanionDepositOpened(sink, owner);
    }

    @Test
    void tpComp015OpenTradeWhenCompanionShouldUseAddonTradeUiWithoutStockOpcodes() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(100);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));

        sink.last.clear();
        sink.ops.clear();
        sink.payloads.clear();
        sink.tradeStatuses.clear();
        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));

        assertCompanionDepositOpened(sink, owner);
        assertNull(sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED));

        sendAddon(sink, world, "TradeAccept");
        assertEquals("TradeDone;1", lastAddonBody(sink, "TradeDone;"));
        assertNull(owner.trade);
        assertFalse(sink.tradeStatuses.stream().anyMatch(b -> u32le(b, 0) == TradeHandler.TRADE_COMPLETE));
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
        sink.ops.clear();
        sink.payloads.clear();
        sink.tradeStatuses.clear();
        sendAddon(sink, world, "Trade");
        assertCompanionDepositOpened(sink, owner);

        sendAddon(sink, world, "TradeOffer;0;" + Player.INVENTORY_SLOT_ITEM_START + ";0");
        sendAddon(sink, world, "TradeGold;250");
        assertNotNull(snap.trade.slots[0]);
        assertEquals(250, snap.trade.gold);
        assertNull(sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED));

        sendAddon(sink, world, "TradeAccept");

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
    void tpComp010GiveItemWhenDepositSlotNineShouldAckTradeSlot() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        bagItem(world, owner, Player.INVENTORY_SLOT_ITEM_START);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        world.companions.openTrade(world, owner);

        sendAddon(sink, world, "GiveItem;0;" + Player.INVENTORY_SLOT_ITEM_START + ";9");
        assertEquals("TradeSlot;9;" + ITEM_ENTRY + ";1", lastAddonBody(sink, "TradeSlot;"));
        assertNotNull(owner.trade.slots[9]);
        assertEquals(TradeHandler.COMPANION_DEPOSIT_SLOTS, owner.trade.slots.length);

        sendAddon(sink, world, "GiveClear;9");
        assertEquals("TradeSlot;9;0;0", lastAddonBody(sink, "TradeSlot;"));
        assertNull(owner.trade.slots[9]);
        assertNotNull(owner.itemAt(0, Player.INVENTORY_SLOT_ITEM_START));
    }

    @Test
    void tpComp017GiveWhenCompanionBagsFullShouldTransferUntilFullAndKeepRest() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        owner.setMoney(500);

        Player alt = world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        alt.setMoney(0);
        // Leave exactly one free backpack slot on the companion.
        for (int slot = Player.INVENTORY_SLOT_ITEM_START; slot < Player.INVENTORY_SLOT_ITEM_END - 1; slot++) {
            bagItem(world, alt, slot);
        }
        world.characters.save(alt);

        Item first = bagItem(world, owner, Player.INVENTORY_SLOT_ITEM_START);
        Item second = bagItem(world, owner, Player.INVENTORY_SLOT_ITEM_START + 1);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertEquals(1, TradeHandler.freeBagSlots(owner.companion.snapshot()));

        sendAddon(sink, world, "enable");
        sendAddon(sink, world, "Trade");
        sendAddon(sink, world, "GiveItem;0;" + Player.INVENTORY_SLOT_ITEM_START + ";0");
        sendAddon(sink, world, "GiveItem;0;" + (Player.INVENTORY_SLOT_ITEM_START + 1) + ";1");
        sendAddon(sink, world, "GiveGold;200");
        sendAddon(sink, world, "TradeAccept");

        assertEquals("TradeDone;1", lastAddonBody(sink, "TradeDone;"));
        Player snap = owner.companion.snapshot();
        assertNotNull(snap.items.get(Guid.low(first.guid)));
        assertNull(snap.items.get(Guid.low(second.guid)));
        assertNotNull(owner.itemAt(0, Player.INVENTORY_SLOT_ITEM_START + 1));
        assertEquals(Guid.low(second.guid), Guid.low(owner.itemAt(0, Player.INVENTORY_SLOT_ITEM_START + 1).guid));
        assertEquals(300, owner.money);
        assertEquals(200, snap.money);
        assertEquals(0, TradeHandler.freeBagSlots(snap));

        Player stored = world.characters.load(ACC.id(), alt.guid, world.objectMgr);
        assertNotNull(stored.items.get(Guid.low(first.guid)));
        assertNull(stored.items.get(Guid.low(second.guid)));
        assertEquals(200, stored.money);
    }

    @Test
    void openTradeWhenCompanionIsOtherFactionShouldStillOpen() {
        World world = World.inMemory();
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 2, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertNotNull(owner.companion);
        assertTrue(owner.team != owner.companion.snapshot().team);
        assertEquals(owner.companion.snapshot().faction, owner.companion.worldBody().faction);
        assertEquals(owner.companion.snapshot(), owner.companion.worldBody().representedCharacter);

        assertEquals(CompanionService.OK_TRADE, world.companions.openTrade(world, owner));
        assertCompanionDepositOpened(sink, owner);
    }

    @Test
    void spawnWhenCharacterHasNoFactionShouldWearTheOwner() {
        World world = World.inMemory();
        Player owner = new Player();
        owner.faction = 1;
        Player snap = new Player();
        snap.name = "Alt";
        Creature body = CompanionService.spawnWorldBody(world, owner, snap, new Pet());
        assertEquals(owner.faction, body.faction);
    }

    @Test
    void summonWhenCrossFactionOffShouldWearTheOwnersFaction() {
        World world = World.inMemory();
        CrossFaction.setEnabled(false);
        Sink sink = login(world, "Owner");
        Player owner = sink.session.player();
        Player alt = world.characters.create(ACC.id(), "Alt", 2, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        assertTrue(owner.faction != owner.companion.snapshot().faction);
        assertEquals(owner.faction, owner.companion.worldBody().faction);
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

        assertEquals(TradeHandler.TRADE_TOO_FAR, u32le(sink.last.get(Opcodes.SMSG_TRADE_STATUS), 0));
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

        sink.ops.clear();
        sink.payloads.clear();
        sendAddon(sink, world, "enable");
        sendAddon(sink, world, "TradeCancel");

        assertEquals("TradeDone;0", lastAddonBody(sink, "TradeDone;"));
        assertNull(owner.trade);
        assertNull(snap.trade);
        assertTrue(sink.tradeStatuses.isEmpty());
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

        sink.ops.clear();
        sink.payloads.clear();
        assertEquals(CompanionService.OK_DISMISS, world.companions.dismiss(world, owner));

        assertEquals("TradeDone;0", lastAddonBody(sink, "TradeDone;"));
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

        sendAddon(sink, world, "TradeClear;0");
        assertNull(owner.companion.snapshot().trade.slots[0]);
        assertNull(sink.last.get(Opcodes.SMSG_TRADE_STATUS_EXTENDED));
    }

    /** TP-COMP-015: deposit session — TradeData + TradeUI, no stock TRADE_STATUS. */
    private static void assertCompanionDepositOpened(Sink sink, Player owner) {
        assertNotNull(owner.trade);
        assertTrue(owner.trade.companionTrade);
        assertTrue(sink.tradeStatuses.isEmpty(), "companion deposit must not drive stock TradeFrame");
        assertNull(sink.last.get(Opcodes.SMSG_TRADE_STATUS));
        String ui = lastAddonBody(sink, "TradeUI;");
        assertNotNull(ui, "expected TradeUI addon whisper");
        assertTrue(ui.startsWith("TradeUI;"));
        String[] parts = ui.split(";", -1);
        assertEquals(3, parts.length);
        assertEquals(String.valueOf(owner.companion.snapshot().money), parts[1]);
        assertEquals(String.valueOf(TradeHandler.freeBagSlots(owner.companion.snapshot())), parts[2]);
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

    private static void sendAddon(Sink sink, World world, String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(CompanionPartyAddon.LANG_ADDON);
        packet.putCString(sink.session.player().name);
        packet.putCString(CompanionPartyAddon.PREFIX + "\t" + body);
        sink.session.handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    private static String lastAddonBody(Sink sink, String bodyPrefix) {
        String needle = CompanionPartyAddon.PREFIX + "\t" + bodyPrefix;
        for (int i = sink.ops.size() - 1; i >= 0; i--) {
            if (sink.ops.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                continue;
            }
            WowBuffer packet = new WowBuffer(sink.payloads.get(i));
            packet.getU8();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            String msg = packet.getCString();
            if (msg.startsWith(needle)) {
                return msg.substring(CompanionPartyAddon.PREFIX.length() + 1);
            }
        }
        return null;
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
        sink.payloads.clear();
        sink.tradeStatuses.clear();
        sink.session = s;
        return sink;
    }

    private static int u32le(byte[] b, int o) {
        return (b[o] & 0xFF) | ((b[o + 1] & 0xFF) << 8) | ((b[o + 2] & 0xFF) << 16) | ((b[o + 3] & 0xFF) << 24);
    }

    private static final class Sink implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();
        final Map<Integer, byte[]> last = new HashMap<>();
        final List<byte[]> tradeStatuses = new ArrayList<>();
        WorldSession session;

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload);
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
