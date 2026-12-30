package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Rest;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.pvp.PvpObjectives;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

/**
 * The client says that the player walked into a marked place (CMSG_AREATRIGGER): the rest in an inn, the flag rooms of
 * Warsong Gulch, the entrance of a dungeon.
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
        var map = world.map(player.mapId, player.instanceId);
        if (map.instance != null) {
            map.instance.onAreaTrigger(player, trigger);
        }
        // MiscHandler: tavern → SetRestType(IN_TAVERN); do not overwrite city rest.
        if (world.objectMgr.isTavernAreaTrigger(trigger)) {
            if (player.rest.restType != Rest.REST_TYPE_IN_CITY) {
                player.rest.setRestType(Rest.REST_TYPE_IN_TAVERN, trigger);
            }
            return;
        }
        var at = world.objectMgr.areaTrigger(trigger);
        if (at == null) {
            return;
        }
        if (world.instances.isDungeon(at.map()) && !player.canEnterNewInstance(world.instances.idFor(player, at.map()))) {
            WowBuffer abort = new WowBuffer(5);
            abort.putU32(at.map());
            abort.putU8(0x03);
            s.send(Opcodes.SMSG_TRANSFER_ABORTED, abort.array());
            return;
        }
        Teleports.teleport(world, player, at.map(), at.x(), at.y(), at.z(), at.o());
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
        AuraRemoval.cancel(player, flagSpell);
        BattlegroundHandler.worldState(s, flagField, 0);
        BattlegroundHandler.worldState(s, capturesField, 1);
        return true;
    }
}
