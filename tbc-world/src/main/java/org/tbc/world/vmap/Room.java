package org.tbc.world.vmap;

/**
 * The part of a building that a point is in. {@code flags}: of the group in the WMO file. {@code floor}: the height of its
 * floor, and within one model how far that is under the point.
 */
public record Room(int flags, float floor) {
    /** The length of the line that stands for a point. */
    static final float POINT = 0.01f;
}
