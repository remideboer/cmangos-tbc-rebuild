package org.tbc.world.map;

import org.tbc.world.entity.GameObject;

/**
 * A trap on a map. {@code host} is the trap itself, or the object that it goes with, such as the campfire of the flames;
 * then the trap has no object of its own.
 */
public final class ArmedTrap {
    public final GameObject host;
    /** gameobject_template entry of the trap. */
    public final int entry;
    public final boolean linked;
    public long readyAtMs;
    public int uses;

    public ArmedTrap(GameObject host, int entry, boolean linked) {
        this.host = host;
        this.entry = entry;
        this.linked = linked;
    }
}
