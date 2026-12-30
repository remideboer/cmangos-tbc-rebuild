package org.tbc.world.content;

/** Where a new character of a race and class starts ({@code playercreateinfo}). */
public record CreateInfo(int race, int clazz, int map, int zone, float x, float y, float z, float o) {}
