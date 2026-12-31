package org.tbc.world.companion;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-COMP-030, TP-COMP-031 and TP-COMP-033: docs/features/give-to-companion.md. */
class CompanionGiftTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int SWORD = 25;
    private static final int CLOTH = 990_001;
    private static final int POUCH = 990_002;
    private static final int PACK = Player.INVENTORY_SLOT_ITEM_START;
    private static final int PACK_END = Player.INVENTORY_SLOT_ITEM_END;
    private static final int FIRST_BAG = Player.INVENTORY_SLOT_BAG_START;
    private static final String NO_ROOM = "No room in my bags for that.";

    private final World world = World.inMemory();
    private final List<Integer> ops = new ArrayList<>();
    private final List<byte[]> payloads = new ArrayList<>();
    private WorldSession session;
    private Player owner;
    private Player alt;

    @BeforeEach
    void summonAlt() {
        CompanionConfig.reset();
        ItemTemplate cloth = new ItemTemplate();
        cloth.entry = CLOTH;
        cloth.stackable = 20;
        world.objectMgr.items.put(CLOTH, cloth);
        session = new WorldSession(new PacketSink() {
            @Override
            public void send(int opcode, byte[] payload) {
                ops.add(opcode);
                payloads.add(payload);
            }

            @Override
            public void close() {
            }
        }, ACC.id());
        session.injectAccount(ACC);
        Player created = world.characters.create(ACC.id(), "Owner", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.create(ACC.id(), "Alt", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        WowBuffer login = new WowBuffer(8);
        login.putU64(created.guid);
        session.handle(world, Opcodes.CMSG_PLAYER_LOGIN, login.array());
        owner = session.player();
        assertEquals(CompanionService.OK_SUMMON, world.companions.summon(world, owner, "Alt"));
        alt = owner.companion.snapshot();
        owner.items.values().removeIf(it -> it.bag != 0 || it.slot >= PACK);
        alt.items.values().removeIf(it -> it.bag != 0 || it.slot >= PACK);
        addon("enable");
        forget();
    }

    @AfterEach
    void reset() {
        CompanionConfig.reset();
    }

    @Test
    void droppedItemShouldMoveAtOnceAndStayAfterRelog() {
        Item sword = put(owner, SWORD, 1, 0, PACK);

        addon("Give;1;0;" + PACK + ";0");

        assertNull(owner.itemAt(0, PACK));
        assertSame(sword, alt.itemAt(0, PACK));
        assertTrue(destroyed(sword), "the item leaves the bag on the screen");
        assertEquals(List.of(), said());
        assertNull(owner.trade, "no trade window");
        assertNull(stored(owner).items.get(Guid.low(sword.guid)));
        assertNotNull(stored(alt).items.get(Guid.low(sword.guid)));
    }

    @Test
    void itemInACarriedBagShouldMoveAndNotTheBag() {
        Item bag = bag(owner, FIRST_BAG, 4);
        Item sword = put(owner, SWORD, 1, FIRST_BAG, 2);

        addon("Give;1;" + FIRST_BAG + ";2;0");

        assertSame(bag, owner.itemAt(0, FIRST_BAG));
        assertNull(owner.itemAt(FIRST_BAG, 2));
        assertSame(sword, alt.itemAt(0, PACK));
        assertTrue(destroyed(sword));
    }

    @Test
    void fullBagsShouldMakeTheCompanionSaySoAndLeaveTheItem() {
        fillPack(alt);
        Item sword = put(owner, SWORD, 1, 0, PACK);

        addon("Give;1;0;" + PACK + ";0");

        assertSame(sword, owner.itemAt(0, PACK));
        assertEquals(List.of(NO_ROOM), said());
        assertTrue(!destroyed(sword));
        assertEquals(List.of(), arrived());
    }

    @Test
    void roomInACarriedBagShouldCount() {
        fillPack(alt);
        bag(alt, FIRST_BAG, 4);
        Item sword = put(owner, SWORD, 1, 0, PACK);

        addon("Give;1;0;" + PACK + ";0");

        assertSame(sword, alt.itemAt(FIRST_BAG, 0));
        assertEquals(List.of(), said());
    }

    @Test
    void stackShouldFillStacksOfAFullPack() {
        fillPack(alt);
        alt.items.values().removeIf(it -> it.bag == 0 && it.slot == PACK);
        Item theirs = put(alt, CLOTH, 12, 0, PACK);
        put(owner, CLOTH, 8, 0, PACK);

        addon("Give;1;0;" + PACK + ";0");

        assertEquals(20, theirs.count);
        assertNull(owner.itemAt(0, PACK));
        assertEquals(List.of("Given;0;" + PACK + ";8"), arrived());
        assertEquals(List.of(), said());
    }

    @Test
    void stackThatFitsOnlyInPartShouldStayWhole() {
        fillPack(alt);
        alt.items.values().removeIf(it -> it.bag == 0 && it.slot == PACK);
        Item theirs = put(alt, CLOTH, 15, 0, PACK);
        Item mine = put(owner, CLOTH, 8, 0, PACK);

        addon("Give;1;0;" + PACK + ";0");

        assertEquals(15, theirs.count);
        assertEquals(8, mine.count);
        assertEquals(List.of(NO_ROOM), said());
    }

    @Test
    void splitStackShouldGiveOnlyThatPart() {
        Item mine = put(owner, CLOTH, 20, 0, PACK);

        addon("Give;1;0;" + PACK + ";5");

        assertEquals(15, mine.count);
        assertSame(mine, owner.itemAt(0, PACK));
        assertEquals(5, alt.itemAt(0, PACK).count);
        assertEquals(CLOTH, alt.itemAt(0, PACK).entry);
        assertEquals(List.of("Given;0;" + PACK + ";5"), arrived());
    }

    @Test
    void companionOutOfReachShouldSaySo() {
        Item sword = put(owner, SWORD, 1, 0, PACK);
        owner.companion.worldBody().x = owner.x + 50f;

        addon("Give;1;0;" + PACK + ";0");

        assertSame(sword, owner.itemAt(0, PACK));
        assertEquals(List.of("I'm too far away for that."), said());
    }

    @Test
    void wornItemsAndBagsInUseShouldStay() {
        Item worn = put(owner, SWORD, 1, 0, Player.EQUIPMENT_SLOT_MAINHAND);
        Item bag = bag(owner, FIRST_BAG, 4);

        addon("Give;1;0;" + worn.slot + ";0");
        addon("Give;1;0;" + FIRST_BAG + ";0");
        addon("Trade;1");
        addon("GiveItem;0;" + FIRST_BAG + ";0");
        addon("TradeAccept");

        assertSame(worn, owner.items.get(Guid.low(worn.guid)));
        assertSame(bag, owner.itemAt(0, FIRST_BAG));
    }

    @Test
    void tradeWindowWithFullCompanionShouldSaySoToo() {
        fillPack(alt);
        Item sword = put(owner, SWORD, 1, 0, PACK);

        addon("Trade;1");
        addon("GiveItem;0;" + PACK + ";0");
        addon("TradeAccept");

        assertSame(sword, owner.itemAt(0, PACK));
        assertEquals(List.of(NO_ROOM), said());
        assertNull(owner.trade);
    }

    @Test
    void tradeWindowShouldTakeAnItemFromACarriedBag() {
        bag(owner, FIRST_BAG, 4);
        Item sword = put(owner, SWORD, 1, FIRST_BAG, 1);

        addon("Trade;1");
        addon("GiveItem;" + FIRST_BAG + ";1;0");
        addon("TradeAccept");

        assertSame(sword, alt.itemAt(0, PACK));
        assertNull(owner.itemAt(FIRST_BAG, 1));
        assertTrue(destroyed(sword));
    }

    @Test
    void itemThatLiesInTheTradeWindowShouldNotBeGivenTwice() {
        Item sword = put(owner, SWORD, 1, 0, PACK);
        addon("Trade;1");
        addon("GiveItem;0;" + PACK + ";0");

        addon("Give;1;0;" + PACK + ";0");
        assertSame(sword, owner.itemAt(0, PACK));

        addon("TradeAccept");
        assertSame(sword, alt.itemAt(0, PACK));
    }

    private void addon(String body) {
        WowBuffer packet = new WowBuffer(96);
        packet.putU32(0x07);
        packet.putU32(CompanionPartyAddon.LANG_ADDON);
        packet.putCString(owner.name);
        packet.putCString(CompanionPartyAddon.PREFIX + "\t" + body);
        session.handle(world, Opcodes.CMSG_MESSAGECHAT, packet.array());
    }

    /** What the companion said in party chat. */
    private List<String> said() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < ops.size(); i++) {
            if (ops.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                continue;
            }
            WowBuffer packet = new WowBuffer(payloads.get(i));
            int type = packet.getU8();
            packet.getU32();
            long sender = packet.getU64();
            packet.getU32();
            packet.getU64();
            packet.getU32();
            if (type == CompanionSpeech.CHAT_MSG_PARTY && sender == alt.guid) {
                out.add(packet.getCString());
            }
        }
        return out;
    }

    /** TP-COMP-033: what the add-on hears of gifts that arrived. */
    private List<String> arrived() {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < ops.size(); i++) {
            String body = new String(payloads.get(i), StandardCharsets.UTF_8);
            int at = body.indexOf(CompanionPartyAddon.PREFIX + "\tGiven;");
            if (ops.get(i) == Opcodes.SMSG_MESSAGECHAT && at >= 0) {
                int from = at + CompanionPartyAddon.PREFIX.length() + 1;
                out.add(body.substring(from, body.indexOf('\0', from)));
            }
        }
        return out;
    }

    private boolean destroyed(Item it) {
        for (int i = 0; i < ops.size(); i++) {
            if (ops.get(i) == Opcodes.SMSG_DESTROY_OBJECT
                    && new WowBuffer(payloads.get(i)).getU64() == UpdateBuilder.itemGuid(it)) {
                return true;
            }
        }
        return false;
    }

    private void forget() {
        ops.clear();
        payloads.clear();
    }

    private Player stored(Player p) {
        return world.characters.load(ACC.id(), p.guid, world.objectMgr);
    }

    private void fillPack(Player p) {
        for (int slot = PACK; slot < PACK_END; slot++) {
            put(p, SWORD, 1, 0, slot);
        }
    }

    private Item bag(Player p, int slot, int size) {
        Item bag = put(p, POUCH, 1, 0, slot);
        bag.itemClass = 1;
        bag.containerSlots = size;
        return bag;
    }

    private Item put(Player p, int entry, int count, int bag, int slot) {
        Item it = new Item(world.nextItemGuid(), entry);
        it.bag = bag;
        it.slot = slot;
        it.count = count;
        it.ownerGuid = Guid.low(p.guid);
        p.items.put(Guid.low(it.guid), it);
        return it;
    }
}
