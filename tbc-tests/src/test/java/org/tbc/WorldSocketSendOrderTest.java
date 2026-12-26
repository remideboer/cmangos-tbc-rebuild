package org.tbc;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.EventLoopGroup;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.tbc.common.AuthCrypt;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.WorldSocket;
import org.tbc.world.world.World;

import java.io.DataInputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Every S2C header is encrypted on top of the one before it, so packets must leave in the order in which
 * they were encrypted. Netty queues a write from the world thread but performs one from the network thread
 * at once; an answer to CMSG_PING could therefore overtake a packet that was encrypted earlier.
 */
class WorldSocketSendOrderTest {
    private static final byte[] KEY = new byte[40];

    static {
        Arrays.fill(KEY, (byte) 0x7A);
    }

    private final EventLoopGroup group = new NioEventLoopGroup(1);
    private final CompletableFuture<Channel> accepted = new CompletableFuture<>();
    private final WorldSocket socket = new WorldSocket(World.inMemory());
    private final AuthCrypt clientCrypt = new AuthCrypt();
    private Socket client;
    private DataInputStream in;

    @BeforeEach
    void connect() throws Exception {
        Channel server = new ServerBootstrap().group(group).channel(NioServerSocketChannel.class)
                .childHandler(new ChannelInitializer<>() {
                    @Override
                    protected void initChannel(Channel ch) {
                        ch.pipeline().addLast(socket);
                        accepted.complete(ch);
                    }
                }).bind(InetAddress.getLoopbackAddress(), 0).sync().channel();
        client = new Socket(InetAddress.getLoopbackAddress(), ((InetSocketAddress) server.localAddress()).getPort());
        client.setSoTimeout(5_000);
        in = new DataInputStream(client.getInputStream());
        assertEquals(Opcodes.SMSG_AUTH_CHALLENGE, nextOpcode());
        socket.initCrypt(KEY);
        clientCrypt.init(KEY);
    }

    @AfterEach
    void stop() throws IOException {
        client.close();
        group.shutdownGracefully(0, 1, TimeUnit.SECONDS);
    }

    @Test
    @DisplayName("TP-SL34-645: an answer from the network thread does not overtake a packet of the world")
    void sendWhenTheNetworkThreadAnswersWhileTheWorldSendsShouldKeepTheOrder() throws Exception {
        onNetworkThread(() -> {
            Thread worldThread = new Thread(() -> socket.send(Opcodes.SMSG_CHAR_ENUM, new byte[]{1}));
            worldThread.start();
            worldThread.join();
            socket.send(Opcodes.SMSG_PONG, new byte[]{2, 0, 0, 0});
        });

        assertEquals(Opcodes.SMSG_CHAR_ENUM, nextOpcode());
        assertEquals(Opcodes.SMSG_PONG, nextOpcode());
    }

    @Test
    @DisplayName("TP-SL34-646: a refusal still reaches the client before the connection closes")
    void closeWhenAPacketWasJustSentShouldDeliverItFirst() throws Exception {
        onNetworkThread(() -> {
            socket.send(Opcodes.SMSG_AUTH_RESPONSE, new byte[]{0x0D});
            socket.close();
        });

        assertEquals(Opcodes.SMSG_AUTH_RESPONSE, nextOpcode());
        assertEquals(-1, in.read(), "the connection is closed");
    }

    private interface Step {
        void run() throws Exception;
    }

    private void onNetworkThread(Step step) throws Exception {
        accepted.get(5, TimeUnit.SECONDS).eventLoop().submit(() -> {
            step.run();
            return null;
        }).get(5, TimeUnit.SECONDS);
    }

    /** Reads one packet the way the client does; after a swap the opcode is garbage and the size means nothing. */
    private int nextOpcode() throws IOException {
        byte[] header = new byte[4];
        in.readFully(header);
        clientCrypt.decryptServerHeader(header);
        int size = ((header[0] & 0xFF) << 8) | (header[1] & 0xFF);
        int opcode = (header[2] & 0xFF) | ((header[3] & 0xFF) << 8);
        if (Opcodes.valid(opcode)) {
            in.readFully(new byte[size - 2]);
        }
        return opcode;
    }
}
