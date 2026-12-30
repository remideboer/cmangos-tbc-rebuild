/**
 * The world server: everything that happens after a player has chosen this realm. {@link WorldMain} starts it.
 *
 * <p>The way of a packet: {@code net.wow8606} reads it, {@code session} finds the handler, and the handler changes the
 * game through {@code world}, {@code spell}, {@code combat} or {@code content}. The way of a tick: {@code world.World}
 * goes through the maps, and on them through creatures, players and spells. What a character remembers goes to the
 * database through {@code persist}. docs/architecture.md
 */
package org.tbc.world;
