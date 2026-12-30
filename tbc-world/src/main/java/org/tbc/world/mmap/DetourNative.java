package org.tbc.world.mmap;

/**
 * The bridge to the native library that searches the navmesh ({@code tbcnav}, with Detour in it). A missing library is
 * no error: {@link MMapManager} then says that there is no navmesh.
 */
public final class DetourNative {
    private static final boolean LOADED;
    private static final String FAILURE;

    static {
        boolean ok = false;
        String failure = "";
        try {
            System.loadLibrary("tbcnav");
            ok = true;
        } catch (UnsatisfiedLinkError e) {
            failure = e.getMessage();
        }
        LOADED = ok;
        FAILURE = failure;
    }

    private DetourNative() {
    }

    public static boolean isLoaded() {
        return LOADED;
    }

    /** Why the library did not load; empty when it did. */
    static String failure() {
        return FAILURE;
    }

    public static native boolean setDataDir(String path);

    public static native float[] findPath(int mapId, float sx, float sy, float sz,
            float dx, float dy, float dz, boolean straightLine);

    public static native float[] randomPoint(int mapId, float hx, float hy, float hz,
            float radius, float angle01, float dist01);
}
