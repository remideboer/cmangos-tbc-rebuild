package org.tbc.world.debug;

import com.sun.net.httpserver.HttpServer;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;

/** Loopback HTTP MCP endpoint. Bound only to 127.0.0.1. */
public final class DebugMcpHttp implements AutoCloseable {
    private final HttpServer server;
    private final String bindHost;
    private final int port;

    private DebugMcpHttp(HttpServer server, String bindHost, int port) {
        this.server = server;
        this.bindHost = bindHost;
        this.port = port;
    }

    public static DebugMcpHttp start(World world, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/mcp", exchange -> {
            byte[] body = exchange.getRequestBody().readAllBytes();
            String req = new String(body, StandardCharsets.UTF_8);
            String res = DebugMcpRpc.handle(world, req);
            if (res == null || res.isEmpty()) {
                exchange.sendResponseHeaders(202, -1);
                exchange.close();
                return;
            }
            byte[] out = res.getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.createContext("/health", exchange -> {
            byte[] out = "{\"ok\":true}".getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, out.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(out);
            }
        });
        server.start();
        int bound = server.getAddress().getPort();
        return new DebugMcpHttp(server, "127.0.0.1", bound);
    }

    public int port() {
        return port;
    }

    public String bindHost() {
        return bindHost;
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
