package org.tbc.world.gamedata;

import org.tbc.world.content.LootRow;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Every loot table of the game, by where it is from and its number there.
 *
 * <p>Changes when: loot tables are found in another way.
 * <p>Works with: {@link LootReader} and {@link CmangosLootReader} (fill it), {@code LootLoader} (hands it to the rules).
 */
public final class Loot {
    /** For a world without a database. */
    public static final Loot NONE = new Loot();

    private final Map<LootSource, Map<Integer, List<LootRow>>> tables = new EnumMap<>(LootSource.class);

    void add(LootSource source, int number, LootRow row) {
        tables.computeIfAbsent(source, k -> new LinkedHashMap<>()).computeIfAbsent(number, k -> new ArrayList<>()).add(row);
    }

    public Map<Integer, List<LootRow>> from(LootSource source) {
        return tables.getOrDefault(source, Map.of());
    }

    public int rows() {
        return tables.values().stream().flatMap(t -> t.values().stream()).mapToInt(List::size).sum();
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Loot loot && tables.equals(loot.tables);
    }

    @Override
    public int hashCode() {
        return tables.hashCode();
    }
}
