/**
 * What the client asks: one class for each family of packets, found by {@link OpcodeTable}. A handler reads the
 * packet, checks whether it is allowed, lets the game do it, and answers. {@link WorldSession} is the connection of
 * one player.
 */
package org.tbc.world.session;
