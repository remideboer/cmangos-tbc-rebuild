package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * Gems in sockets. GemProperties.dbc gives a gem its color and enchant; SpellItemEnchantmentCondition.dbc says which
 * other gems a meta gem asks for. CMaNGOS Item::GemsFitSockets and Player::EnchantmentFitsRequirements.
 *
 * <p>Changes when: the files of the client describe gems in another way. Putting one in is in {@code SocketHandler}.
 * <p>Works with: {@code SocketHandler} (asks which gem fits), {@link SpellRules} (holds it), {@link ItemTemplate}
 * (colors of the sockets), {@link DbcFile} (reads the files).
 */
public final class Gems {
    private static final Logger log = LoggerFactory.getLogger(Gems.class);
    /** Color bits: meta 1, red 2, yellow 4, blue 8. */
    public static final int META = 1;
    private static final int COLORS = 4;
    private static final int LESS = 2;
    private static final int MORE = 3;
    private static final int AT_LEAST = 5;
    private static final int CLAUSES = 5;
    /** Byte offsets in a row of SpellItemEnchantmentCondition.dbc, which has unaligned columns. */
    private static final int COLOR = 4;
    private static final int COMPARATOR = 29;
    private static final int OTHER_COLOR = 34;
    private static final int VALUE = 39;
    private static final int COLUMN_COLOR = 4;
    private static final int COLUMN_GEM = 32;
    private static final int COLUMN_CONDITION = 33;

    public record Gem(int enchant, int color) {
    }

    /** {@code color} and {@code other} count from 1; without {@code other} the number is {@code value}. */
    public record Clause(int color, int comparator, int other, int value) {
        private boolean met(int[] gems) {
            int have = gems[color - 1];
            int asked = other > 0 ? gems[other - 1] : value;
            return switch (comparator) {
                case LESS -> have < asked;
                case MORE -> have > asked;
                case AT_LEAST -> have >= asked;
                default -> true;
            };
        }
    }

    private final Map<Integer, Gem> gems = new HashMap<>();
    private final Map<Integer, Integer> gemOfEnchant = new HashMap<>();
    private final Map<Integer, Integer> conditionOfEnchant = new HashMap<>();
    private final Map<Integer, List<Clause>> conditions = new HashMap<>();

    /** {@code property} is item_template GemProperties of {@code gemEntry}; {@code condition} 0 is none. */
    public void put(int property, Gem gem, int gemEntry, int condition) {
        gems.put(property, gem);
        putEnchant(gem.enchant(), gemEntry, condition);
    }

    public void putCondition(int id, Clause... clauses) {
        conditions.put(id, List.of(clauses));
    }

    private void putEnchant(int enchant, int gemEntry, int condition) {
        if (gemEntry != 0) {
            gemOfEnchant.put(enchant, gemEntry);
        }
        if (condition != 0) {
            conditionOfEnchant.put(enchant, condition);
        }
    }

    /** Null for an item that is no gem. */
    public Gem of(ItemTemplate t) {
        return t == null ? null : gems.get(t.gemProperties);
    }

    /** The gem item that put this enchant in a socket, or 0. */
    public int itemOf(int enchant) {
        return gemOfEnchant.getOrDefault(enchant, 0);
    }

    private int color(int enchant, IntFunction<ItemTemplate> items) {
        Gem gem = enchant == 0 ? null : of(items.apply(itemOf(enchant)));
        return gem == null ? 0 : gem.color();
    }

    /** Every socket holds a gem of its color. */
    public boolean fitSockets(Item item, ItemTemplate t, IntFunction<ItemTemplate> items) {
        for (int i = 0; i < item.gems.length; i++) {
            if ((t.socketColor[i] != 0 || item.gems[i] != 0)
                    && (color(item.gems[i], items) & t.socketColor[i]) == 0) {
                return false;
            }
        }
        return true;
    }

    /** False for a meta gem whose demand on the other worn gems is not met. */
    public boolean active(Player p, int enchant, IntFunction<ItemTemplate> items) {
        List<Clause> asked = conditions.getOrDefault(conditionOfEnchant.getOrDefault(enchant, 0), List.of());
        if (asked.isEmpty()) {
            return true;
        }
        int[] worn = new int[COLORS];
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            Item item = p.durability.usable(slot);
            for (int i = 0; item != null && i < item.gems.length; i++) {
                int color = color(item.gems[i], items);
                for (int bit = 0; bit < COLORS; bit++) {
                    worn[bit] += color >> bit & 1;
                }
            }
        }
        return asked.stream().allMatch(c -> c.met(worn));
    }

    public void load(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path dbc = dataDir.resolve("dbc");
        Path[] files = {dbc.resolve("SpellItemEnchantment.dbc"), dbc.resolve("GemProperties.dbc"),
            dbc.resolve("SpellItemEnchantmentCondition.dbc")};
        for (Path file : files) {
            if (!Files.isRegularFile(file)) {
                log.warn("{} not found: gems do nothing", file.getFileName());
                return;
            }
        }
        try {
            read(DbcFile.load(files[0]), DbcFile.load(files[1]), DbcFile.load(files[2]));
        } catch (Exception e) {
            log.warn("gems not loaded: {}", e.getMessage());
        }
    }

    void read(DbcFile enchants, DbcFile properties, DbcFile demands) {
        for (int[] row : enchants.records) {
            putEnchant(row[0], row[COLUMN_GEM], row[COLUMN_CONDITION]);
        }
        for (int[] row : properties.records) {
            gems.put(row[0], new Gem(row[1], row[COLUMN_COLOR]));
        }
        for (int[] row : demands.records) {
            List<Clause> clauses = new ArrayList<>();
            for (int i = 0; i < CLAUSES; i++) {
                if (at(row, COLOR + i) != 0) {
                    clauses.add(new Clause(at(row, COLOR + i), at(row, COMPARATOR + i), at(row, OTHER_COLOR + i),
                            at(row, VALUE + i * Integer.BYTES)));
                }
            }
            conditions.put(row[0], clauses);
        }
    }

    /** One byte of a row; numbers of gems are far below 256. */
    private static int at(int[] row, int offset) {
        return row[offset / Integer.BYTES] >>> offset % Integer.BYTES * Byte.SIZE & 0xFF;
    }
}
