package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.gm.GmCommands;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/tester-talk.md: the command is a right click on the selected NPC, and nothing more. */
class TesterTalkTest {
    private static final Account TESTER = new Account(7, "TESTER", new byte[40], 0, 1, "Win", "x86");
    private static final int HOSTILE_TO_ALL = 14;
    private static final int STABLE_MASTER = 0x400000;
    private static final int SPIRIT_OF_REDEMPTION = 32;

    @TempDir
    Path dir;
    private World world;
    private WowClientDouble client;
    private Player player;
    private Creature npc;

    @BeforeEach
    void inFrontOfAnNpc() throws Exception {
        enter(TESTER, true);
    }

    /** TP-SL34-1091 */
    @Test
    void theCommandGivesTheWindowOfARightClick() {
        List<String> clicked = after(() -> client.gossipHello(world, npc.guid));
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));
        assertEquals(clicked, after(this::talk));
        assertTrue(chat().contains("Talk: CMSG_GOSSIP_HELLO to " + npc.name), chat());
    }

    /** TP-SL34-1092: Wow.exe 0x5e6780, one packet by the first flag that fits. */
    @ParameterizedTest
    @CsvSource({
            "0x1, CMSG_GOSSIP_HELLO", "0x200081, CMSG_GOSSIP_HELLO", "0x80, CMSG_LIST_INVENTORY", "0x1090, CMSG_LIST_INVENTORY",
            "0x2010, CMSG_TAXIQUERYAVAILABLENODES", "0x10, CMSG_TRAINER_LIST", "0x4000, CMSG_SPIRIT_HEALER_ACTIVATE",
            "0x10000, CMSG_BINDER_ACTIVATE", "0x20000, CMSG_BANKER_ACTIVATE", "0x40000, CMSG_PETITION_SHOWLIST",
            "0xC0000, CMSG_PETITION_SHOWLIST", "0x80000, MSG_TABARDVENDOR_ACTIVATE", "0x100000, CMSG_BATTLEMASTER_HELLO",
            "0x200000, MSG_AUCTION_HELLO", "0x400000, MSG_LIST_STABLED_PETS"})
    void anNpcGetsThePacketOfItsKind(String flags, String packet) throws Exception {
        flags(Integer.decode(flags));
        int opcode = (int) Opcodes.class.getField(packet).get(null);
        List<String> clicked = after(() -> client.handle(world, opcode, guid(npc.guid)));
        enter(TESTER, true);
        flags(Integer.decode(flags));
        assertEquals(kinds(clicked), kinds(after(this::talk)));
        assertTrue(chat().contains("Talk: " + packet + " to "), chat());
    }

    /** TP-SL34-1092: the client says hello to a quest giver only when it has a mark above its head. */
    @Test
    void aQuestGiverWithoutAQuestForMeIsAskedForItsWares() {
        flags(Content.UNIT_NPC_FLAG_QUESTGIVER | Content.UNIT_NPC_FLAG_VENDOR);
        talk();
        assertTrue(chat().contains("CMSG_QUESTGIVER_HELLO"), chat());
        world.objectMgr.questGivers.remove(npc.entry);
        world.objectMgr.questInvolved.remove(npc.entry);
        talk();
        assertTrue(chat().contains("CMSG_LIST_INVENTORY"), chat());
    }

    /** TP-SL34-1093: what a click does not open stays closed. */
    @Test
    void whatAClickDoesNotOpenStaysClosed() throws Exception {
        refused("nothing is selected", () -> player.selection = 0);
        refused("nothing is selected", () -> player.selection = player.guid);
        refused("too far away", () -> npc.x += 3);
        refused("too far away", () -> npc.z += 5);
        refused("it is dead", () -> npc.setHealth(0));
        refused("you are dead", () -> player.setHealth(0));
        refused("not friendly", () -> npc.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, HOSTILE_TO_ALL));
        refused("cannot be clicked", () -> flag(npc, Unit.UNIT_FLAG_UNINTERACTIBLE));
        refused("has nothing to say", () -> flags(0));
        refused("on a flight path", () -> flag(player, Unit.UNIT_FLAG_TAXI_FLIGHT));
        refused("no control", () -> flag(player, Unit.UNIT_FLAG_STUNNED));
        refused("shape", () -> {
            world.spells.rules.forms.mute(SPIRIT_OF_REDEMPTION);
            player.setShapeshiftForm(SPIRIT_OF_REDEMPTION);
        });
    }

    /** TP-SL34-1094: the handler of the click keeps its own checks. */
    @Test
    void aWarriorStillHasNoStable() {
        flags(STABLE_MASTER);
        assertEquals(List.of(), after(this::talk));
        assertTrue(chat().contains("Talk: MSG_LIST_STABLED_PETS"), chat());
    }

    /** TP-SL34-1095 */
    @Test
    void onlyATestAccountHasIt() throws Exception {
        for (int level : new int[] {0, GmCommands.SEC_ADMINISTRATOR}) {
            enter(new Account(1, "PLAYER", new byte[40], level, 1, "Win", "x86"), true);
            assertEquals(List.of(), after(this::talk));
            assertTrue(chat().contains("do not have access"), chat());
        }
        enter(TESTER, false);
        assertEquals(List.of(), after(this::talk));
        assertTrue(chat().contains("test account is off"), chat());
        assertFalse(chat().contains("Talk"), chat());
    }

    /** @param change what is different from the good case, in a world of its own */
    private void refused(String why, Runnable change) throws Exception {
        enter(TESTER, true);
        change.run();
        assertEquals(List.of(), after(this::talk), why);
        assertTrue(chat().contains("No talk: "), chat());
        assertTrue(chat().contains(why), why + ": " + chat());
    }

    private void enter(Account account, boolean enabled) throws Exception {
        world = world(enabled);
        client = new WowClientDouble();
        client.connect(account);
        Player made = world.characters.create(account.id(), "Talker", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr);
        world.characters.save(made);
        client.login(world, made.guid);
        player = client.session().player();
        npc = world.objectMgr.spawnCreature(Content.NPC_MARSHAL_MCBRIDE, player.mapId, player.x + 3, player.y, player.z, 0f,
                world.scripts);
        world.map(player.mapId, player.instanceId).add(npc);
        player.selection = npc.guid;
    }

    private void talk() {
        client.clear();
        client.say(world, ".tester talk");
    }

    private void flags(int flags) {
        npc.npcFlags = flags;
        npc.setInt(UpdateFields.UNIT_NPC_FLAGS, flags);
        player.setGhost(flags == Content.UNIT_NPC_FLAG_SPIRITHEALER);
    }

    private static void flag(Unit u, int flag) {
        u.setInt(UpdateFields.UNIT_FIELD_FLAGS, u.getInt(UpdateFields.UNIT_FIELD_FLAGS) | flag);
    }

    /** What the server sends, without the chat. */
    private List<String> after(Runnable action) {
        client.clear();
        action.run();
        List<String> out = new ArrayList<>();
        for (int i = 0; i < client.opcodes.size(); i++) {
            if (client.opcodes.get(i) != Opcodes.SMSG_MESSAGECHAT) {
                out.add(Integer.toHexString(client.opcodes.get(i)) + " " + HexFormat.of().formatHex(client.payloads.get(i)));
            }
        }
        return out;
    }

    private static List<String> kinds(List<String> packets) {
        return packets.stream().map(p -> p.substring(0, p.indexOf(' '))).toList();
    }

    private String chat() {
        return new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8);
    }

    private static byte[] guid(long guid) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(guid);
        return b.array();
    }

    private World world(boolean enabled) throws Exception {
        Files.writeString(dir.resolve("roster.yaml"), "characters: []\n");
        Path conf = dir.resolve("world.conf");
        Files.writeString(conf, "TestAccount.Enable = " + (enabled ? 1 : 0) + "\nTestAccount.RosterDir = " + dir
                + "\nDataDir = " + dir.resolve("none") + "\n");
        World w = new World(Conf.load(conf, null), null, null, null);
        w.accounts.testAccounts.put("TESTER", TESTER);
        return w;
    }
}
