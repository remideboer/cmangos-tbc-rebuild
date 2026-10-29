package org.tbc.world.content;

/** One hop on a taxi path (from → to, gold cost, destination coords). */
public record TaxiHop(int from, int to, int cost, float x, float y, float z) {}
