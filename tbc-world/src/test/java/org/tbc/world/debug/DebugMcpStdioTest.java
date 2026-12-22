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

    @Test
    void newlineJsonWhenClaudeStdioShouldAnswerOneLinePerMessage() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String init = "{\"jsonrpc\":\"2.0\",\"id\":0,\"method\":\"initialize\","
                + "\"params\":{\"protocolVersion\":\"2025-06-18\",\"capabilities\":{}}}";
        String note = "{\"jsonrpc\":\"2.0\",\"method\":\"notifications/initialized\"}";
        String list = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        String call = "{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"jvm_status\",\"arguments\":{}}}";
        ByteArrayInputStream in = new ByteArrayInputStream(
                (init + "\n" + note + "\n" + list + "\n" + call + "\n").getBytes(StandardCharsets.UTF_8));
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DebugMcpStdio.pump(in, out, http.port());
        String reply = out.toString(StandardCharsets.UTF_8);
        String[] lines = reply.trim().split("\n");
        assertTrue(lines.length == 3, reply);
        assertTrue(!reply.contains("Content-Length"), reply);
        assertTrue(lines[0].contains("2025-06-18"), "echoes the client's protocol version: " + lines[0]);
        assertTrue(lines[1].contains("tick_metrics") && lines[1].contains("jvm_status"), lines[1]);
        assertTrue(lines[2].contains("heapUsedMb"), lines[2]);
    }

    @Test
    void tickMetricsToolShouldReportOffOrTheLiveSnapshot() throws Exception {
        World world = World.inMemory();
        http = DebugMcpHttp.start(world, 0);
        String call = "{\"jsonrpc\":\"2.0\",\"id\":5,\"method\":\"tools/call\","
                + "\"params\":{\"name\":\"tick_metrics\",\"arguments\":{}}}";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        DebugMcpStdio.pump(new ByteArrayInputStream((call + "\n").getBytes(StandardCharsets.UTF_8)), out, http.port());
        assertTrue(out.toString(StandardCharsets.UTF_8).contains("TickMetrics = 1"), out.toString());
        org.tbc.world.world.TickMetrics.configure(true, 100, 60);
        try {
            org.tbc.world.world.WorldTicker t = new org.tbc.world.world.WorldTicker().step("x", d -> { });
            for (int i = 0; i < 25; i++) {
                t.tick(50);
            }
            out.reset();
            DebugMcpStdio.pump(new ByteArrayInputStream((call + "\n").getBytes(StandardCharsets.UTF_8)), out,
                    http.port());
            String reply = out.toString(StandardCharsets.UTF_8);
            assertTrue(reply.contains("p99Ms") && reply.contains("\\\"x\\\""), reply);
        } finally {
            org.tbc.world.world.TickMetrics.configure(false, 100, 60);
        }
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
