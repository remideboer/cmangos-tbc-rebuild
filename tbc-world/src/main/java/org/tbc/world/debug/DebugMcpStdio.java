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

/**
 * Connects an AI assistant that talks over standard input and output to the HTTP address of the running world. It is a
 * process of its own, started with {@code --mcp-stdio}. It understands both newline-delimited JSON (Claude) and
 * Content-Length frames (Cursor).
 *
 * <p>Changes when: an assistant frames its messages in another way.
 * <p>Works with: {@link DebugMcpHttp} (at the other end, in the world).
 */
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

    private static void pumpLoop(InputStream raw, OutputStream out, int port) throws IOException {
        java.io.PushbackInputStream in = new java.io.PushbackInputStream(raw, 1);
        while (true) {
            int first = skipBlank(in);
            if (first < 0) {
                return;
            }
            // MCP stdio transport: one JSON message per line (Claude). Cursor-style: Content-Length frames.
            boolean lines = first == '{' || first == '[';
            in.unread(first);
            String json = lines ? readLine(in) : readFrame(in);
            if (json == null) {
                return;
            }
            String reply = proxy(json, port);
            if (reply == null || reply.isEmpty()) {
                continue;
            }
            if (lines) {
                writeLine(out, reply);
            } else {
                writeFrame(out, reply);
            }
        }
    }

    private static int skipBlank(java.io.PushbackInputStream in) throws IOException {
        int c;
        do {
            c = in.read();
        } while (c == '\r' || c == '\n' || c == ' ' || c == '\t');
        return c;
    }

    /** One newline-delimited JSON-RPC message (UTF-8). */
    static String readLine(InputStream in) throws IOException {
        java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
        int c;
        while ((c = in.read()) >= 0 && c != '\n') {
            buf.write(c);
        }
        if (c < 0 && buf.size() == 0) {
            return null;
        }
        return buf.toString(StandardCharsets.UTF_8).trim();
    }

    static void writeLine(OutputStream out, String json) throws IOException {
        // JSON-RPC messages must not contain raw newlines in line mode
        out.write(json.replace("\r", "").replace("\n", "").getBytes(StandardCharsets.UTF_8));
        out.write('\n');
        out.flush();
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
