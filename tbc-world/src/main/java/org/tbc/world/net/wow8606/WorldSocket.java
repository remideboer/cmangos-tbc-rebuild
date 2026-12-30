package org.tbc.world.net.wow8606;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelInboundHandlerAdapter;
import org.tbc.common.AuthCrypt;
import org.tbc.common.WorldHeader;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.concurrent.ThreadLocalRandom;

/**
 * The network side of one connection to the world server: cuts the incoming bytes into packets, decrypts and encrypts
 * the headers, and hands every packet to the world.
 *
 * <p>It runs on a network thread. Packets therefore wait in a queue for the world thread, except the login, the ping
 * and the keep-alive.
 *
 * <p>Changes when: the transport or the framing changes. What a packet means is up to {@link WorldSession}.
 * <p>Works with: {@link WorldSession} (one per connection), {@link AuthCrypt} (the headers), {@link WorldHeader}
 * (sizes), {@link World} (takes the packets).
 */
public final class WorldSocket extends ChannelInboundHandlerAdapter implements PacketSink {
    private final World world;
    private final AuthCrypt crypt = new AuthCrypt();
    /**
     * CMaNGOS WorldSocket.cpp SendPacket: encrypt is thread-unsafe under map/Netty races.
     * Encrypting and queueing happen under this lock, so packets leave in the order of their encryption.
     */
    private final Object sendLock = new Object();
    private WorldSession session;
    private ChannelHandlerContext ctx;
    private ByteBuf acc;
    private byte[] pendingHdr;

    public WorldSocket(World world) {
        this.world = world;
    }

    @Override
    public void channelActive(ChannelHandlerContext ctx) {
        this.ctx = ctx;
        this.acc = ctx.alloc().buffer();
        int seed = ThreadLocalRandom.current().nextInt();
        session = new WorldSession(this, seed);
        session.sendChallenge();
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object msg) {
        ByteBuf buf = (ByteBuf) msg;
        try {
            acc.writeBytes(buf);
        } finally {
            buf.release();
        }
        while (true) {
            if (pendingHdr == null) {
                if (acc.readableBytes() < WorldHeader.CLIENT_HEADER) {
                    return;
                }
                pendingHdr = new byte[WorldHeader.CLIENT_HEADER];
                acc.readBytes(pendingHdr);
                if (crypt.isInitialized()) {
                    crypt.decryptRecv(pendingHdr);
                }
            }
            int size = ((pendingHdr[0] & 0xFF) << 8) | (pendingHdr[1] & 0xFF);
            int opcode = (pendingHdr[2] & 0xFF) | ((pendingHdr[3] & 0xFF) << 8)
                    | ((pendingHdr[4] & 0xFF) << 16) | ((pendingHdr[5] & 0xFF) << 24);
            if (!WorldHeader.validClientSize(size) || !Opcodes.valid(opcode)) {
                ctx.close();
                return;
            }
            int payloadLen = size - 4;
            if (acc.readableBytes() < payloadLen) {
                return;
            }
            byte[] payload = new byte[payloadLen];
            acc.readBytes(payload);
            acc.discardReadBytes();
            pendingHdr = null;
            String who = session.player() == null ? "-" : session.player().name;
            org.tbc.world.debug.DebugPacketRing.record(who, "C2S", opcode, Opcodes.name(opcode), payloadLen);
            // WorldSocket.cpp OnRead: AUTH_SESSION, PING, KEEP_ALIVE are not QueuePacket.
            if (opcode == Opcodes.CMSG_PING || opcode == Opcodes.CMSG_AUTH_SESSION
                    || opcode == Opcodes.CMSG_KEEP_ALIVE) {
                session.handle(world, opcode, payload);
            } else {
                world.queuePacket(session, opcode, payload);
            }
        }
    }

    @Override
    public void send(int opcode, byte[] payload) {
        if (ctx == null || !ctx.channel().isActive()) {
            return;
        }
        String who = session == null || session.player() == null ? "-" : session.player().name;
        int len = payload == null ? 0 : payload.length;
        org.tbc.world.debug.DebugPacketRing.record(who, "S2C", opcode, Opcodes.name(opcode), len);
        byte[] pkt = org.tbc.common.WorldHeader.serverPacket(opcode, payload);
        synchronized (sendLock) {
            if (crypt.isInitialized()) {
                crypt.encryptSend(pkt);
            }
            // Always through the queue: Netty would let a write from its own thread (SMSG_PONG) overtake
            // the queued writes of the world thread, and the client would then decrypt garbage opcodes.
            ctx.executor().execute(() -> ctx.writeAndFlush(ctx.alloc().buffer(pkt.length).writeBytes(pkt)));
        }
    }

    @Override
    public void initCrypt(byte[] sessionKey) {
        synchronized (sendLock) {
            crypt.init(sessionKey);
        }
    }

    @Override
    public void close() {
        if (ctx != null && ctx.channel().isActive()) {
            // Behind the packets that are still queued, such as the refusal that explains the hang-up.
            ctx.executor().execute(ctx::close);
        }
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        if (session != null) {
            session.markSocketClosed();
        }
        if (acc != null) {
            acc.release();
        }
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        ctx.close();
    }
}
