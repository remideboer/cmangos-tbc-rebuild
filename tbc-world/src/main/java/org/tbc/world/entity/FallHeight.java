package org.tbc.world.entity;

/** Where the fall of a player began (Player::UpdateFallInformationIfNeed). */
public final class FallHeight {
    private float startZ;
    private int fallTime;
    private float seenX = Float.NaN;
    private float seenY;
    private float seenZ;

    /** How far below the start {@code z} is. The place before this step counts when the server put the player there. */
    public float drop(float beforeX, float beforeY, float beforeZ, float z) {
        if (beforeX != seenX || beforeY != seenY || beforeZ != seenZ) {
            fallTime = 0;
            startZ = beforeZ;
        }
        return startZ - z;
    }

    /** The client stands here now. {@code over}: landed, or flies. */
    public void moved(float x, float y, float z, int time, boolean over) {
        if (over || fallTime >= time || startZ <= z) {
            fallTime = time;
            startZ = z;
        }
        seenX = x;
        seenY = y;
        seenZ = z;
    }
}
