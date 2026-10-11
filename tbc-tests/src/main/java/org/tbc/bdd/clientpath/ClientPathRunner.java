package org.tbc.bdd.clientpath;

import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * Replays exported 8606 client reactions against {@link WowClientDouble}.
 * Does not replace lab {@code p0_client}; {@code ui_visible: true} paths still need a human click.
 */
public final class ClientPathRunner {
    private static final int MAX_REACTIONS = 64;
    private static final int CLIENT_TIME_MS = 1000;

    private ClientPathRunner() {}

    /**
     * Scan S2C captured on {@code client} from index 0 and send matching C2S.
     * Newly appended S2C from those C2S are scanned too (until idle or cap).
     *
     * @return number of C2S packets sent
     */
    public static int react(WowClientDouble client, World world, ClientPath path) {
        return reactFrom(client, world, path, 0);
    }

    public static int reactFrom(WowClientDouble client, World world, ClientPath path, int fromIndex) {
        int i = fromIndex;
        int sent = 0;
        while (i < client.opcodes.size() && sent < MAX_REACTIONS) {
            int opcode = client.opcodes.get(i);
            byte[] s2c = client.payloads.get(i);
            i++;
            var kind = path.payloadFor(opcode);
            if (kind.isEmpty()) {
                continue;
            }
            int c2sOpcode = c2sOpcode(opcode, kind.get());
            byte[] c2s = build(client, s2c, kind.get());
            client.handle(world, c2sOpcode, c2s);
            sent++;
        }
        return sent;
    }

    private static int c2sOpcode(int s2cOpcode, PayloadKind kind) {
        return switch (kind) {
            case TELEPORT_ACK -> Opcodes.MSG_MOVE_TELEPORT_ACK;
            case WORLDPORT_ACK -> Opcodes.MSG_MOVE_WORLDPORT_ACK;
            case FORCE_ROOT_ACK -> Opcodes.CMSG_FORCE_MOVE_ROOT_ACK;
            case FORCE_UNROOT_ACK -> Opcodes.CMSG_FORCE_MOVE_UNROOT_ACK;
            case EMPTY -> throw new IllegalStateException(
                    "EMPTY payload needs an explicit C2S opcode mapping; got S2C " + Opcodes.name(s2cOpcode));
        };
    }

    private static byte[] build(WowClientDouble client, byte[] s2c, PayloadKind kind) {
        Player p = client.session().player();
        return switch (kind) {
            case EMPTY, WORLDPORT_ACK -> new byte[0];
            case TELEPORT_ACK -> teleportAck(p.guid, s2c);
            case FORCE_ROOT_ACK, FORCE_UNROOT_ACK -> forceAck(p, s2c);
        };
    }

    /** movement.md: C2S MSG_MOVE_TELEPORT_ACK = raw guid + counter + time. */
    private static byte[] teleportAck(long guid, byte[] s2c) {
        int counter = counterAfterPackedGuid(s2c);
        WowBuffer ack = new WowBuffer(16);
        ack.putU64(guid);
        ack.putU32(counter);
        ack.putU32(CLIENT_TIME_MS);
        return ack.array();
    }

    /** movement.md: C2S force ACK = raw guid + counter + MovementInfo. */
    private static byte[] forceAck(Player p, byte[] s2c) {
        int counter = counterAfterPackedGuid(s2c);
        MovementInfo m = new MovementInfo();
        m.x = p.x;
        m.y = p.y;
        m.z = p.z;
        m.o = p.o;
        WowBuffer ack = new WowBuffer(64);
        ack.putU64(p.guid);
        ack.putU32(counter);
        m.write(ack, false, p.guid, CLIENT_TIME_MS);
        return ack.array();
    }

    private static int counterAfterPackedGuid(byte[] s2c) {
        if (s2c == null || s2c.length < 2) {
            return 0;
        }
        int off = WowClientDouble.skipPackedGuid(s2c, 0);
        if (off + 4 > s2c.length) {
            return 0;
        }
        return WowClientDouble.u32le(s2c, off);
    }
}
