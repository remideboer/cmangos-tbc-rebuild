package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.content.NpcAccess;
import org.tbc.world.dbscript.MoveCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Set;

/**
 * An NPC on its way stands still for whoever talks to it, looks at them, and goes on afterwards.
 * How long at most is CMaNGOS PauseWaypoints(GetInteractionPauseTimer()). docs/features/npc-stands-still-to-talk.md
 *
 * <p>Changes when: an NPC has to wait for a talk in another way, or for longer.
 * <p>Works with: {@code Interactions} and {@code FarewellAddon} (a talk starts, or ends), {@link CreatureTickService}
 * (asks whether it may walk), {@link MoveCommands} (stops it).
 */
public final class NpcTalks {
    /** CMaNGOS InteractionPauseTimer in mangosd.conf. */
    static final int PAUSE_MS = 180_000;
    /** A step more than the distance at which a talk can begin, so that it does not leave at the edge of it. */
    private static final float SLACK = 1f;
    /** Turning less than this shows nothing. */
    private static final double TURN = 0.1;
    /** The packets that open a window of an NPC or go on in one. All of them begin with its guid. */
    private static final Set<Integer> TALKS = Set.of(Opcodes.CMSG_GOSSIP_HELLO, Opcodes.CMSG_GOSSIP_SELECT_OPTION,
            Opcodes.CMSG_QUESTGIVER_HELLO, Opcodes.CMSG_QUESTGIVER_QUERY_QUEST, Opcodes.CMSG_QUESTGIVER_ACCEPT_QUEST,
            Opcodes.CMSG_QUESTGIVER_COMPLETE_QUEST, Opcodes.CMSG_QUESTGIVER_REQUEST_REWARD,
            Opcodes.CMSG_QUESTGIVER_CHOOSE_REWARD, Opcodes.CMSG_LIST_INVENTORY, Opcodes.CMSG_BUY_ITEM,
            Opcodes.CMSG_BUY_ITEM_IN_SLOT, Opcodes.CMSG_SELL_ITEM, Opcodes.CMSG_BUYBACK_ITEM, Opcodes.CMSG_REPAIR_ITEM,
            Opcodes.CMSG_TRAINER_LIST, Opcodes.CMSG_TRAINER_BUY_SPELL, Opcodes.CMSG_BANKER_ACTIVATE,
            Opcodes.CMSG_BINDER_ACTIVATE, Opcodes.CMSG_TAXIQUERYAVAILABLENODES, Opcodes.MSG_AUCTION_HELLO,
            Opcodes.CMSG_PETITION_SHOWLIST, Opcodes.MSG_TABARDVENDOR_ACTIVATE, Opcodes.MSG_LIST_STABLED_PETS,
            Opcodes.CMSG_BATTLEMASTER_HELLO);

    private NpcTalks() {
    }

    /** Before the handler answers; {@code in} stays untouched. */
    public static void heard(World world, Player p, int opcode, WowBuffer in) {
        if (!TALKS.contains(opcode) || in.remaining() < Long.BYTES) {
            return;
        }
        int at = in.rpos();
        long guid = in.getU64();
        in.rpos(at);
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature npc = world.content.npcs.find(p, map, guid, NpcAccess.ANY);
        if (npc == null) {
            return;
        }
        int pause = world.objectMgr.models.talkPauseMs.getOrDefault(npc.entry, PAUSE_MS);
        p.talkingTo = guid;
        p.talkUntilMs = world.nowMs() + pause;
        if (pause == 0 || !interruptible(world, map, npc)) {
            return;
        }
        if (npc.talk == null) {
            boolean stands = npc.motion.type() == MotionMaster.IDLE || npc.motion.waypointWaitMs() > 0;
            MoveCommands.hold(world, map, npc);
            if (npc.motion.type() == MotionMaster.POINT) {
                // Its formation or its guard post sends it on.
                npc.motion.moveIdle();
            }
            npc.talk = new Creature.Talk(npc.motion.type(), npc.motion.path(), stands ? npc.o : Float.NaN);
        }
        if (npc.posture.standState() == Posture.UNIT_STAND_STATE_STAND) {
            turn(map, npc, (float) Math.atan2(p.y - npc.y, p.x - npc.x));
        }
    }

    /** The player closed the window. */
    public static void farewell(Player p) {
        p.talkingTo = 0;
    }

    /** @return true while it stands still for a player */
    static boolean listens(World world, GameMap map, Creature c, int diff) {
        if (c.talk == null) {
            return false;
        }
        Creature.Talk talk = c.talk;
        if (!undisturbed(c) || c.motion.type() != talk.motion() || c.motion.path() != talk.path()) {
            c.talk = null;
            return false;
        }
        boolean waits = c.motion.waypointWaitMs() > 0;
        if (waits) {
            c.motion.addWaypointWait(-diff);
        }
        if (map.players.values().stream().anyMatch(p -> talksTo(world, p, c))) {
            return true;
        }
        c.talk = null;
        if (!Float.isNaN(talk.back()) && (waits || talk.motion() == MotionMaster.IDLE)) {
            turn(map, c, talk.back());
        }
        return false;
    }

    private static boolean talksTo(World world, Player p, Creature c) {
        return p.talkingTo == c.guid && world.nowMs() < p.talkUntilMs && (p.alive() || p.ghost)
                && NpcAccess.inReach(p, c, SLACK);
    }

    /** It walks a round of its own. Who is on its way with a player or for a script goes on. */
    private static boolean interruptible(World world, GameMap map, Creature c) {
        int type = c.motion.type();
        boolean round = type == MotionMaster.RANDOM || type == MotionMaster.WAYPOINT;
        boolean sent = type == MotionMaster.IDLE || type == MotionMaster.POINT;
        return undisturbed(c) && !map.escorts.leads(c) && (round || sent && (c.post != null || world.guardPosts.employs(c)));
    }

    private static boolean undisturbed(Creature c) {
        return c.alive() && !c.inCombat && !c.evading && c.getGuid(UpdateFields.UNIT_FIELD_CHARMEDBY) == 0;
    }

    private static void turn(GameMap map, Creature c, float o) {
        if (Math.abs(Math.IEEEremainder(o - c.o, 2 * Math.PI)) > TURN) {
            MoveCommands.face(map, c, o);
        }
    }
}
