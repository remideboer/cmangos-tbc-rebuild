package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.TaxiNode;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.VendorHandler;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** D-82, CMaNGOS Player::GetNPCIfCanInteractWith: when an NPC does not serve the player, whatever the client asks. */
class NpcAccessTest {
    private static final int HOSTILE_TO_ALL = 14;
    private static final int SPIRIT_OF_REDEMPTION = 32;
    private static final int BATTLEMASTER = 0x100000;
    private static final int STABLE_MASTER = 0x400000;

    private World world;
    private WowClientDouble client;
    private Player player;
    private Creature npc;

    /** TP-SL34-1096 */
    @ParameterizedTest
    @CsvSource({
            "0x1, CMSG_GOSSIP_HELLO", "0x2, CMSG_QUESTGIVER_HELLO", "0x80, CMSG_LIST_INVENTORY", "0x2000, CMSG_TAXIQUERYAVAILABLENODES",
            "0x10, CMSG_TRAINER_LIST", "0x10000, CMSG_BINDER_ACTIVATE", "0x20000, CMSG_BANKER_ACTIVATE", "0x20000, CMSG_BUY_BANK_SLOT",
            "0x40000, CMSG_PETITION_SHOWLIST", "0x200000, MSG_AUCTION_HELLO", "0x400000, MSG_LIST_STABLED_PETS"})
    void noWindowOpensForWhoMayNotTalk(String flags, String packet) throws Exception {
        int flag = Integer.decode(flags);
        int opcode = (int) Opcodes.class.getField(packet).get(null);
        meet(flag);
        assertNotEquals(List.of(), answer(opcode, guid(npc.guid)), "the window itself");
        for (Map.Entry<String, Runnable> reason : reasons().entrySet()) {
            meet(flag);
            reason.getValue().run();
            assertEquals(List.of(), answer(opcode, guid(npc.guid)), reason.getKey());
        }
        if (flag != Content.UNIT_NPC_FLAG_GOSSIP && flag != Content.UNIT_NPC_FLAG_QUESTGIVER) {
            meet(BATTLEMASTER);
            assertEquals(List.of(), answer(opcode, guid(npc.guid)), "another kind of NPC");
        }
    }

    /** TP-SL34-1097: the packets that follow in an open window ask it again. */
    @Test
    void aDeadQuestGiverGivesNoQuest() {
        meet(Content.UNIT_NPC_FLAG_QUESTGIVER);
        npc.setHealth(0);
        assertEquals(List.of(), answer(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, quest(npc.guid)));
        assertFalse(inLog(Content.QUEST_KOBOLD_CAMP_CLEANUP));
        meet(Content.UNIT_NPC_FLAG_QUESTGIVER);
        answer(Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST, quest(npc.guid));
        assertTrue(inLog(Content.QUEST_KOBOLD_CAMP_CLEANUP));
    }

    /** TP-SL34-1097 */
    @Test
    void aFarVendorSellsNothingBack() {
        meet(Content.UNIT_NPC_FLAG_VENDOR);
        Item sold = new Item(world.nextItemGuid(), Content.ITEM_WORN_SHORTSWORD);
        player.buyback.put(VendorHandler.BUYBACK_SLOT_START, sold);
        WowBuffer back = new WowBuffer(12);
        back.putU64(npc.guid);
        back.putU32(VendorHandler.BUYBACK_SLOT_START);
        npc.x += 30;
        assertEquals(List.of(Opcodes.SMSG_SELL_ITEM), answer(Opcodes.CMSG_BUYBACK_ITEM, back.array()));
        assertFalse(player.items.containsValue(sold));
        npc.x -= 30;
        answer(Opcodes.CMSG_BUYBACK_ITEM, back.array());
        assertTrue(player.items.containsValue(sold));
    }

