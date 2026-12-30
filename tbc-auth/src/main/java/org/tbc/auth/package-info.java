/**
 * The login server (TCP 3724), CMaNGOS realmd: checks the password and shows the realms. It runs as a process of its own
 * and never talks to the world server; the account row, with the session key, is the only handoff.
 */
package org.tbc.auth;
