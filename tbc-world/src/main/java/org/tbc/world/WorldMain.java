package org.tbc.world;

import io.netty.bootstrap.ServerBootstrap;
import io.netty.channel.ChannelInitializer;
import io.netty.channel.ChannelOption;
import io.netty.channel.nio.NioEventLoopGroup;
import io.netty.channel.socket.SocketChannel;
import io.netty.channel.socket.nio.NioServerSocketChannel;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.common.DbPool;
import org.tbc.world.gamedata.WorldDbPool;
import org.tbc.world.debug.DebugMcpHost;
import org.tbc.world.debug.DebugMcpStdio;
import org.tbc.world.net.wow8606.WorldSocket;
import org.tbc.world.world.World;
import org.tbc.world.world.WorldConfig;

import java.nio.file.Path;

/**
 * Starts the world server: reads the settings, opens the databases, builds the world, and listens for clients until
 * the process ends. On the way out it saves the players, also after a stop signal.
 *
 * <p>Changes when: the world server needs something else at its start or its end.
 * <p>Works with: {@link Conf} (conf/mangosd.conf), {@link World} (runs on its own thread), {@link WorldSocket} (one
 * per connection), {@link DebugMcpHost} (looks into the running world).
 */
public final class WorldMain {
    private static final Logger log = LoggerFactory.getLogger(WorldMain.class);

    public static void main(String[] args) throws Exception {
        if (args.length > 0 && "--mcp-stdio".equals(args[0])) {
            int port = WorldConfig.DEFAULT_DEBUG_MCP_PORT;
            if (args.length > 1) {
                port = Integer.parseInt(args[1]);
            }
            DebugMcpStdio.run(port);
            return;
        }
        Path confFile = Path.of(args.length > 0 ? args[0] : "conf/mangosd.conf");
        Conf conf = Conf.load(confFile, "Mangosd_");
        if (conf.getBool("Ra.Enable", false) || conf.getBool("SOAP.Enabled", false)) {
            log.info("RA/SOAP stay off (vision-Out, TP-NEG)");
        }
        DbPool login = new DbPool(conf.db("LoginDatabaseInfo"), "world-login");
        WorldDbPool worldDb = new WorldDbPool(conf.db("WorldDatabaseInfo"), "world-mangos");
        DbPool chars = new DbPool(conf.db("CharacterDatabaseInfo"), "world-chars");
        DbPool logs = new DbPool(conf.db("LogsDatabaseInfo"), "world-logs");
        log.info("{}", BuildInfo.current().line());
        World world = started(conf, login, worldDb, chars);
        org.tbc.world.HunterBeastControl.watchConf(confFile);
        world.testers.refreshAtStart(world);
        DebugMcpHost.attach(world, confFile);
        world.surfaces().tiles().start();
        Thread tick = new Thread(world, "WorldRunnable");
        tick.setDaemon(false);
        tick.start();
        Thread stopHook = stopHook(world);
        Runtime.getRuntime().addShutdownHook(stopHook);
        int port = conf.getInt("WorldServerPort", 8085);
        String bind = conf.get("BindIP", "0.0.0.0");
        NioEventLoopGroup boss = new NioEventLoopGroup(1);
        NioEventLoopGroup worker = new NioEventLoopGroup();
        try {
            ServerBootstrap b = new ServerBootstrap();
            b.group(boss, worker)
                    .channel(NioServerSocketChannel.class)
                    .childOption(ChannelOption.TCP_NODELAY, true)
                    .childHandler(new ChannelInitializer<SocketChannel>() {
                        @Override
                        protected void initChannel(SocketChannel ch) {
                            ch.pipeline().addLast(new WorldSocket(world));
                        }
                    });
            log.info("tbc-world listening {}:{} tick {}ms", bind, port, World.TICK_MS);
            b.bind(bind, port).sync().channel().closeFuture().sync();
        } finally {
            Runtime.getRuntime().removeShutdownHook(stopHook);
            DebugMcpHost.stop();
            world.stop();
            tick.interrupt();
            boss.shutdownGracefully();
            worker.shutdownGracefully();
            login.close();
            worldDb.close();
            chars.close();
            logs.close();
        }
    }

    /** A server that lacks something it needs does not run at all: exit code 1, with every reason in the log. */
    private static World started(Conf conf, DbPool login, WorldDbPool worldDb, DbPool chars) {
        try {
            World world = new World(conf, login, worldDb, chars);
            worldDb.startIsOver();
            return world;
        } catch (IllegalStateException e) {
            log.error("{}", e.getMessage(), e.getCause());
            System.exit(1);
            throw e;
        }
    }

    /** SIGTERM, as from {@code docker compose stop}, skips the finally block above: save the players here. */
    static Thread stopHook(World world) {
        return new Thread(() -> {
            log.info("tbc-world stopping");
            world.stop();
            log.info("tbc-world stopped, characters saved");
        }, "world-stop");
    }
}
