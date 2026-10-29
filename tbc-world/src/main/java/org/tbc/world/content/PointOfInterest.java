package org.tbc.world.content;

/** points_of_interest; ObjectMgr.cpp LoadPointsOfInterest. */
public record PointOfInterest(int entry, float x, float y, int icon, int flags, int data, String iconName) {
    public PointOfInterest {
        iconName = iconName == null ? "" : iconName;
    }

    /** locales_points_of_interest entry 1; classic/TBC dump row (Lion's Pride Inn). */
    public static PointOfInterest lionsPrideInn() {
        return new PointOfInterest(1, -9459f, 42.0805f, 7, 99, 0, "Lion's Pride Inn");
    }
}
