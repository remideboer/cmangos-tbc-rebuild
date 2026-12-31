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
 * What the spell rules take from the world database, and the loot, read in one go.
 *
 * <p>Changes when: the rules need another group of tables.
 * <p>Works with: {@link LootReader} and {@link CmangosLootReader} (the loot), {@link SpellTemplateReader}, {@link SpellTablesReader} and {@link CreatureTablesReader} (they read),
 * {@code SpellTemplateLoader} (hands it to the rules).
 */
public record GameData(SpellTemplates spells, SpellTables tables, CreatureTables creatures, Loot loot) {
    private static final Logger log = LoggerFactory.getLogger(GameData.class);

    /** For a world without a database, such as in a test: the built-in rows stay as they are. */
    public static final GameData NONE = new GameData(new SpellTemplates(List.of()),
            new SpellTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of(), List.of()),
            new CreatureTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of()), Loot.NONE);

    /**
     * {@link #NONE} for null. What has tables of our own already comes from the content database, when there is one.
     *
     * @throws IllegalStateException when that database cannot be read
     */
    public static GameData read(DbPool world, WorldDbPool content) {
        if (world == null || content == null) {
            return read(world);
        }
        Loot loot = ownLoot(content);
        try (Connection c = world.get()) {
            return read(c, loot);
        } catch (SQLException e) {
            log.warn("the world database cannot be reached, there are no spells: {}", e.getMessage());
            return NONE;
        }
    }

    private static Loot ownLoot(WorldDbPool content) {
        Loot loot = Loot.NONE;
        try (Connection c = content.get()) {
            loot = LootReader.read(c);
        } catch (SQLException e) {
            log.warn("the content database cannot be reached: {}", e.getMessage());
        }
        content.startIsOver();
        if (loot.rows() == 0) {
            throw new IllegalStateException("The content database is empty. Fill it first, see docs/content-database.md");
        }
        log.info("loaded {} loot entries from the content database", loot.rows());
        return loot;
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

    /** Only the loot, for rules that bring the rest themselves. */
    public static GameData onlyLoot(DbPool world) {
        if (world == null) {
            return NONE;
        }
        try (Connection c = world.get()) {
            return new GameData(NONE.spells, NONE.tables, NONE.creatures, CmangosLootReader.read(c));
        } catch (SQLException e) {
            log.warn("the world database cannot be reached, there is no loot: {}", e.getMessage());
            return NONE;
        }
    }

    public static GameData read(Connection c) {
        return read(c, CmangosLootReader.read(c));
    }

    private static GameData read(Connection c, Loot loot) {
        SpellTemplates spells = SpellTemplateReader.read(c);
        return new GameData(spells, SpellTablesReader.read(c), CreatureTablesReader.read(c, called(spells)), loot);
    }

    /** The creatures that some spell summons. */
    private static Collection<Integer> called(SpellTemplates spells) {
        Collection<Integer> out = new TreeSet<>();
        spells.forEach(s -> s.effects().stream().filter(e -> e.kind() == SpellEngine.EFFECT_SUMMON)
                .forEach(e -> out.add(e.misc())));
        return out;
    }
}
