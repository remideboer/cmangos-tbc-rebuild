package org.tbc.world.vmap;

/** G3D::Ray: origin + unit direction. {@code nearest}: look on for the nearest hit; else any hit will do (pStopAtFirstHit). */
record Ray(float[] org, float[] dir, boolean nearest) {
    static Ray of(float ox, float oy, float oz, float dx, float dy, float dz) {
        return new Ray(new float[]{ox, oy, oz}, new float[]{dx, dy, dz}, false);
    }

    /** A point, as a line too short to leave it: a {@link Bih} then tries every part that may have the point in its box. */
    static Ray at(float[] point, float[] down) {
        return new Ray(point, down, true);
    }

    Ray toNearest() {
        return new Ray(org, dir, true);
    }

    /** G3D Ray::intersectionTime(AABox) != inf (VMapTools collisionLocationForMovingPointFixedAABox). */
    boolean hitsBox(float[] lo, float[] hi) {
        boolean inside = true;
        float[] maxT = {-1f, -1f, -1f};
        float[] loc = new float[3];
        for (int i = 0; i < 3; i++) {
            if (org[i] < lo[i]) {
                loc[i] = lo[i];
                inside = false;
                if (Float.floatToRawIntBits(dir[i]) != 0) {
                    maxT[i] = (lo[i] - org[i]) / dir[i];
                }
            } else if (org[i] > hi[i]) {
                loc[i] = hi[i];
                inside = false;
                if (Float.floatToRawIntBits(dir[i]) != 0) {
                    maxT[i] = (hi[i] - org[i]) / dir[i];
                }
            }
        }
        if (inside) {
            return true;
        }
        int plane = 0;
        if (maxT[1] > maxT[plane]) {
            plane = 1;
        }
        if (maxT[2] > maxT[plane]) {
            plane = 2;
        }
        if (Float.floatToRawIntBits(maxT[plane]) < 0) {
            return false;
        }
        for (int i = 0; i < 3; i++) {
            if (i != plane) {
                loc[i] = org[i] + maxT[plane] * dir[i];
                if (loc[i] < lo[i] || loc[i] > hi[i]) {
                    return false;
                }
            }
        }
        return true;
    }
}
