package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.world.World;

/**
 * CMSG_AREATRIGGER — tavern rest, WSG flag rooms, teleport triggers.
 * Carved from WorldSession to keep the hotspot under the line ratchet.
 */
final class AreaTriggerHandler {
    private AreaTriggerHandler() {}

    static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_AREATRIGGER, AreaTriggerHandler::handle)
                .register(Opcodes.CMSG_VOICE_SESSION_ENABLE, (s, w, in) -> { });
    }

    static void handle(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        int trigger = in.getU32();
        world.content.exploreAreaTrigger(player, world.map(player.mapId, player.instanceId), trigger, s::send);
        if (tryWsgFlagCapture(s, world, trigger)) {
            return;
        }
        // MiscHandler: tavern → SetRestType(IN_TAVERN); do not overwrite city rest.
        if (world.objectMgr.isTavernAreaTrigger(trigger)) {
            if (player.restType != Player.REST_TYPE_IN_CITY) {
                player.setRestType(Player.REST_TYPE_IN_TAVERN, trigger);
            }
            return;
        }
        var at = world.objectMgr.areaTrigger(trigger);
        if (at == null) {
            return;
        }
        int inst = 0;
        if (at.map() != 0 && at.map() != 1 && at.map() != 530) {
            boolean reuse = player.group != null && player.group.bindMap == at.map()
                    && player.group.instanceId != 0;
            inst = reuse ? player.group.instanceId : world.allocInstance();
            if (!player.canEnterNewInstance(inst)) {
                WowBuffer abort = new WowBuffer(5);
                abort.putU32(at.map());
                abort.putU8(0x03);
                s.send(Opcodes.SMSG_TRANSFER_ABORTED, abort.array());
                return;
            }
            if (player.group != null) {
                player.group.bindMap = at.map();
                player.group.instanceId = inst;
            }
            player.instanceId = inst;
            player.addNewInstanceId(inst);
            world.ensureMapSpawns(at.map(), inst);
        } else {
            player.instanceId = 0;
        }
        world.teleport(player, at.map(), at.x(), at.y(), at.z(), at.o());
    }

    /** BattleGroundWS::HandleAreaTrigger → ProcessPlayerFlagScoreEvent. */
    private static boolean tryWsgFlagCapture(WorldSession s, World world, int trigger) {
        Player player = s.player();
        if (player.mapId != 489) {
            return false;
        }
        boolean allianceRoom = trigger == PvpObjectives.AT_WSG_SILVERWING;
        boolean hordeRoom = trigger == PvpObjectives.AT_WSG_WARSONG;
        if (!allianceRoom && !hordeRoom) {
            return false;
        }
        int flagSpell = allianceRoom ? PvpObjectives.WSG_FLAG_A : PvpObjectives.WSG_FLAG_H;
        int flagField = allianceRoom ? PvpObjectives.WS_WSG_A : PvpObjectives.WS_WSG_H;
        int capturesField = allianceRoom ? PvpObjectives.WS_WSG_CAPTURES_A : PvpObjectives.WS_WSG_CAPTURES_H;
        if (player.auras.stream().noneMatch(a -> a.spellId() == flagSpell)) {
            return false;
        }
        world.spells.cancelAura(player, flagSpell);
        s.sendWs(flagField, 0);
        s.sendWs(capturesField, 1);
        return true;
    }
}
