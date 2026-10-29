package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * Attack swing / stop, sheath, stand state, and cast entry (CMaNGOS CombatHandler /
 * SpellHandler attack+cast path). Bodies that need session melee timers stay on
 * {@link WorldSession} as package helpers; this type owns OpcodeTable registration.
 */
public final class CombatHandler {
    private CombatHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_ATTACKSWING, CombatHandler::attackSwing)
                .register(Opcodes.CMSG_ATTACKSTOP, CombatHandler::attackStop)
                .register(Opcodes.CMSG_SETSHEATHED, CombatHandler::setSheathed)
                .register(Opcodes.CMSG_STANDSTATECHANGE, CombatHandler::standStateChange)
                .register(Opcodes.CMSG_CAST_SPELL, CombatHandler::castSpell);
    }

    public static void attackSwing(WorldSession s, World world, WowBuffer in) {
        s.handleAttack(world, in);
    }

    public static void attackStop(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        long victim = player.victim;
        boolean dead = !player.alive();
        world.combat.attackStop(player);
        s.send(Opcodes.SMSG_ATTACKSTOP, world.combat.encodeAttackStop(player.guid, victim, dead));
    }

    public static void setSheathed(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int sheath = in.getU32();
        if (sheath >= WorldSession.MAX_SHEATH_STATE) {
            return;
        }
        int bytes2 = player.getInt(UpdateFields.UNIT_FIELD_BYTES_2);
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_2, (bytes2 & ~0xFF) | (sheath & 0xFF));
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.UNIT_FIELD_BYTES_2));
        s.send(upd.opcode(), upd.payload());
        for (Player o : world.map(player.mapId, player.instanceId).nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (o != player && o.session != null) {
                o.session.send(upd.opcode(), upd.payload());
            }
        }
    }

    public static void standStateChange(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int anim = in.getU32();
        switch (anim) {
            case Unit.UNIT_STAND_STATE_STAND,
                    Unit.UNIT_STAND_STATE_SIT,
                    Unit.UNIT_STAND_STATE_SLEEP,
                    Unit.UNIT_STAND_STATE_KNEEL -> s.player().applyStandState(anim);
            default -> {
            }
        }
    }

    public static void castSpell(WorldSession s, World world, WowBuffer in) {
        s.handleCast(world, in);
    }
}
