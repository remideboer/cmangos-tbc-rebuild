package org.tbc.auth;

/**
 * What {@link AuthSession} needs of its connection. It keeps Netty out of the login logic; {@link AuthHandler} is the
 * real one.
 */
interface AuthIo {
    String remoteIp();

    void send(byte[] data);

    /** Closes only after the data has left, so the client still sees why it was refused. */
    void sendAndClose(byte[] data);

    void close();
}
