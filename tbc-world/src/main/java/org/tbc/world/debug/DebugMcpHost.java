package org.tbc.world.debug;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Conf;
import org.tbc.world.world.World;
import org.tbc.world.world.WorldConfig;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Starts/stops the loopback inspect HTTP when {@code DebugMcp.Enable} in the watched conf changes.
 * Does not grow {@link World}.
 */
public final class DebugMcpHost {
    private static final Logger log = LoggerFactory.getLogger(DebugMcpHost.class);
    private static volatile boolean running;
    private static Thread thread;
    private static DebugMcpHttp http;
    private static int boundPort = -1;

    private DebugMcpHost() {
    }

    public static boolean listening() {
        return http != null;
    }

    public static synchronized void attach(World world, Path confFile) {
        stop();
        running = true;
        thread = new Thread(() -> loop(world, confFile), "DebugMcpHost");
        thread.setDaemon(true);
        thread.start();
    }

    public static synchronized void stop() {
        running = false;
        if (thread != null) {
            thread.interrupt();
            thread = null;
        }
        closeHttp();
    }

    private static void loop(World world, Path confFile) {
        while (running) {
            try {
                apply(world, confFile);
                Thread.sleep(500);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            } catch (Exception e) {
                log.warn("debug mcp host {}", e.getMessage());
            }
        }
    }

    private static synchronized void apply(World world, Path confFile) throws Exception {
        boolean enable = false;
        int port = WorldConfig.DEFAULT_DEBUG_MCP_PORT;
        if (confFile != null && Files.exists(confFile)) {
            Conf conf = Conf.load(confFile, "Mangosd_");
            enable = conf.getBool("DebugMcp.Enable", false);
            port = conf.getInt("DebugMcp.Port", WorldConfig.DEFAULT_DEBUG_MCP_PORT);
        } else if (world != null) {
            enable = world.config.debugMcpEnable();
            port = world.config.debugMcpPort();
        }
        if (!enable) {
            closeHttp();
            return;
        }
        if (http != null && boundPort == port) {
            return;
        }
        closeHttp();
        http = DebugMcpHttp.start(world, port);
        boundPort = http.port();
        log.info("debug MCP inspect http://127.0.0.1:{}/mcp", boundPort);
    }

    private static void closeHttp() {
        if (http != null) {
            http.close();
            http = null;
            boundPort = -1;
        }
    }
}
