package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.WaypointNode;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.Account;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/npc-stands-still-to-talk.md, S-21: what the client shows of a walking NPC that a player talks to. */
class NpcTalksTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int ENTRY = 61_500;
    private static final int STOP = 1;
    private static final int FACING_ANGLE = 4;
    private static final int THREE_MINUTES = 180_000;
    private static final int LANG_ADDON = 0xFFFFFFFF;
    private static final int WHISPER = 7;

    private Creature npc;

    /** One SMSG_MONSTER_MOVE of the NPC; {@code angle} only for a turn. */
    private record Move(int type, float angle) {
    }

    @BeforeEach
    void someoneOnTheRoad() {
        npc = walker(Content.UNIT_NPC_FLAG_GOSSIP | Content.UNIT_NPC_FLAG_VENDOR, 0);
        run(1_000);
        assertTrue(npc.y > p.y + 1, "on its way");
        client.clear();
    }

    /** Comes from beside the player and walks 100 yards north, with a wait at every point. */
    private Creature walker(int flags, int waitMs) {
        world.objectMgr.creatures.put(ENTRY, new CreatureTemplate(ENTRY, "Peddler", 1, FRIENDLY, HEALTH, 1, flags, "", "", 0));
        Creature c = place(ENTRY, 2);
        c.motion.moveWaypoint(List.of(new WaypointNode(c.x, c.y + 1, c.z, Float.NaN, waitMs, 0),
                new WaypointNode(c.x, c.y + 100, c.z, Float.NaN, 0, 0)));
        return c;
    }

    private void say(int opcode) {
        say(client, opcode);
    }

    private void say(WowClientDouble who, int opcode) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(npc.guid);
        who.handle(world, opcode, b.array());
    }

    private void closeWindow() {
        WowBuffer b = new WowBuffer(64);
        b.putU32(WHISPER);
        b.putU32(LANG_ADDON);
        b.putCString("Hero");
        b.putCString("NpcFarewell\tClosed");
        client.handle(world, Opcodes.CMSG_MESSAGECHAT, b.array());
    }

    private List<Move> moves() {
        List<Move> seen = new ArrayList<>();
        for (byte[] packet : packets(Opcodes.SMSG_MONSTER_MOVE)) {
            WowBuffer b = new WowBuffer(packet);
            if (b.getPackedGuid() == npc.guid) {
                b.getFloat();
                b.getFloat();
                b.getFloat();
                b.getU32();
                int type = b.getU8();
                seen.add(new Move(type, type == FACING_ANGLE ? b.getFloat() : 0));
            }
        }
        client.clear();
        return seen;
    }

    private void assertStandsFor(int ms) {
        float x = npc.x;
        float y = npc.y;
        run(ms);
        assertEquals(x, npc.x);
        assertEquals(y, npc.y);
        assertEquals(List.of(), moves(), "the client sees it stand");
    }

    private void assertWalksOn() {
        float y = npc.y;
        run(2_000);
        assertEquals(List.of(0), moves().stream().map(Move::type).toList(), "one walk, no stop or turn");
        assertTrue(npc.y > y + 3, "walked from " + y + " to " + npc.y);
    }

    private double toPlayer() {
        return Math.atan2(p.y - npc.y, p.x - npc.x);
    }

    /** TP-SL34-1108 */
    @ParameterizedTest
    @CsvSource({"0x1, CMSG_GOSSIP_HELLO", "0x2, CMSG_QUESTGIVER_HELLO", "0x80, CMSG_LIST_INVENTORY", "0x10, CMSG_TRAINER_LIST",
            "0x20000, CMSG_BANKER_ACTIVATE"})
    void itStopsAndLooksAtThePlayer(String flag, String packet) throws Exception {
        npc.npcFlags = Integer.decode(flag);
        say((int) Opcodes.class.getField(packet).get(null));
        List<Move> seen = moves();
        assertEquals(List.of(STOP, FACING_ANGLE), seen.stream().map(Move::type).toList());
        assertEquals(toPlayer(), seen.get(1).angle(), 0.01);
        assertStandsFor(30_000);
    }

    /** TP-SL34-1109 */
    @Test
    void itWalksOnWhenThePlayerWalksAway() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        moves();
        assertStandsFor(5_000);
        client.heartbeat(world, p.x - 15, p.y, p.z, 0);
        assertWalksOn();
    }

    /** TP-SL34-1110 */
    @Test
    void itWalksOnWhenTheWindowCloses() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));
        moves();
        assertStandsFor(5_000);
        closeWindow();
        assertFalse(client.saw(Opcodes.SMSG_MESSAGECHAT), "the player does not see the message of the add-on");
        assertWalksOn();
    }

    /** TP-SL34-1111: CMaNGOS InteractionPauseTimer. */
    @Test
    void aSilentPlayerHoldsItForThreeMinutes() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        moves();
        assertStandsFor(THREE_MINUTES - 60_000);
        say(Opcodes.CMSG_LIST_INVENTORY);
        assertStandsFor(THREE_MINUTES - 1_000);
        run(1_000);
        assertWalksOnWithin();
    }

    private void assertWalksOnWithin() {
        float y = npc.y;
        run(2_000);
        assertTrue(npc.y > y + 3);
    }

    /** TP-SL34-1111: creature_template InteractionPauseTimer. */
    @Test
    void someWaitShorterAndSomeDoNotStop() {
        world.objectMgr.models.talkPauseMs.put(ENTRY, 3_000);
        say(Opcodes.CMSG_GOSSIP_HELLO);
        moves();
        assertStandsFor(2_900);
        run(200);
        assertWalksOnWithin();
        client.heartbeat(world, npc.x, npc.y - 2, npc.z, 0);
        world.objectMgr.models.talkPauseMs.put(ENTRY, 0);
        moves();
        say(Opcodes.CMSG_GOSSIP_HELLO);
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));
        assertEquals(List.of(), moves());
        assertWalksOnWithin();
    }

    /** TP-SL34-1112 */
    @Test
    void itWaitsForTheLastOfTwoPlayers() {
        WowClientDouble other = enter(new Account(2, "SECOND", new byte[40], 3, 1, "Win", "x86"), "Second", 1);
        other.heartbeat(world, npc.x + 2, npc.y, npc.z, 0);
        moves();
        say(Opcodes.CMSG_GOSSIP_HELLO);
        say(other, Opcodes.CMSG_GOSSIP_HELLO);
        assertEquals(List.of(STOP, FACING_ANGLE, FACING_ANGLE), moves().stream().map(Move::type).toList());
        closeWindow();
        assertStandsFor(5_000);
        other.heartbeat(world, npc.x + 20, npc.y, npc.z, 0);
        assertWalksOn();
    }

    /** TP-SL34-1112 */
    @Test
    void talkingToSomebodyElseEndsTheTalk() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        Creature first = npc;
        npc = place(ENTRY, 3);
        say(Opcodes.CMSG_GOSSIP_HELLO);
        npc = first;
        moves();
        assertWalksOn();
    }

    /** TP-SL34-1113 */
    @Test
    void aWandererStandsStillToo() {
        npc.motion.moveRandom(10);
        run(3_000);
        // Behind its back: it wanders in any direction, and one that already looks at the player does not turn.
        client.heartbeat(world, npc.x - 2 * (float) Math.cos(npc.o), npc.y - 2 * (float) Math.sin(npc.o), npc.z, 0);
        moves();
        say(Opcodes.CMSG_GOSSIP_HELLO);
        assertEquals(toPlayer(), moves().getLast().angle(), 0.01);
        assertStandsFor(20_000);
        closeWindow();
        run(3_000);
        assertTrue(moves().stream().anyMatch(m -> m.type() == 0));
    }

    /** TP-SL34-1114: at a stop on its way it turns back to what it was doing, and does not stay longer for the talk. */
    @Test
    void duringAStopItTurnsBackAndLeavesOnTime() {
        map.remove(npc);
        npc = walker(Content.UNIT_NPC_FLAG_GOSSIP, 20_000);
        run(2_000);
        float before = npc.o;
        client.clear();
        say(Opcodes.CMSG_GOSSIP_HELLO);
        assertEquals(FACING_ANGLE, moves().getLast().type());
        assertStandsFor(5_000);
        closeWindow();
        run(200);
        List<Move> back = moves();
        assertEquals(List.of(FACING_ANGLE), back.stream().map(Move::type).toList());
        assertEquals(before, back.getFirst().angle(), 0.01);
        run(16_000);
        assertEquals(List.of(0), moves().stream().map(Move::type).toList(), "leaves when it would have left");
    }

    /** TP-SL34-1115 */
    @Test
    void aFightEndsTheTalk() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        Creature foe = npc(MONSTER, 3);
        world.engage(npc, foe);
        run(200);
        assertEquals(null, npc.talk);
        assertTrue(npc.inCombat);
    }

    /** TP-SL34-1115: a script that sends it on goes before the talk. */
    @Test
    void aScriptSendsItOn() {
        say(Opcodes.CMSG_GOSSIP_HELLO);
        npc.motion.moveWaypointOnce(List.of(new WaypointNode(npc.x, npc.y + 50, npc.z, Float.NaN, 0, 0)));
        moves();
        assertWalksOn();
    }

    /** TP-SL34-1116: who stands where it belongs does nothing new. */
    @Test
    void whoStandsStillAlreadyDoesNotTurn() {
        npc.motion.moveIdle();
        run(500);
        client.clear();
        say(Opcodes.CMSG_GOSSIP_HELLO);
        assertTrue(client.saw(Opcodes.SMSG_GOSSIP_MESSAGE));
        assertEquals(List.of(), moves());
    }
}
