package org.tbc.world.gamedata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;
import org.tbc.world.spell.SpellEngine;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

/**
 * What the spell rules take from the world database, the loot and the items, read in one go.
 *
 * <p>Changes when: the rules need another group of tables.
 * <p>Works with: {@link LootReader} and {@link ItemReader} (the content database), {@link CmangosLootReader} and
 * {@link CmangosItemReader} (the same from the world database), {@link SpellTemplateReader} (the spells),
 * {@code SpellTemplateLoader} (hands it to the rules).
 */
public record GameData(SpellTemplates spells, SpellTables tables, CreatureTables creatures, Loot loot,
                       Items items) {
    private static final Logger log = LoggerFactory.getLogger(GameData.class);

    /** For a world without a database, such as in a test: the built-in rows stay as they are. */
    public static final GameData NONE = new GameData(new SpellTemplates(List.of()),
            new SpellTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of(), List.of()),
            new CreatureTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of()), Loot.NONE, Items.NONE);

    /**
     * {@link #NONE} for null. What has tables of our own already comes from the content database, when there is one.
     *
     * @throws IllegalStateException when that database cannot be read
     */
    public static GameData read(DbPool world, WorldDbPool content) {
        if (world == null || content == null) {
            return read(world);
        }
        Own own = own(content);
        try (Connection c = world.get()) {
            return read(c, own);
        } catch (SQLException e) {
            log.warn("the world database cannot be reached, there are no spells: {}", e.getMessage());
            return NONE;
        }
    }

    private static final String FILL_IT =
            "Fill it with tools/fill-content.ps1 and start again, see docs/content-database.md";

    /** What has tables of our own. */
    private record Own(Loot loot, Items items) {
    }

    private static Own own(WorldDbPool content) {
        Own own = new Own(Loot.NONE, Items.NONE);
        try (Connection c = content.get()) {
            own = new Own(LootReader.read(c), ItemReader.read(c));
        } catch (SQLException e) {
            log.warn("the content database cannot be reached: {}", e.getMessage());
        }
        try {
            content.startIsOver();
        } catch (IllegalStateException e) { // also a database from before an update that brought tables
            throw new IllegalStateException("The content database cannot be read. " + FILL_IT + "\n" + e.getMessage(), e);
        }
        if (own.loot.rows() == 0 || own.items.kinds().isEmpty()) {
            throw new IllegalStateException("The content database has no " + (own.loot.rows() == 0 ? "loot" : "items")
                    + ". " + FILL_IT);
        }
        log.info("loaded {} loot entries from the content database", own.loot.rows());
        log.info("loaded {} items from the content database", own.items.kinds().size());
        return own;
    }

    /** {@link #NONE} for null. */
    public static GameData read(DbPool world) {
        if (world == null) {
            return NONE;
        }
        try (Connection c = world.get()) {
            return read(c);
        } catch (SQLException e) {
            log.warn("the world database cannot be reached, there are no spells: {}", e.getMessage());
            return NONE;
        }
    }

    /** Only the loot and the items, for rules that bring the rest themselves. */
    public static GameData withoutSpells(DbPool world) {
        if (world == null) {
            return NONE;
        }
        try (Connection c = world.get()) {
            return new GameData(NONE.spells, NONE.tables, NONE.creatures, CmangosLootReader.read(c),
                    CmangosItemReader.read(c));
        } catch (SQLException e) {
            log.warn("the world database cannot be reached, there are no items: {}", e.getMessage());
            return NONE;
        }
    }

    public static GameData read(Connection c) {
        SpellTemplates spells = SpellTemplateReader.read(c);
        return new GameData(spells, SpellTablesReader.read(c), CreatureTablesReader.read(c, called(spells)),
                CmangosLootReader.read(c), CmangosItemReader.read(c));
    }

    private static GameData read(Connection c, Own own) {
        SpellTemplates spells = SpellTemplateReader.read(c);
        return new GameData(spells, SpellTablesReader.read(c),
                CreatureTablesReader.read(c, called(spells)).withFood(own.items.food()), own.loot, own.items);
    }

    /** The creatures that some spell summons. */
    private static Collection<Integer> called(SpellTemplates spells) {
        Collection<Integer> out = new TreeSet<>();
        spells.forEach(s -> s.effects().stream().filter(e -> e.kind() == SpellEngine.EFFECT_SUMMON)
                .forEach(e -> out.add(e.misc())));
        return out;
    }
}
