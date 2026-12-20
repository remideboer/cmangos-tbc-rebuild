package org.tbc.world.debug;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.world.World;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Localhost inspect HTTP: MCP JSON-RPC tools, bind loopback only. */
class DebugMcpHttpTest {
    private DebugMcpHttp http;

    @AfterEach
    void stop() {
        if (http != null) {
            http.close();
        }
        DebugPacketRing.clear();
    }

    @Test
    void toolsListWhenServerStartedShouldAdvertiseReadOnlyInspectTools() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String body = rpc(http.port(), "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}");
        assertTrue(body.contains("world_status"), body);
        assertTrue(body.contains("list_online"), body);
        assertTrue(body.contains("inspect_player"), body);
        assertTrue(body.contains("recent_packets"), body);
    }

    @Test
    void toolsCallWorldStatusWhenNoPlayersShouldReturnOnlineZero() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String body = rpc(http.port(),
                "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\","
                        + "\"params\":{\"name\":\"world_status\",\"arguments\":{}}}");
        assertTrue(body.contains("online"), body);
        assertTrue(body.contains("0"), body);
    }

    @Test
    void initializeWhenCalledShouldReturnProtocolAndServerName() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String body = rpc(http.port(),
                "{\"jsonrpc\":\"2.0\",\"id\":0,\"method\":\"initialize\",\"params\":{}}");
        assertTrue(body.contains("protocolVersion"), body);
        assertTrue(body.contains("tbc-world-debug"), body);
    }

    @Test
    void bindAddressShouldBeLoopback() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        assertEquals("127.0.0.1", http.bindHost());
    }

    private static String rpc(int port, String json) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, res.statusCode(), res.body());
        return res.body();
    }
}
