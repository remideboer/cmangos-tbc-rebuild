package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Bonuses for wearing enough pieces of a set: ItemSet.dbc, CMaNGOS AddItemsSetItem. */
public final class ItemSets {
    private static final Logger log = LoggerFactory.getLogger(ItemSets.class);
    private static final int BONUSES = 8;
    private static final int COLUMN_SPELL = 35;
    private static final int COLUMN_PIECES = 43;
    private static final int COLUMN_SKILL = 51;

    public record Bonus(int spell, int pieces) {
    }

    /** {@code skill} 0: everyone gets the bonuses. */
    public record Set(int skill, int skillValue, List<Bonus> bonuses) {
    }

    private final Map<Integer, Set> sets = new HashMap<>();

    public void put(int id, Set set) {
        sets.put(id, set);
    }

    /** The spells that {@code pieces} worn pieces of a set give. */
    public List<Integer> spells(Player p, int set, int pieces) {
        Set s = sets.get(set);
        if (s == null || s.skill() != 0 && p.skills.skillValue(s.skill()) < s.skillValue()) {
            return List.of();
        }
        return s.bonuses().stream().filter(b -> b.pieces() <= pieces).map(Bonus::spell).toList();
    }

    public void load(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("ItemSet.dbc");
        if (!Files.isRegularFile(file)) {
            log.warn("ItemSet.dbc not found: sets give no bonus");
            return;
        }
        try {
            read(DbcFile.load(file));
        } catch (Exception e) {
            log.warn("ItemSet.dbc load failed: {}", e.getMessage());
        }
    }

    void read(DbcFile dbc) {
        for (int[] row : dbc.records) {
            List<Bonus> bonuses = new ArrayList<>();
            for (int i = 0; i < BONUSES; i++) {
                if (row[COLUMN_SPELL + i] != 0) {
                    bonuses.add(new Bonus(row[COLUMN_SPELL + i], row[COLUMN_PIECES + i]));
                }
            }
            put(row[0], new Set(row[COLUMN_SKILL], row[COLUMN_SKILL + 1], bonuses));
        }
    }
}
