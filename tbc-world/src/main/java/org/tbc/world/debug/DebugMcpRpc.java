package org.tbc.world.debug;

import org.tbc.world.world.World;

/**
 * The debug tools by name, as an AI assistant calls them (MCP over JSON-RPC): reads the question and has it answered.
 *
 * <p>Changes when: there is a new tool, or the MCP protocol changes.
 * <p>Works with: {@link DebugInspect}, {@link DebugJvm} and {@code TickMetrics} (the answers), {@link DebugMcpHttp}
 * (brings the question).
 */
final class DebugMcpRpc {
    private DebugMcpRpc() {
    }

    static String handle(World world, String request) {
        if (request == null || request.isBlank()) {
            return error(null, -32700, "parse error");
        }
        String method = DebugJson.field(request, "method");
        Integer id = DebugJson.intField(request, "id");
        if (method == null) {
            return error(id, -32600, "invalid request");
        }
        if ("notifications/initialized".equals(method) || method.startsWith("notifications/")) {
            return "";
        }
        if ("initialize".equals(method)) {
            String asked = DebugJson.field(request, "protocolVersion");
            String version = asked == null || asked.isBlank() ? "2024-11-05" : asked;
            return result(id, "{\"protocolVersion\":" + DebugJson.quote(version) + ",\"capabilities\":{\"tools\":{}},"
                    + "\"serverInfo\":{\"name\":\"tbc-world-debug\",\"version\":\"0.1.0\"}}");
        }
        if ("ping".equals(method)) {
            return result(id, "{}");
        }
        if ("tools/list".equals(method)) {
            return result(id, toolsList());
        }
        if ("tools/call".equals(method)) {
            return toolsCall(world, id, request);
        }
        return error(id, -32601, "method not found");
    }

    private static String toolsList() {
        return "{\"tools\":["
                + tool("world_status", "Live world flags and online count", "{}")
                + "," + tool("list_online", "Players currently in world", "{}")
                + "," + tool("inspect_player", "Spells, Beast Mastery, pet slot for one online player",
                "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"}},\"required\":[\"name\"]}")
                + "," + tool("recent_packets", "Last C2S/S2C opcodes for a player",
                "{\"type\":\"object\",\"properties\":{\"name\":{\"type\":\"string\"},\"limit\":{\"type\":\"integer\"}}}")
                + "," + tool("tick_metrics", "World tick p50/p95/p99/max, per-section totals and recent slow ticks"
                        + " (needs TickMetrics = 1)", "{}")
                + "," + tool("jvm_status", "Heap, GC counts and pause time, threads, world-thread CPU", "{}")
                + "]}";
    }

    private static String tool(String name, String desc, String schema) {
        String input = schema.equals("{}") ? "{\"type\":\"object\",\"properties\":{}}" : schema;
        return "{\"name\":" + DebugJson.quote(name) + ",\"description\":" + DebugJson.quote(desc)
                + ",\"inputSchema\":" + input + "}";
    }

    private static String toolsCall(World world, Integer id, String request) {
        String name = DebugJson.field(request, "name");
        if (name == null) {
            return error(id, -32602, "missing tool name");
        }
        String text;
        switch (name) {
            case "world_status" -> text = DebugInspect.worldStatus(world);
            case "list_online" -> text = DebugInspect.listOnline(world);
            case "inspect_player" -> text = DebugInspect.inspectPlayer(world, argumentName(request));
            case "tick_metrics" -> text = org.tbc.world.world.TickMetrics.snapshotJson();
            case "jvm_status" -> text = DebugJvm.status();
            case "recent_packets" -> {
                Integer limit = DebugJson.intField(argumentsSlice(request), "limit");
                text = DebugInspect.recentPackets(world, argumentName(request), limit == null ? 20 : limit);
            }
            default -> {
                return error(id, -32601, "unknown tool");
            }
        }
        return result(id, "{\"content\":[{\"type\":\"text\",\"text\":" + DebugJson.quote(text) + "}]}");
    }

    /** Tool name also appears as JSON key {@code name}; player name lives under arguments. */
    private static String argumentName(String request) {
        String args = argumentsSlice(request);
        String n = DebugJson.field(args, "name");
        return n == null ? "" : n;
    }

    private static String argumentsSlice(String request) {
        int i = request.indexOf("\"arguments\"");
        if (i < 0) {
            return request;
        }
        int brace = request.indexOf('{', i);
        if (brace < 0) {
            return request;
        }
        int depth = 0;
        for (int p = brace; p < request.length(); p++) {
            char c = request.charAt(p);
            if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
                if (depth == 0) {
                    return request.substring(brace, p + 1);
                }
            }
        }
        return request.substring(brace);
    }

    private static String result(Integer id, String resultJson) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + (id == null ? "null" : id) + ",\"result\":" + resultJson + "}";
    }

    private static String error(Integer id, int code, String message) {
        return "{\"jsonrpc\":\"2.0\",\"id\":" + (id == null ? "null" : id)
                + ",\"error\":{\"code\":" + code + ",\"message\":" + DebugJson.quote(message) + "}}";
    }
}
