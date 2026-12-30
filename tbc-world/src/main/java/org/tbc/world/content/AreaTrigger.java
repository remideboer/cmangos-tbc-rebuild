package org.tbc.world.content;

/** Where a player ends up who walks through a portal, such as the entrance of a dungeon; {@code id} is the portal. */
public record AreaTrigger(int id, int map, float x, float y, float z, float o) {}
