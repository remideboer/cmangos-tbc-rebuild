package org.tbc.world.map;

import java.nio.ByteBuffer;

/** The water of one maps/*.map tile (GridMap::loadGridMapLiquidData). Water inside buildings is not in it. */
final class GridLiquid {
    private static final int MAGIC = 'M' | 'L' << 8 | 'I' << 16 | 'Q' << 24;
    private static final int NO_TYPE = 1;
    private static final int NO_HEIGHT = 2;
    private static final int AREAS = 16;
    private static final int HEADER = 16;

    private final byte[] kinds;
    private final int kind;
    private final int offX;
    private final int offY;
    private final int width;
    private final int height;
    private final float level;
    private final float[] levels;

    private GridLiquid(ByteBuffer in) {
        int flags = in.get();
        kind = in.get();
        in.getShort();
        offX = in.get() & 0xFF;
        offY = in.get() & 0xFF;
        width = in.get() & 0xFF;
        height = in.get() & 0xFF;
        level = in.getFloat();
        if ((flags & NO_TYPE) == 0) {
            in.position(in.position() + AREAS * AREAS * Short.BYTES);
            kinds = new byte[AREAS * AREAS];
            in.get(kinds);
        } else {
            kinds = null;
        }
        if ((flags & NO_HEIGHT) == 0) {
            levels = new float[width * height];
            in.asFloatBuffer().get(levels);
        } else {
            levels = null;
        }
    }

    /** Null when the tile is dry. */
    static GridLiquid read(ByteBuffer file, int offset) {
        if (offset <= 0 || offset + HEADER > file.capacity()) {
            return null;
        }
        file.position(offset);
        return file.getInt() == MAGIC ? new GridLiquid(file) : null;
    }

    /** The surface at a point, in cells of the tile (0 to 127); NaN where it is dry. */
    float surface(int cellX, int cellY) {
        int here = kindAt(cellX, cellY);
        int row = cellX - offY;
        int column = cellY - offX;
        if (here == 0 || row < 0 || row >= height || column < 0 || column >= width) {
            return Float.NaN;
        }
        return levels == null ? level : levels[row * width + column];
    }

    /** MAP_LIQUID_TYPE flags at a point. */
    int kindAt(int cellX, int cellY) {
        return (kinds == null ? kind : kinds[(cellX >> 3) * AREAS + (cellY >> 3)]) & 0xFF;
    }
}
