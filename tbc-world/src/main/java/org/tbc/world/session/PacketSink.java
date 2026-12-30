package org.tbc.world.session;

/** The way to a client: a network connection, or a double in the tests. It keeps Netty out of the session. */
public interface PacketSink {
    void send(int opcode, byte[] payload);

    void close();

    default void initCrypt(byte[] sessionKey) {}
}
