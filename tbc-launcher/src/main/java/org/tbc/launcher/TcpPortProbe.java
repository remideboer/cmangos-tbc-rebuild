package org.tbc.launcher;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;

/** TCP connect with a short timeout. Call off the EDT. */
public final class TcpPortProbe implements PortProbe {
    public static final int TIMEOUT_MS = 500;

    @Override
    public boolean reachable(String host, int port) {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), TIMEOUT_MS);
            return true;
        } catch (IOException e) {
            return false;
        }
    }
}
