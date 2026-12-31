package org.tbc.world.combat;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.function.BiConsumer;

/**
 * CMaNGOS Unit::AttackStop when the server ends the attack of a player, and not the player. The 8606 client ignores
 * /startattack while it thinks that it attacks, and only SMSG_ATTACKSTOP takes that away (client-re/notes/combat-death.md).
 */
public final class AttackEnd {
    private AttackEnd() {
    }

    /** {@code near} reaches everybody who sees the player, with the player; null for the player alone. */
    public static void force(Player p, BiConsumer<Integer, byte[]> near) {
        long victim = p.victim;
        p.victim = 0;
        p.engagedGuid = 0;
        BiConsumer<Integer, byte[]> own = p.session == null ? (opcode, payload) -> { } : p.session::send;
        own.accept(Opcodes.SMSG_CANCEL_COMBAT, new byte[0]);
        if (victim != 0) {
            (near == null ? own : near).accept(Opcodes.SMSG_ATTACKSTOP, CombatPackets.encodeAttackStop(p.guid, victim, !p.alive()));
        }
    }
}
