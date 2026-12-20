package org.tbc.launcher;

/** TCP reachability. Tests inject a fake; production uses {@link TcpPortProbe}. */
@FunctionalInterface
public interface PortProbe {
    boolean reachable(String host, int port);
}
