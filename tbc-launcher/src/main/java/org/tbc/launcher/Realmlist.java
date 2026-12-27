package org.tbc.launcher;

import java.util.regex.Pattern;

/** The auth server the 8606 client connects to. */
public record Realmlist(String host, int port) {
    /** The client uses this port when the value holds no colon. */
    public static final int DEFAULT_PORT = 3724;
    /** The client reads an IPv4 address or looks a name up. It has no IPv6. */
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9._-]{1,253}");
    private static final Pattern PORT = Pattern.compile("[0-9]{1,5}");

    public Realmlist {
        if (!HOST.matcher(host).matches()) {
            throw new IllegalArgumentException("Host must be a name or an IPv4 address, without port or spaces.");
        }
        if (port < 1 || port > 65535) {
            throw new IllegalArgumentException("Port must be 1 to 65535.");
        }
    }

    /** Reads two text fields. An empty port is the default port. */
    public static Realmlist parse(String host, String port) {
        String p = port.trim();
        if (p.isEmpty()) {
            return new Realmlist(host.trim(), DEFAULT_PORT);
        }
        return new Realmlist(host.trim(), PORT.matcher(p).matches() ? Integer.parseInt(p) : -1);
    }

    /** The value as the client reads it: {@code host} or {@code host:port}. */
    String value() {
        return port == DEFAULT_PORT ? host : host + ":" + port;
    }
}
