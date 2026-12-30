package org.tbc.world.content;

/** A flight master's place on the map, and the factions that it serves. */
public record TaxiNode(int id, int mapId, float x, float y, float z, boolean alliance, boolean horde) {}