    /** TP-SL34-1098 */
    @Test
    void onlyASpiritHealerThatIsNearBringsAGhostBack() {
        meet(Content.UNIT_NPC_FLAG_SPIRITHEALER);
        assertEquals(List.of(), answer(Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE, guid(npc.guid)), "the living do not see it");
        player.setHealth(0);
        player.setGhost(true);
        assertEquals(List.of(), answer(Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE, guid(0)));
        npc.x += 30;
        assertEquals(List.of(), answer(Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE, guid(npc.guid)));
        assertTrue(player.ghost);
        npc.x -= 30;
        answer(Opcodes.CMSG_SPIRIT_HEALER_ACTIVATE, guid(npc.guid));
        assertFalse(player.ghost);
    }

    private Map<String, Runnable> reasons() {
        Map<String, Runnable> all = new LinkedHashMap<>();
        all.put("far away", () -> npc.x += 30);
        all.put("dead NPC", () -> npc.setHealth(0));
        all.put("hostile NPC", () -> npc.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, HOSTILE_TO_ALL));
        all.put("NPC cannot be clicked", () -> flag(npc, Unit.UNIT_FLAG_UNINTERACTIBLE));
        all.put("NPC fights", () -> npc.victim = player.guid);
        all.put("NPC is charmed", () -> npc.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, player.guid));
        all.put("dead player", () -> player.setHealth(0));
        all.put("ghost", () -> player.setGhost(true));
        all.put("flight", () -> flag(player, Unit.UNIT_FLAG_TAXI_FLIGHT));
        all.put("stunned", () -> flag(player, Unit.UNIT_FLAG_STUNNED));
        all.put("confused", () -> flag(player, Unit.UNIT_FLAG_CONFUSED));
        all.put("charmed player", () -> player.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, npc.guid));
        all.put("shape that cannot talk", () -> {
            world.spells.rules.forms.mute(SPIRIT_OF_REDEMPTION);
            player.setShapeshiftForm(SPIRIT_OF_REDEMPTION);
        });
        return all;
    }

    private void meet(int flags) {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(new Account(1, "PLAYER", new byte[40], 0, 1, "Win", "x86"));
        Player made = world.characters.create(1, "Asker", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(made);
        client.login(world, made.guid);
        player = client.session().player();
        player.money = 100_000;
        if (flags == STABLE_MASTER) {
            player.clazz = Player.CLASS_HUNTER;
        }
        npc = world.objectMgr.spawnCreature(entry(flags), player.mapId, player.x + 3, player.y, player.z, 0f, world.scripts);
        npc.npcFlags = flags;
        npc.setInt(UpdateFields.UNIT_NPC_FLAGS, flags);
        world.map(player.mapId, player.instanceId).add(npc);
        world.objectMgr.taxiNodes.put(41, new TaxiNode(41, npc.mapId, npc.x, npc.y, npc.z, true, true));
    }

    private static int entry(int flags) {
        return switch (flags) {
            case Content.UNIT_NPC_FLAG_FLIGHTMASTER -> Content.NPC_DUNGAR_LONGDRINK;
            case Content.UNIT_NPC_FLAG_TRAINER -> Content.NPC_LLANE_BESHERE;
            default -> Content.NPC_MARSHAL_MCBRIDE;
        };
    }

    private List<Integer> answer(int opcode, byte[] payload) {
        client.clear();
        client.handle(world, opcode, payload);
        return List.copyOf(client.opcodes);
    }

    private boolean inLog(int quest) {
        for (int id : player.questLogId) {
            if (id == quest) {
                return true;
            }
        }
        return false;
    }

    private static void flag(Unit u, int flag) {
        u.setInt(UpdateFields.UNIT_FIELD_FLAGS, u.getInt(UpdateFields.UNIT_FIELD_FLAGS) | flag);
    }

    private static byte[] guid(long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(guid);
        return b.array();
    }

    private static byte[] quest(long guid) {
        WowBuffer b = new WowBuffer(12);
        b.putU64(guid);
        b.putU32(Content.QUEST_KOBOLD_CAMP_CLEANUP);
        return b.array();
    }
}
