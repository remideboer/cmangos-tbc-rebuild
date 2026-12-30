package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.CrossFaction;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.PlayerNames;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/**
 * What a player says: say, yell, whisper, party, raid and guild chat, emotes, and the names that the client asks for
 * with them. Also passes on the messages that our add-ons hide in chat (CMaNGOS ChatHandler, QueryHandler).
 *
 * <p>Changes when: a kind of chat or the rule for who hears it changes, or an add-on starts to talk to the server.
 * <p>Works with: {@link Broadcaster} (reaches whoever is near), {@link CrossFaction} (who understands whom),
 * {@link Group} (party and raid chat), {@code CompanionPartyAddon}, {@code ClasslessPowerAddon} and
 * {@link FarewellAddon}, {@link RunInCombatAddon} (messages of add-ons).
 */
public final class ChatHandler {
    private static final int LANG_UNIVERSAL = 0;
    private static final int LANG_ADDON = 0xFFFFFFFF;

    private static final int CHAT_PARTY = 0x02;
    private static final int CHAT_RAID = 0x03;
    private static final int CHAT_RAID_LEADER = 0x27;
    private static final int CHAT_RAID_WARNING = 0x28;

    private ChatHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_MESSAGECHAT, ChatHandler::messageChat)
                .register(Opcodes.CMSG_EMOTE, ChatHandler::emote)
                .register(Opcodes.CMSG_NAME_QUERY, ChatHandler::nameQuery);
    }

    public static void messageChat(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        int type = in.getU32();
        int lang = in.getU32();
        String target = "";
        if (type == 0x07 || type == 0x11) {
            target = in.getCString();
        }
        String msg = in.getCString();
        if (lang == org.tbc.world.companion.CompanionPartyAddon.LANG_ADDON
                && org.tbc.world.companion.CompanionPartyAddon.handleInbound(s, world, msg)) {
            return;
        }
        if (lang == org.tbc.world.classless.ClasslessPowerAddon.LANG_ADDON
                && org.tbc.world.classless.ClasslessPowerAddon.handleInbound(s, world, msg)) {
            return;
        }
        if (lang == LANG_ADDON && (FarewellAddon.handleInbound(player, msg)
                || RunInCombatAddon.handleInbound(s, lang, msg))) {
            return;
        }
        if (msg.startsWith(".") || msg.startsWith("!")) {
            String r = world.gm.handle(world, player, msg);
            // CMaNGOS ChatHandler::SendSysMessage: one packet per line.
            for (String reply : r.split("\n", -1)) {
                s.send(Opcodes.SMSG_MESSAGECHAT, ChatHandler.chatPacket(0, 0, 0, 0, reply, 0));
            }
            return;
        }
        if (lang != LANG_ADDON && (type == 0x07 || CrossFaction.enabled())) {
            // AllowTwoSide.Interaction.Chat: the client garbles every language but this one for the other team.
            lang = LANG_UNIVERSAL;
        }
        // CMaNGOS HandleMessagechatOpcode: SPELL_AURA_MOD_LANGUAGE overwrites lang.
        if (player.hasModLanguage()) {
            lang = player.modLanguage();
        }
        int tag = 0;
        if (type == 0x01 || type == 0x06) {
            double range = type == 0x06 ? world.config.yellRange() : world.config.sayRange();
            byte[] pkt = ChatHandler.chatPacket(type, lang, player.guid, player.guid, msg, tag);
            s.send(Opcodes.SMSG_MESSAGECHAT, pkt);
            Broadcaster.nearby(world.map(player.mapId, player.instanceId), player, range, Opcodes.SMSG_MESSAGECHAT, pkt);
        } else if (type == 0x07) {
            Player to = world.maps.playerByName(target);
            if (to != null && to.session != null) {
                to.session.send(Opcodes.SMSG_MESSAGECHAT,
                        ChatHandler.chatPacket(0x07, lang, player.guid, to.guid, msg, 0));
                s.send(Opcodes.SMSG_MESSAGECHAT,
                        ChatHandler.chatPacket(0x09, lang, player.guid, to.guid, msg, 0));
            }
        } else if (player.group != null) {
            groupChat(player, type, ChatHandler.chatPacket(type, lang, player.guid, player.guid, msg, 0));
        }
    }

    /** Party chat stays in the subgroup; the leader has a color of its own and a warning is for who manages the raid. */
    private static void groupChat(Player from, int type, byte[] pkt) {
        Group g = from.group;
        boolean allowed = switch (type) {
            case CHAT_PARTY -> true;
            case CHAT_RAID -> g.raid;
            case CHAT_RAID_LEADER -> g.raid && g.leads(from);
            case CHAT_RAID_WARNING -> !g.raid || g.manages(from);
            default -> false;
        };
        if (!allowed) {
            return;
        }
        for (Player m : g.members) {
            if (m.session != null && (type != CHAT_PARTY || g.subgroupOf(m) == g.subgroupOf(from))) {
                m.session.send(Opcodes.SMSG_MESSAGECHAT, pkt);
            }
        }
    }

    /** ChatHandler::HandleEmoteOpcode → Unit::HandleEmoteCommand (SMSG_EMOTE to set). */
    public static void emote(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        Player player = s.player();
        int emote = in.getU32();
        if (player.ghost || !player.alive()) {
            return;
        }
        if ((player.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_PREVENT_ANIM) != 0) {
            return;
        }
        if (emote != 0 && emote != 3) {
            return;
        }
        world.spells.cancelCast(player, 0);
        WowBuffer out = new WowBuffer(12);
        out.putU32(emote);
        out.putU64(player.guid);
        byte[] pkt = out.array();
        s.send(Opcodes.SMSG_EMOTE, pkt);
        for (Player o : world.map(player.mapId, player.instanceId).nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (o.session != null) {
                o.session.send(Opcodes.SMSG_EMOTE, pkt);
            }
        }
    }

    public static void nameQuery(WorldSession s, World world, WowBuffer in) {
        long guid = in.getU64();
        Player p = world.maps.playerByGuid(guid);
        if (p == null && s.player() != null && s.player().guid == guid) {
            p = s.player();
        }
        if (p == null) {
            p = companionCharacter(s.player(), guid);
        }
        if (p == null && guid >>> 32 == 0) {
            String name = world.characters.nameByGuid(guid);
            p = name == null ? null : world.characters.storedByName(name);
        }
        if (p == null) {
            // SendNameQueryOpcodeFromDBCallBack: no answer. The client crashes on the portrait of somebody without a race.
            return;
        }
        s.send(Opcodes.SMSG_NAME_QUERY_RESPONSE, namePacket(guid, p));
    }

    /**
     * Offline character behind a companion of the asker or a group mate: its own GUID (party
     * chat sender) or its world body's GUID (text emote sender).
     */
    public static Player companionCharacter(Player asker, long guid) {
        if (asker == null) {
            return null;
        }
        Player hit = companionCharacterOf(asker, guid);
        if (hit == null && asker.group != null) {
            for (Player m : asker.group.members) {
                if (m != null && m != asker && (hit = companionCharacterOf(m, guid)) != null) {
                    break;
                }
            }
        }
        return hit;
    }

    private static Player companionCharacterOf(Player owner, long guid) {
        if (owner.companions == null) {
            return null;
        }
        for (org.tbc.world.companion.Companion c : owner.companions) {
            Player snap = c == null ? null : c.snapshot();
            if (snap == null) {
                continue;
            }
            if (snap.guid == guid || (c.worldBody() != null && c.worldBody().guid == guid)) {
                return snap;
            }
        }
        return null;
    }

    /** Seed one name-cache entry: {@code guid} shows as {@code p}'s name. */
    public static void publishName(WorldSession s, long guid, Player p) {
        if (s != null && p != null) {
            s.send(Opcodes.SMSG_NAME_QUERY_RESPONSE, namePacket(guid, p));
        }
    }

    /** Seed the 8606 name cache so summon titles use this character, not "Unknown". */
    public static void publishName(WorldSession s, Player p) {
        if (s == null || p == null) {
            return;
        }
        s.send(Opcodes.SMSG_NAME_QUERY_RESPONSE, namePacket(p.guid, p));
    }

    private static byte[] namePacket(long guid, Player p) {
        String[] declined = p != null ? p.declinedNames : null;
        WowBuffer out = new WowBuffer(96);
        out.putU64(guid);
        out.putCString(p == null || p.name == null ? "Unknown" : p.name);
        out.putU8(0);
        out.putU32(p == null ? 0 : p.race);
        out.putU32(p == null ? 0 : p.gender);
        out.putU32(p == null ? 0 : p.clazz);
        boolean has = declined != null && declined.length == PlayerNames.MAX_DECLINED_NAME_CASES
                && declined[0] != null && !declined[0].isEmpty();
        out.putU8(has ? 1 : 0);
        if (has) {
            for (String caseName : declined) {
                out.putCString(caseName == null ? "" : caseName);
            }
        }
        return out.array();
    }

    public static byte[] chatPacket(int type, int lang, long sender, long target, String msg, int tag) {
        WowBuffer b = new WowBuffer(64 + msg.length());
        b.putU8(type);
        b.putU32(lang);
        b.putU64(sender);
        b.putU32(0);
        b.putU64(target);
        byte[] utf = msg.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        b.putU32(utf.length + 1);
        b.putCString(msg);
        b.putU8(tag);
        return b.array();
    }
}
