package org.tbc.auth;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.Channel;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.h2.tools.RunScript;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Bn;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.common.Srp6;
import org.tbc.world.net.wow8606.WorldSocket;
import org.tbc.world.session.CompanionSwapLab;
import org.tbc.world.world.World;

import java.io.InputStreamReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.util.Locale;
import java.util.Scanner;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Local test process only. Uses the normal login and world handlers, never a configured database. */
public final class SwapLabRealm implements AutoCloseable {
    private static final Logger log = LoggerFactory.getLogger(SwapLabRealm.class);
    private final DbPool db = new DbPool("jdbc:h2:mem:" + UUID.randomUUID() + ";MODE=MySQL", "sa", "", "swap-lab");
    private final NioEventLoopGroup loops = new NioEventLoopGroup(2);
    private final String code = Integer.toString(new SecureRandom().nextInt(10000000, 100000000));
    private World world;
    private Channel loginChannel;
    private Channel worldChannel;

    void start(int loginPort, int worldPort) throws Exception {
        try (var c = db.get(); var schema = new InputStreamReader(
                SwapLabRealm.class.getResourceAsStream("/companion-swap-lab.sql"), StandardCharsets.UTF_8)) {
            RunScript.execute(c, schema);
            var verifier = Srp6.makeVerifier("SWAPLAB", code);
            try (var insert = c.prepareStatement("INSERT INTO account (id,username,v,s,token) VALUES (1,'SWAPLAB',?,?,'')")) {
                insert.setString(1, Bn.leToBeHex(verifier.vLe()));
                insert.setString(2, Bn.leToBeHex(verifier.salt()));
                insert.executeUpdate();
            }
        }
        var config = SwapLabRealm.class.getResource("/companion-swap-lab.conf");
        world = new World(Conf.load(Path.of(config.toURI()), null), db, null, null);
        new CompanionSwapLab(world, 1);
        worldChannel = listen(worldPort, new ChannelInitializer<SocketChannel>() {
            @Override protected void initChannel(SocketChannel ch) {
                ch.pipeline().addLast(new WorldSocket(world));
            }
        });
        try (var c = db.get(); var update = c.prepareStatement("UPDATE realmlist SET port=? WHERE id=1")) {
            update.setInt(1, worldAddress().getPort());
            update.executeUpdate();
        }
        loginChannel = listen(loginPort, new ChannelInitializer<SocketChannel>() {
            @Override protected void initChannel(SocketChannel ch) {
                ch.pipeline().addLast(new AuthHandler(db, ch.alloc()));
            }
        });
    }

    private Channel listen(int port, ChannelInitializer<SocketChannel> initializer) throws InterruptedException {
        return new ServerBootstrap().group(loops).channel(NioServerSocketChannel.class)
                .childHandler(initializer).bind("127.0.0.1", port).sync().channel();
    }

    InetSocketAddress authAddress() {
        return (InetSocketAddress) loginChannel.localAddress();
    }

    InetSocketAddress worldAddress() {
        return (InetSocketAddress) worldChannel.localAddress();
    }

    World world() {
        return world;
    }

    @Override public void close() {
        if (loginChannel != null) loginChannel.close().syncUninterruptibly();
        if (worldChannel != null) worldChannel.close().syncUninterruptibly();
        loops.shutdownGracefully(0, 2, TimeUnit.SECONDS).syncUninterruptibly();
        if (world != null) world.stop();
        db.close();
    }

    public static void main(String[] args) throws Exception {
        var console = System.console();
        if (console == null) throw new IllegalStateException("Start in a private interactive terminal");
        try (var realm = new SwapLabRealm()) {
            realm.start(13724, 18085);
            log.info("Transfer lab ready. CompanionPartyBar Play uses loading transfer (no character select).");
            console.printf("Swap Lab only: 127.0.0.1:13724   Account: SWAPLAB   Temporary password: %s%n", realm.code);
            console.printf("Alder: .companion summon Beryl, /swapcheck, then CompanionPartyBar Play (loading screen).%n");
            console.printf("Expect Beryl local + Alder companion. /logout path still works. Q closes this lab.%n");
            var commands = new LinkedBlockingQueue<String>();
            Thread.startVirtualThread(() -> {
                var input = new Scanner(System.in);
                while (input.hasNextLine()) {
                    String line = input.nextLine().trim().toUpperCase(Locale.ROOT);
                    commands.add(line);
                    if (line.equals("Q")) return;
                }
                commands.add("Q");
            });
            while (true) {
                realm.world.tick(World.TICK_MS);
                String cmd = commands.poll(World.TICK_MS, TimeUnit.MILLISECONDS);
                if (cmd == null) continue;
                if (cmd.equals("Q")) {
                    log.info("Closing swap lab.");
                    return;
                }
                log.info("Use /logout in game and select the other character. Q closes this lab.");
            }
        }
    }
}
