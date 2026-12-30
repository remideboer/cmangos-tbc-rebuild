package org.tbc.world.world;


/**
 * An account that logs in to the world: who it is, the key of its session from the realm server, and what it may do.
 */
public record Account(int id, String username, byte[] sessionKey, int gmlevel, int expansion, String os, String platform) {}
