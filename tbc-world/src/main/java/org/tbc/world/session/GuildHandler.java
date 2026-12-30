package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guild;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

import java.time.LocalDate;
import java.util.List;

/**
 * Everything a player does with a guild: members, ranks and rights, the message of the day, notes, emblem and the
 * event log. Layout: spec/03-protocol/packets/guild.md
 *
 * <p>Changes when: the rules of guild membership change. The bank is in {@link GuildBankHandler}, founding a guild by a
 * charter in {@link PetitionHandler}.
 * <p>Works with: {@link Guild} (members and ranks), {@link WorldSession} (the player who asks, and the way
 * back), {@link UpdateBuilder} (guild and rank above a player's head), {@link QueryHandler} (tells clients what a
 * guild is called and looks like), {@link ItemHandover} (pays for an emblem).
 */
public final class GuildHandler {
    public static final int GR_RIGHT_EMPTY = 0x40;
    /** Guild.h GR_RIGHT_GCHATLISTEN / GCHATSPEAK (default Veteran–Initiate). */
    public static final int GR_RIGHT_GCHATLISTEN = 0x00000041;
    public static final int GR_RIGHT_GCHATSPEAK = 0x00000042;
    /** Guild.h GR_RIGHT_INVITE. */
    public static final int GR_RIGHT_INVITE = 0x00000050;
    /** Guild.h GR_RIGHT_PROMOTE. */
    public static final int GR_RIGHT_PROMOTE = 0x000000C0;
    /** Guild.h GR_RIGHT_DEMOTE. */
    public static final int GR_RIGHT_DEMOTE = 0x00000140;
    /** Guild.h GR_RIGHT_REMOVE. */
    public static final int GR_RIGHT_REMOVE = 0x00000060;
    /** Guild.h GR_RIGHT_SETMOTD. */
    public static final int GR_RIGHT_SETMOTD = 0x00001040;
    /** Guild.h GR_RIGHT_EPNOTE. */
    public static final int GR_RIGHT_EPNOTE = 0x00002040;
    /** Guild.h GR_RIGHT_VIEWOFFNOTE / EOFFNOTE. */
    public static final int GR_RIGHT_VIEWOFFNOTE = 0x00004040;
    public static final int GR_RIGHT_EOFFNOTE = 0x00008040;
    /** Guild.h GR_RIGHT_MODIFY_GUILD_INFO. */
    public static final int GR_RIGHT_MODIFY_GUILD_INFO = 0x00010040;
    /** Guild.h GR_RIGHT_WITHDRAW_GOLD. */
    public static final int GR_RIGHT_WITHDRAW_GOLD = 0x00080000;
    /** Guild.h GR_RIGHT_ALL (guild master). */
    public static final int GR_RIGHT_ALL = 0x000DF1FF;
    public static final int GUILD_CREATE_S = 0;
    public static final int GUILD_INVITE_S = 1;
    public static final int GUILD_QUIT_S = 3;
    public static final int ERR_PLAYER_NO_MORE_IN_GUILD = 0x00;
    public static final int ERR_ALREADY_IN_GUILD_S = 0x03;
    public static final int ERR_ALREADY_INVITED_TO_GUILD_S = 0x05;
    public static final int ERR_GUILD_PERMISSIONS = 0x08;
    public static final int ERR_GUILD_LEADER_LEAVE = 0x08;
    public static final int ERR_GUILD_PLAYER_NOT_IN_GUILD = 0x09;
    public static final int ERR_GUILD_NAME_INVALID = 0x06;
    public static final int ERR_GUILD_PLAYER_NOT_FOUND_S = 0x0B;
    public static final int ERR_GUILD_PLAYER_NOT_IN_GUILD_S = 0x0A;
    public static final int ERR_GUILD_NOT_ALLIED = 0x0C;
    public static final int ERR_GUILD_RANK_TOO_HIGH_S = 0x0D;
    public static final int ERR_GUILD_RANK_TOO_LOW_S = 0x0E;
    public static final int GE_PROMOTION = 0x00;
    public static final int GE_DEMOTION = 0x01;
    public static final int GE_MOTD = 0x02;
    public static final int GE_JOINED = 0x03;
    public static final int GE_LEFT = 0x04;
    public static final int GE_REMOVED = 0x05;
    public static final int GE_LEADER_CHANGED = 0x07;
    public static final int GE_DISBANDED = 0x08;
    /** SharedDefines.h GOLD × 10. MSG_SAVE_GUILD_EMBLEM cost. */
    public static final int EMBLEM_COST = 100000;
    public static final int ERR_GUILDEMBLEM_SUCCESS = 0;
    public static final int ERR_GUILDEMBLEM_NOGUILD = 2;
    public static final int ERR_GUILDEMBLEM_NOTGUILDMASTER = 3;
    public static final int ERR_GUILDEMBLEM_NOTENOUGHMONEY = 4;
    public static final int ERR_GUILDEMBLEM_INVALIDVENDOR = 5;

