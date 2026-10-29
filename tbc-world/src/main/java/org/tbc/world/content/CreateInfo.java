package org.tbc.world.content;

/** playercreateinfo spawn row (race/class → map/zone/pos). */
public record CreateInfo(int race, int clazz, int map, int zone, float x, float y, float z, float o) {}
