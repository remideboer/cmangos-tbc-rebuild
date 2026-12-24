package org.tbc.world.map;

import org.tbc.world.entity.Entity;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Who stands in which cell. It remembers the cell itself: a charge or a jump changes a position without a word to the
 * map, and an object that is looked up by its new position would stay behind in its old cell for good.
 */
final class CellIndex<T extends Entity> {
    private static final float CELL = 100f;

    private final Map<Long, Map<Long, T>> cells = new ConcurrentHashMap<>();
    private final Map<Long, Long> cellOf = new ConcurrentHashMap<>();

    void put(T e) {
        long to = key(e.x, e.y);
        Long from = cellOf.put(e.guid, to);
        if (from != null && from != to) {
            drop(from, e.guid);
        }
        cells.computeIfAbsent(to, k -> new ConcurrentHashMap<>()).put(e.guid, e);
    }

    /** After a move. Who is not on the map stays off it. */
    void moved(T e) {
        if (e != null && cellOf.containsKey(e.guid)) {
            put(e);
        }
    }

    void remove(long guid) {
        Long from = cellOf.remove(guid);
        if (from != null) {
            drop(from, guid);
        }
    }

    /** Every object in the cells around the point: at least those within {@code range}, and some beyond. */
    void around(float x, float y, double range, Consumer<T> each) {
        int span = (int) Math.ceil(range / CELL) + 1;
        int cx = (int) Math.floor(x / CELL);
        int cy = (int) Math.floor(y / CELL);
        for (int dx = -span; dx <= span; dx++) {
            for (int dy = -span; dy <= span; dy++) {
                Map<Long, T> cell = cells.get(key(cx + dx, cy + dy));
                if (cell != null) {
                    cell.values().forEach(each);
                }
            }
        }
    }

    private void drop(long cell, long guid) {
        cells.get(cell).remove(guid);
    }

    static long key(float x, float y) {
        return key((int) Math.floor(x / CELL), (int) Math.floor(y / CELL));
    }

    private static long key(int cx, int cy) {
        return ((long) cx << 32) | (cy & 0xffffffffL);
    }
}
