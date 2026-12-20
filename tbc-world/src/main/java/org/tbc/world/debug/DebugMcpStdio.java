package org.tbc.world.debug;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

/** Cursor stdio MCP: Content-Length frames, proxies JSON-RPC to the world inspect HTTP. */
public final class DebugMcpStdio {
    private DebugMcpStdio() {
    }

    public static void run(int port) throws IOException {
        pumpLoop(System.in, System.out, port);
    }

    /** Test helper: drain frames from {@code in} until EOF. */
    public static void pump(InputStream in, OutputStream out, int port) throws IOException {
        pumpLoop(in, out, port);
    }

    private static void pumpLoop(InputStream in, OutputStream out, int port) throws IOException {
        while (true) {
            String json = readFrame(in);
            if (json == null) {
                return;
            }
            String reply = proxy(json, port);
            if (reply == null || reply.isEmpty()) {
                continue;
            }
            writeFrame(out, reply);
        }
    }

    static String proxy(String json, int port) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
            HttpRequest req = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/mcp"))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> res = client.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 202) {
                return "";
            }
            return res.body();
        } catch (Exception e) {
            Integer id = DebugJson.intField(json, "id");
            String msg = "world inspect unreachable on 127.0.0.1:" + port;
            return "{\"jsonrpc\":\"2.0\",\"id\":" + (id == null ? "null" : id)
                    + ",\"error\":{\"code\":-32000,\"message\":" + DebugJson.quote(msg) + "}}";
        }
    }

    static String readFrame(InputStream in) throws IOException {
        StringBuilder headers = new StringBuilder();
        int seen = 0;
        while (true) {
            int n = in.read();
            if (n < 0) {
                return headers.length() == 0 ? null : null;
            }
            headers.append((char) n);
            if (n == '\n') {
                seen++;
                String h = headers.toString();
                if (h.endsWith("\n\n") || h.endsWith("\r\n\r\n")) {
                    break;
                }
            } else if (n != '\r') {
                seen = 0;
            }
        }
        int len = contentLength(headers.toString());
        if (len < 0) {
            return null;
        }
        byte[] body = in.readNBytes(len);
        if (body.length < len) {
            return null;
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    private static int contentLength(String headers) {
        for (String line : headers.split("\r?\n")) {
            int colon = line.indexOf(':');
            if (colon > 0 && "Content-Length".equalsIgnoreCase(line.substring(0, colon).trim())) {
                try {
                    return Integer.parseInt(line.substring(colon + 1).trim());
                } catch (NumberFormatException e) {
                    return -1;
                }
            }
        }
        return -1;
    }

    static void writeFrame(OutputStream out, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        String header = "Content-Length: " + body.length + "\r\n\r\n";
        out.write(header.getBytes(StandardCharsets.US_ASCII));
        out.write(body);
        out.flush();
    }
}
