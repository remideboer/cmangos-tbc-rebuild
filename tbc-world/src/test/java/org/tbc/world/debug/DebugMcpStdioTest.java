package org.tbc.world.debug;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.world.World;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cursor stdio MCP: Content-Length frames, proxy to the live inspect HTTP. */
class DebugMcpStdioTest {
    private DebugMcpHttp http;

    @AfterEach
    void stop() {
        if (http != null) {
            http.close();
        }
    }

    @Test
    void toolsListWhenWorldHttpUpShouldProxyInspectTools() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String req = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DebugMcpStdio.pump(frame(req), out, http.port());
        String reply = out.toString(StandardCharsets.UTF_8);
        assertTrue(reply.contains("world_status"), reply);
        assertTrue(reply.contains("Content-Length:"), reply);
    }

    @Test
    void toolsCallWhenWorldHttpDownShouldReturnErrorWithoutThrowing() throws Exception {
        String req = "{\"jsonrpc\":\"2.0\",\"id\":3,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"world_status\",\"arguments\":{}}}";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DebugMcpStdio.pump(frame(req), out, 1);
        String reply = out.toString(StandardCharsets.UTF_8);
        assertTrue(reply.toLowerCase().contains("unreachable")
                || reply.toLowerCase().contains("error"), reply);
    }

    private static ByteArrayInputStream frame(String json) {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String header = "Content-Length: " + body.length + "\r\n\r\n";
        byte[] h = header.getBytes(StandardCharsets.US_ASCII);
        byte[] all = new byte[h.length + body.length];
        System.arraycopy(h, 0, all, 0, h.length);
        System.arraycopy(body, 0, all, h.length, body.length);
        return new ByteArrayInputStream(all);
    }
}
