package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

/**
 * What a player asks about battlegrounds: the list of a battlemaster, joining and leaving the queue, going in, the
 * scores, and reporting who does nothing (CMaNGOS BattleGroundHandler.cpp). Layout: battleground.md
 *
 * <p>Changes when: the packets about a battleground change. The rules of the game itself are in the `pvp` package.
 * <p>Works with: {@link PvpObjectives} (world states of a battleground, and who is idle), {@link WorldSession} (the
 * place in the queue, and the way back), {@link OpcodeTable} (hands it the packets).
 */
public final class BattlegroundHandler {
    private BattlegroundHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_BATTLEMASTER_JOIN, (s, w, in) -> join(s, 489))
                .register(Opcodes.CMSG_BATTLEMASTER_JOIN_ARENA, (s, w, in) -> join(s, 562))
                .register(Opcodes.CMSG_BATTLEFIELD_STATUS, (s, w, in) -> status(s))
                .register(Opcodes.CMSG_LEAVE_BATTLEFIELD, BattlegroundHandler::leaveBattlefield)
                .register(Opcodes.CMSG_BATTLEFIELD_PORT, BattlegroundHandler::battlefieldPort)
                .register(Opcodes.CMSG_REPORT_PVP_AFK, BattlegroundHandler::reportPvpAfk)
                .register(Opcodes.MSG_INSPECT_HONOR_STATS, (s, w, in) -> inspectHonorStats(s, in))
                .register(Opcodes.MSG_PVP_LOG_DATA, (s, w, in) -> pvpLog(s))
                .register(Opcodes.MSG_BATTLEGROUND_PLAYER_POSITIONS, (s, w, in) -> playerPositions(s))
                .register(Opcodes.CMSG_BATTLEFIELD_LIST, BattlegroundHandler::battlefieldList)
                .register(Opcodes.CMSG_BATTLEMASTER_HELLO, BattlegroundHandler::battlemasterHello);
    }

    /** HandleBattlemasterJoinOpcode (Java join path): one queue slot, WAIT_JOIN status straight away. */
    public static void join(WorldSession s, int map) {
        s.bgQueue().join(map);
        s.send(Opcodes.SMSG_BATTLEFIELD_STATUS, battlefieldStatus(map));
    }

    /** HandleBattlefieldStatusOpcode — resend each occupied queue slot. Empty when none. */
    public static void status(WorldSession s) {
        if (!s.bgQueue().queued()) {
            return;
        }
        s.send(Opcodes.SMSG_BATTLEFIELD_STATUS, battlefieldStatus(s.bgQueue().queuedMap()));
    }

    /** BuildBattleGroundStatusPacket for the Java join path: WAIT_JOIN, map, 80000 ms. */
    private static byte[] battlefieldStatus(int map) {
        WowBuffer st = new WowBuffer(32);
        st.putU32(0);
        st.putU64((0x0DL << 8) | (2L << 16) | (0x1F90L << 48));
        st.putU32(0);
        st.putU8(0);
        st.putU32(2);
        st.putU32(map);
        st.putU32(80_000);
        return st.array();
    }

    /** MiscHandler / BattleGroundHandler HandleLeaveBattlefieldOpcode (battleground.md). */
    public static void leaveBattlefield(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() >= 8) {
            long packedBg = in.getU64();
            int bgTypeId = (int) ((packedBg & 0x0000FFFFFFFF0000L) >> 16);
            if (bgTypeId >= 9) {
                return;
            }
        }
        if (p.mapId != 489 && p.mapId != 559 && p.mapId != 562 && p.mapId != 572) {
            return;
        }
        // STATUS_WAIT_LEAVE not modeled yet — combat always blocks leave (CMaNGOS).
        if (p.inCombat) {
            return;
        }
        if (!p.hasBgEntry) {
            return;
        }
        int map = p.bgEntryMap;
        float x = p.bgEntryX;
        float y = p.bgEntryY;
        float z = p.bgEntryZ;
        float o = p.bgEntryO;
        p.hasBgEntry = false;
        s.bgQueue().leave();
        Teleports.teleport(world, p, map, x, y, z, o);
    }

    /** HandleBattlefieldPortOpcode — action 1 enters the queued BG; WSG also gets its init world states. */
    public static void battlefieldPort(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (in.remaining() > 0) {
            in.getU8();
        }
        if (in.remaining() > 0) {
            in.getU8();
        }
        if (in.remaining() >= 4) {
            in.getU32();
        }
        if (in.remaining() >= 2) {
            in.getU16();
        }
        int action = in.remaining() > 0 ? in.getU8() : 1;
        if (action == 1 && s.bgQueue().queued()) {
            int map = s.bgQueue().queuedMap();
            p.bgEntryMap = p.mapId;
            p.bgEntryX = p.x;
            p.bgEntryY = p.y;
            p.bgEntryZ = p.z;
            p.bgEntryO = p.o;
            p.hasBgEntry = true;
            Teleports.teleport(world, p, map, 0, 0, 0, 0);
            if (map == 489) {
                WowBuffer ws = new WowBuffer(24);
                ws.putU32(489);
                ws.putU32(0);
                ws.putU32(0);
                ws.putU16(2);
                ws.putU32(PvpObjectives.WS_WSG_A);
                ws.putU32(1);
                ws.putU32(PvpObjectives.WS_WSG_H);
                ws.putU32(1);
                s.send(Opcodes.SMSG_INIT_WORLD_STATES, ws.array());
            }
        }
    }

    /** HandleReportPvPAFK — third distinct reporter applies the IDLE_AFK marker aura. */
    public static void reportPvpAfk(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        long target = in.remaining() >= 8 ? in.getU64() : 0;
        Player victim = target != 0 ? world.maps.playerByGuid(target) : p;
        if (victim == null) {
            victim = p;
        }
        victim.afkReporterGuids.add(p.guid);
        victim.afkReports = victim.afkReporterGuids.size();
        if (victim.afkReporterGuids.size() >= 3) {
            victim.auras.add(new Unit.Aura(PvpObjectives.IDLE_AFK, 0, 1));
        }
    }

    /** MSG_INSPECT_HONOR_STATS echo with the inspecting player's own honor fields. */
    public static void inspectHonorStats(WorldSession s, WowBuffer in) {
        Player p = s.player();
        long g = in.remaining() >= 8 ? in.getU64() : p.guid;
        WowBuffer h = new WowBuffer(32);
        h.putU64(g);
        h.putU8(0);
        h.putU32(p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_KILLS));
        h.putU32(p.honorToday);
        h.putU32(p.yesterdayContrib);
        h.putU32(p.honorPoints);
        s.send(Opcodes.MSG_INSPECT_HONOR_STATS, h.array());
    }

    /** battleground.md: not in BG → ignore; arena client request ignored. */
    public static void pvpLog(WorldSession s) {
        Player player = s.player();
        int map = player.mapId;
        boolean bg = map == 489 || map == 529 || map == 30 || map == 566;
        if (!bg) {
            return;
        }
        WowBuffer log = new WowBuffer(8);
        log.putU8(0);
        log.putU8(0);
        log.putU32(0);
        s.send(Opcodes.MSG_PVP_LOG_DATA, log.array());
    }

    /** BattleGroundHandler HandleBattleGroundPlayerPositionsOpcode. */
    public static void playerPositions(WorldSession s) {
        Player player = s.player();
        int map = player.mapId;
        if (map == 559 || map == 562 || map == 572) {
            return;
        }
        boolean wsgEy = map == 489 || map == 566;
        boolean abAv = map == 529 || map == 30;
        if (!wsgEy && !abAv) {
            return;
        }
        WowBuffer data = new WowBuffer(8);
        data.putU32(0);
        data.putU32(0);
        s.send(Opcodes.MSG_BATTLEGROUND_PLAYER_POSITIONS, data.array());
    }

    /** BattleGroundHandler HandleBattlefieldListOpcode — player guid as battlemaster. */
    public static void battlefieldList(WorldSession s, World world, WowBuffer in) {
        int bgTypeId = in.remaining() >= 4 ? in.getU32() : 0;
        if (bgTypeId == 0) {
            return;
        }
        sendBattlefieldListPacket(s, s.player().guid, bgTypeId);
    }

    /**
     * HandleBattlemasterHelloOpcode — raw creature guid → SMSG_BATTLEFIELD_LIST for that BM's
     * bgTypeId (battleground.md).
     */
    public static void battlemasterHello(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Creature c = world.map(player.mapId, player.instanceId).creatures.get(guid);
        if (c == null) {
            return;
        }
        int bgTypeId = world.objectMgr.battleMasterBgType(c.entry);
        if (bgTypeId == 0) {
            return;
        }
        sendBattlefieldListPacket(s, guid, bgTypeId);
    }

    private static void sendBattlefieldListPacket(WorldSession s, long masterGuid, int bgTypeId) {
        WowBuffer data = new WowBuffer(24);
        data.putU64(masterGuid);
        data.putU32(bgTypeId);
        if (bgTypeId == 6) {
            data.putU8(5);
            data.putU32(0);
        } else {
            data.putU8(0);
            data.putU32(0);
        }
        s.send(Opcodes.SMSG_BATTLEFIELD_LIST, data.array());
    }

    /** SMSG_UPDATE_WORLD_STATE for every pair of field and value that changed. */
    static void worldStates(WorldSession s, java.util.List<int[]> updates) {
        for (int[] u : updates) {
            worldState(s, u[0], u[1]);
        }
    }

    static void worldState(WorldSession s, int field, int value) {
        WowBuffer ws = new WowBuffer(8);
        ws.putU32(field);
        ws.putU32(value);
        s.send(Opcodes.SMSG_UPDATE_WORLD_STATE, ws.array());
    }
}