    private GuildHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_GUILD_INVITE, GuildHandler::invite)
                .register(Opcodes.CMSG_GUILD_ACCEPT, (s, w, in) -> accept(s, w))
                .register(Opcodes.CMSG_GUILD_DECLINE, (s, w, in) -> decline(s, w))
                .register(Opcodes.CMSG_GUILD_INFO, (s, w, in) -> info(s, w))
                .register(Opcodes.CMSG_GUILD_ROSTER, (s, w, in) -> roster(s, w, s.player()))
                .register(Opcodes.CMSG_GUILD_PROMOTE, GuildHandler::promote)
                .register(Opcodes.CMSG_GUILD_DEMOTE, GuildHandler::demote)
                .register(Opcodes.CMSG_GUILD_LEAVE, (s, w, in) -> leave(s, w))
                .register(Opcodes.CMSG_GUILD_REMOVE, GuildHandler::remove)
                .register(Opcodes.CMSG_GUILD_DISBAND, (s, w, in) -> disbandGuild(s, w))
                .register(Opcodes.CMSG_GUILD_LEADER, GuildHandler::setLeader)
                .register(Opcodes.CMSG_GUILD_SET_PUBLIC_NOTE, GuildHandler::setPublicNote)
                .register(Opcodes.CMSG_GUILD_SET_OFFICER_NOTE, GuildHandler::setOfficerNote)
                .register(Opcodes.CMSG_GUILD_INFO_TEXT, GuildHandler::infoText)
                .register(Opcodes.CMSG_GUILD_RANK, GuildHandler::rank)
                .register(Opcodes.CMSG_GUILD_ADD_RANK, GuildHandler::addRank)
                .register(Opcodes.CMSG_GUILD_DEL_RANK, (s, w, in) -> delRank(s, w))
                .register(Opcodes.CMSG_GUILD_MOTD, GuildHandler::motd)
                .register(Opcodes.MSG_SAVE_GUILD_EMBLEM, GuildHandler::saveEmblem)
                .register(Opcodes.CMSG_GUILD_CREATE, GuildHandler::create);
    }

    public static void create(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        if (p.guildId != 0) {
            return;
        }
        String name = in.remaining() > 0 ? in.getCString() : "";
        Guild g = new Guild();
        g.id = world.objectMgr.nextGuildId.getAndIncrement();
        g.name = name;
        g.leaderGuid = p.guid;
        LocalDate today = LocalDate.now();
        g.createdDay = today.getDayOfMonth();
        g.createdMonth = today.getMonthValue();
        g.createdYear = today.getYear();
        g.members.add(p.guid);
        seedDefaultRanks(g);
        world.objectMgr.guilds.put(g.id, g);
        p.guildId = g.id;
        p.guildLeader = true;
        p.guildName = name;
        applyRank(p, g, 0);
        roster(s, world, p);
    }

    static void seedDefaultRanks(Guild g) {
        g.ranks.clear();
        g.ranks.add(new Guild.Rank("Guild Master", GR_RIGHT_ALL));
        g.ranks.add(new Guild.Rank("Officer", GR_RIGHT_ALL));
        int chat = GR_RIGHT_GCHATLISTEN | GR_RIGHT_GCHATSPEAK;
        g.ranks.add(new Guild.Rank("Veteran", chat));
        g.ranks.add(new Guild.Rank("Member", chat));
        g.ranks.add(new Guild.Rank("Initiate", chat));
    }

    static void applyRank(Player p, Guild g, int rankId) {
        p.guildRank = rankId;
        if (rankId >= 0 && rankId < g.ranks.size()) {
            p.guildRankRights = g.ranks.get(rankId).rights;
        }
    }

    static boolean hasRankRight(Guild g, int rankId, int right) {
        int rights = 0;
        if (rankId >= 0 && rankId < g.ranks.size()) {
            rights = g.ranks.get(rankId).rights;
        }
        return (rights & right) != GR_RIGHT_EMPTY;
    }

    public static void invite(WorldSession s, World world, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        Player t = world.maps.playerByName(name);
        if (t == null || t.session == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_FOUND_S);
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.team != t.team) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_NOT_ALLIED);
            return;
        }
        if (t.guildId != 0) {
            commandResult(s, GUILD_INVITE_S, t.name, ERR_ALREADY_IN_GUILD_S);
            return;
        }
        if (t.guildIdInvited != 0) {
            commandResult(s, GUILD_INVITE_S, t.name, ERR_ALREADY_INVITED_TO_GUILD_S);
            return;
        }
        if ((p.guildRankRights & GR_RIGHT_INVITE) != GR_RIGHT_INVITE) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        t.guildIdInvited = g.id;
        t.guildInviterGuid = p.guid;
        WowBuffer inv = new WowBuffer(32);
        inv.putCString(p.name);
        inv.putCString(g.name);
        t.session.send(Opcodes.SMSG_GUILD_INVITE, inv.array());
    }

    /** HandleGuildDeclineOpcode — empty C2S. SMSG_GUILD_DECLINE name to the online inviter. */
    public static void decline(WorldSession s, World world) {
        Player p = s.player();
        if (p.guildId != 0) {
            return;
        }
        if (p.guildIdInvited != 0 && p.guildInviterGuid != 0) {
            Player inviter = world.maps.playerByGuid(p.guildInviterGuid);
            if (inviter != null && inviter.session != null) {
                WowBuffer d = new WowBuffer(32);
                d.putCString(p.name);
                inviter.session.send(Opcodes.SMSG_GUILD_DECLINE, d.array());
            }
        }
        p.guildIdInvited = 0;
        p.guildInviterGuid = 0;
    }

    /** HandleGuildInfoOpcode — SMSG_GUILD_INFO name, created date, members, accounts. */
    public static void info(WorldSession s, World world) {
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        WowBuffer data = new WowBuffer(64);
        data.putCString(g.name);
        data.putU32(g.createdDay);
        data.putU32(g.createdMonth);
        data.putU32(g.createdYear);
        int members = g.members.size();
        data.putU32(members);
        data.putU32(members);
        s.send(Opcodes.SMSG_GUILD_INFO, data.array());
    }

    public static void accept(WorldSession s, World world) {
        Player p = s.player();
        if (p.guildId != 0) {
            return;
        }
        Guild g = world.objectMgr.guilds.get(p.guildIdInvited);
        if (g == null) {
            return;
        }
        Player leader = world.maps.playerByGuid(g.leaderGuid);
        if (leader != null && leader.team != p.team) {
            return;
        }
        p.guildIdInvited = 0;
        p.guildInviterGuid = 0;
        p.guildId = g.id;
        p.guildName = g.name;
        p.guildLeader = false;
        applyRank(p, g, Math.max(0, g.ranks.size() - 1));
        g.members.add(p.guid);
        WowBuffer ev = new WowBuffer(32);
        ev.putU8(GE_JOINED);
        ev.putU8(1);
        ev.putCString(p.name);
        ev.putU64(p.guid);
        byte[] payload = ev.array();
        for (long guid : g.members) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null && m.session != null) {
                m.session.send(Opcodes.SMSG_GUILD_EVENT, payload);
            }
        }
    }

    public static void promote(WorldSession s, World world, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        if (name.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_PROMOTE)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player t = memberByName(world, g, name);
        if (t == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        if (t.guid == p.guid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_NAME_INVALID);
            return;
        }
        if (p.guildRank + 1 >= t.guildRank) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_RANK_TOO_HIGH_S);
            return;
        }
        int newRankId = t.guildRank - 1;
        applyRank(t, g, newRankId);
        String rankName = newRankId >= 0 && newRankId < g.ranks.size()
                ? g.ranks.get(newRankId).name : "<unknown>";
        broadcastEvent(world, g, GE_PROMOTION, 0, p.name, t.name, rankName);
    }

    /** HandleGuildDemoteOpcode — rank id increases; broadcast GE_DEMOTION. */
    public static void demote(WorldSession s, World world, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        if (name.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_DEMOTE)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player t = memberByName(world, g, name);
        if (t == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        if (t.guid == p.guid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_NAME_INVALID);
            return;
        }
        if (p.guildRank >= t.guildRank) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_RANK_TOO_HIGH_S);
            return;
        }
        if (t.guildRank >= g.ranks.size() - 1) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_RANK_TOO_LOW_S);
            return;
        }
        int newRankId = t.guildRank + 1;
        applyRank(t, g, newRankId);
        String rankName = newRankId >= 0 && newRankId < g.ranks.size()
                ? g.ranks.get(newRankId).name : "<unknown>";
        broadcastEvent(world, g, GE_DEMOTION, 0, p.name, t.name, rankName);
    }

    /** HandleGuildLeaveOpcode — non-leader quits; remaining members see GE_LEFT. */
    public static void leave(WorldSession s, World world) {
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.guid == g.leaderGuid && g.members.size() > 1) {
            commandResult(s, GUILD_QUIT_S, "", ERR_GUILD_LEADER_LEAVE);
            return;
        }
        if (p.guid == g.leaderGuid) {
            disband(world, g);
            return;
        }
        commandResult(s, GUILD_QUIT_S, g.name, ERR_PLAYER_NO_MORE_IN_GUILD);
        g.members.remove(Long.valueOf(p.guid));
        clearGuild(p);
        if (g.members.isEmpty()) {
            world.objectMgr.guilds.remove(g.id);
            return;
        }
        broadcastEvent(world, g, GE_LEFT, p.guid, p.name);
    }

    /** HandleGuildRemoveOpcode — kick a lower rank; remaining members see GE_REMOVED. */
    public static void remove(WorldSession s, World world, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        if (name.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_REMOVE)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player t = memberByName(world, g, name);
        if (t == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        if (t.guildRank == 0) {
            commandResult(s, GUILD_QUIT_S, "", ERR_GUILD_LEADER_LEAVE);
            return;
        }
        if (p.guildRank >= t.guildRank) {
            commandResult(s, GUILD_QUIT_S, name, ERR_GUILD_RANK_TOO_HIGH_S);
            return;
        }
        g.members.remove(Long.valueOf(t.guid));
        clearGuild(t);
        if (g.members.isEmpty()) {
            disband(world, g);
            return;
        }
        broadcastEvent(world, g, GE_REMOVED, 0, t.name, p.name);
    }

    /** HandleGuildDisbandOpcode — leader only; GE_DISBANDED then the guild is gone. */
    public static void disbandGuild(WorldSession s, World world) {
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.guid != g.leaderGuid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        disband(world, g);
    }

    /** HandleGuildLeaderOpcode — new master is rank 0; old master becomes officer. */
    public static void setLeader(WorldSession s, World world, WowBuffer in) {
        String name = in.remaining() > 0 ? in.getCString() : "";
        if (name.isEmpty()) {
            return;
        }
        Player oldLeader = s.player();
        Guild g = world.objectMgr.guilds.get(oldLeader.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (oldLeader.guid != g.leaderGuid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        if (memberByName(world, g, oldLeader.name) == null) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player next = memberByName(world, g, name);
        if (next == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        g.leaderGuid = next.guid;
        applyRank(next, g, 0);
        next.guildLeader = true;
        applyRank(oldLeader, g, 1);
        oldLeader.guildLeader = false;
        broadcastEvent(world, g, GE_LEADER_CHANGED, 0, oldLeader.name, next.name);
    }

    static void disband(World world, Guild g) {
        broadcastEvent(world, g, GE_DISBANDED, 0);
        for (long guid : List.copyOf(g.members)) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null) {
                clearGuild(m);
            }
        }
        g.members.clear();
        world.objectMgr.guilds.remove(g.id);
    }

    static void clearGuild(Player p) {
        p.guildId = 0;
        p.guildName = "";
        p.guildLeader = false;
        p.guildRank = 0;
        p.guildRankRights = 0;
    }

    /** HandleGuildRankOpcode — GM renames/rights a rank; Query + Roster. */
    public static void rank(WorldSession s, World world, WowBuffer in) {
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.guid != g.leaderGuid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        if (in.remaining() < 8) {
            return;
        }
        int rankId = in.getU32();
        int rights = in.getU32();
        String rankName = in.remaining() > 0 ? in.getCString() : "";
        if (in.remaining() >= 4) {
            in.getU32(); // MoneyPerDay
        }
        for (int t = 0; t < GuildBankHandler.GUILD_BANK_MAX_TABS && in.remaining() >= 8; t++) {
            in.getU32();
            in.getU32();
        }
        if (rankId < 0 || rankId >= g.ranks.size()) {
            return;
        }
        if (rankId == 0) {
            rights = GR_RIGHT_ALL;
        }
        Guild.Rank r = g.ranks.get(rankId);
        r.name = rankName == null ? "" : rankName;
        r.rights = rights;
        WowBuffer q = new WowBuffer(4);
        q.putU32(g.id);
        QueryHandler.guild(s, world, q);
        roster(s, world, p);
    }

    public static final int GUILD_RANKS_MIN_COUNT = 5;
    public static final int GUILD_RANKS_MAX_COUNT = 10;

    /** HandleGuildAddRankOpcode. */
    public static void addRank(WorldSession s, World world, WowBuffer in) {
        String rankName = in.remaining() > 0 ? in.getCString() : "";
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.guid != g.leaderGuid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        if (g.ranks.size() >= GUILD_RANKS_MAX_COUNT) {
            return;
        }
        int chat = GR_RIGHT_GCHATLISTEN | GR_RIGHT_GCHATSPEAK;
        g.ranks.add(new Guild.Rank(rankName == null ? "" : rankName, chat));
        WowBuffer q = new WowBuffer(4);
        q.putU32(g.id);
        QueryHandler.guild(s, world, q);
        roster(s, world, p);
    }

    /** HandleGuildDelRankOpcode — remove last rank if above min. */
    public static void delRank(WorldSession s, World world) {
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (p.guid != g.leaderGuid) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        if (g.ranks.size() <= GUILD_RANKS_MIN_COUNT) {
            return;
        }
        g.ranks.remove(g.ranks.size() - 1);
        WowBuffer q = new WowBuffer(4);
        q.putU32(g.id);
        QueryHandler.guild(s, world, q);
        roster(s, world, p);
    }

    public static void motd(WorldSession s, World world, WowBuffer in) {
        String motd = in.remaining() > 0 ? in.getCString() : "";
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_SETMOTD)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        g.motd = motd;
        broadcastEvent(world, g, GE_MOTD, 0, motd);
    }

    public static void saveEmblem(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 28) {
            return;
        }
        long vendorGuid = in.getU64();
        int emblemStyle = in.getU32();
        int emblemColor = in.getU32();
        int borderStyle = in.getU32();
        int borderColor = in.getU32();
        int backgroundColor = in.getU32();
        Player p = s.player();
        Creature npc = world.content.npcs.find(p, world.map(p.mapId, p.instanceId), vendorGuid,
                Content.UNIT_NPC_FLAG_TABARDDESIGNER);
        if (npc == null) {
            sendEmblem(s, ERR_GUILDEMBLEM_INVALIDVENDOR);
            return;
        }
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            sendEmblem(s, ERR_GUILDEMBLEM_NOGUILD);
            return;
        }
        if (g.leaderGuid != p.guid) {
            sendEmblem(s, ERR_GUILDEMBLEM_NOTGUILDMASTER);
            return;
        }
        if (p.money < EMBLEM_COST) {
            sendEmblem(s, ERR_GUILDEMBLEM_NOTENOUGHMONEY);
            return;
        }
        ItemHandover.money(p, -EMBLEM_COST);
        g.emblemStyle = emblemStyle;
        g.emblemColor = emblemColor;
        g.borderStyle = borderStyle;
        g.borderColor = borderColor;
        g.backgroundColor = backgroundColor;
        sendEmblem(s, ERR_GUILDEMBLEM_SUCCESS);
        WowBuffer q = new WowBuffer(4);
        q.putU32(g.id);
        QueryHandler.guild(s, world, q);
    }

    static void sendEmblem(WorldSession s, int result) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(result);
        s.send(Opcodes.MSG_SAVE_GUILD_EMBLEM, b.array());
    }

    static Player memberByName(World world, Guild g, String name) {
        for (long guid : g.members) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null && m.name.equalsIgnoreCase(name)) {
                return m;
            }
        }
        return null;
    }

    static void broadcastEvent(World world, Guild g, int event, long guid, String... strs) {
        WowBuffer ev = new WowBuffer(64);
        ev.putU8(event);
        ev.putU8(strs.length);
        for (String str : strs) {
            ev.putCString(str == null ? "" : str);
        }
        if (guid != 0) {
            ev.putU64(guid);
        }
        byte[] payload = ev.array();
        for (long memberGuid : g.members) {
            Player m = world.maps.playerByGuid(memberGuid);
            if (m != null && m.session != null) {
                m.session.send(Opcodes.SMSG_GUILD_EVENT, payload);
            }
        }
    }

    static void commandResult(WorldSession s, int type, String name, int result) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(type);
        b.putCString(name == null ? "" : name);
        b.putU32(result);
        s.send(Opcodes.SMSG_GUILD_COMMAND_RESULT, b.array());
    }

    /** Guild::Roster — member count, motd, ginfo, ranks, then each member. */
    public static void roster(WorldSession s, World world, Player p) {
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            return;
        }
        WowBuffer r = new WowBuffer(256);
        r.putU32(g.members.size());
        r.putCString(g.motd);
        r.putCString(g.info);
        r.putU32(g.ranks.size());
        for (Guild.Rank rank : g.ranks) {
            r.putU32(rank.rights);
            r.putU32(0);
            for (int t = 0; t < GuildBankHandler.GUILD_BANK_MAX_TABS; t++) {
                r.putU32(0);
                r.putU32(0);
            }
        }
        for (long guid : g.members) {
            Player m = world.maps.playerByGuid(guid);
            if (m != null) {
                r.putU64(m.guid);
                r.putU8(1);
                r.putCString(m.name);
                r.putU32(m.guildRank);
                r.putU8(m.level);
                r.putU8(m.clazz);
                r.putU8(m.gender);
                r.putU32(m.zoneId);
                r.putCString(publicNote(g, m.guid));
                r.putCString(officerNote(g, p, m.guid));
            } else {
                r.putU64(guid);
                r.putU8(0);
                r.putCString("");
                r.putU32(0);
                r.putU8(0);
                r.putU8(0);
                r.putU8(0);
                r.putU32(0);
                r.putFloat(0f);
                r.putCString(publicNote(g, guid));
                r.putCString(officerNote(g, p, guid));
            }
        }
        s.send(Opcodes.SMSG_GUILD_ROSTER, r.array());
    }

    static String publicNote(Guild g, long guid) {
        String note = g.publicNotes.get(guid);
        return note == null ? "" : note;
    }

    /** HandleGuildSetPublicNoteOpcode — store the note and resend the roster. */
    public static void setPublicNote(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() <= 0) {
            return;
        }
        String name = in.getCString();
        if (name.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_EPNOTE)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player t = memberByName(world, g, name);
        if (t == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        String note = in.remaining() > 0 ? in.getCString() : "";
        g.publicNotes.put(t.guid, note == null ? "" : note);
        roster(s, world, p);
    }

    static String officerNote(Guild g, Player viewer, long guid) {
        if (!hasRankRight(g, viewer.guildRank, GR_RIGHT_VIEWOFFNOTE)) {
            return "";
        }
        String note = g.officerNotes.get(guid);
        return note == null ? "" : note;
    }

    /** HandleGuildSetOfficerNoteOpcode — store the note and resend the roster. */
    public static void setOfficerNote(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() <= 0) {
            return;
        }
        String name = in.getCString();
        if (name.isEmpty()) {
            return;
        }
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_EOFFNOTE)) {
            commandResult(s, GUILD_INVITE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        Player t = memberByName(world, g, name);
        if (t == null) {
            commandResult(s, GUILD_INVITE_S, name, ERR_GUILD_PLAYER_NOT_IN_GUILD_S);
            return;
        }
        String note = in.remaining() > 0 ? in.getCString() : "";
        g.officerNotes.put(t.guid, note == null ? "" : note);
        roster(s, world, p);
    }

    /** HandleGuildChangeInfoTextOpcode — ginfo is the roster's info string. */
    public static void infoText(WorldSession s, World world, WowBuffer in) {
        String text = in.remaining() > 0 ? in.getCString() : "";
        Player p = s.player();
        Guild g = world.objectMgr.guilds.get(p.guildId);
        if (g == null) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PLAYER_NOT_IN_GUILD);
            return;
        }
        if (!hasRankRight(g, p.guildRank, GR_RIGHT_MODIFY_GUILD_INFO)) {
            commandResult(s, GUILD_CREATE_S, "", ERR_GUILD_PERMISSIONS);
            return;
        }
        g.info = text == null ? "" : text;
    }
}
