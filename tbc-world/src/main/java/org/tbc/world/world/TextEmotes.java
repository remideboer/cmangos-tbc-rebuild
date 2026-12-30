package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.dbscript.EventAiCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.charset.StandardCharsets;
import java.util.Set;

/** /wave and the like (WorldSession::HandleTextEmoteOpcode): the gesture, the line in the chat, and the NPC's answer. */
public final class TextEmotes {
    /** ListenRange.TextEmote. */
    private static final double RANGE = 25;
    /** SharedDefines.h EMOTE_STATE_SLEEP, SIT and KNEEL: the client changes its stand state itself. */
    private static final Set<Integer> POSES = Set.of(0, 12, 13, 68);

    private TextEmotes() {
    }

    /** @return false when the player cannot make this emote */
    public static boolean perform(World world, Player p, int textEmote, int num, long targetGuid) {
        int gesture = world.objectMgr.dbScriptData.gesture(textEmote);
        if (!p.alive() || gesture < 0) {
            return false;
        }
        GameMap map = world.map(p.mapId, p.instanceId);
        if (!POSES.contains(gesture)) {
            EventAiCommands.emote(world, map, p, gesture);
        }
        Unit target = targetGuid == 0L ? null : world.maps.unitByGuid(map, targetGuid);
        byte[] line = packet(p.guid, textEmote, num, target == null ? "" : target.name);
        Broadcaster.toPlayer(p, Opcodes.SMSG_TEXT_EMOTE, line);
        for (Player other : map.nearbyPlayers(p, RANGE)) {
            if (other != p) {
                Broadcaster.toPlayer(other, Opcodes.SMSG_TEXT_EMOTE, line);
            }
        }
        if (target instanceof Creature c && c.alive()) {
            NpcEvents.emote(c, world.maps.unitByGuid(map, c.victim), p, textEmote, new CreatureCasts(world, map));
        }
        return true;
    }

    /** SMSG_TEXT_EMOTE: the length of the name counts its closing zero. */
    public static byte[] packet(long sender, int textEmote, int num, String targetName) {
        WowBuffer out = new WowBuffer(32 + targetName.length());
        out.putU64(sender);
        out.putU32(textEmote);
        out.putU32(num);
        out.putU32(targetName.getBytes(StandardCharsets.UTF_8).length + 1);
        out.putCString(targetName);
        return out.array();
    }
}
