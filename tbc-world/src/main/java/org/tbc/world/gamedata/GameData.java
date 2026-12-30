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
 * Everything that the spell rules take from the world database, read in one go.
 *
 * <p>Changes when: the rules need another group of tables.
 * <p>Works with: {@link SpellTemplateReader}, {@link SpellTablesReader} and {@link CreatureTablesReader} (they read),
 * {@code SpellTemplateLoader} (hands it to the rules).
 */
public record GameData(SpellTemplates spells, SpellTables tables, CreatureTables creatures) {
    private static final Logger log = LoggerFactory.getLogger(GameData.class);

    /** For a world without a database, such as in a test: the built-in rows stay as they are. */
    public static final GameData NONE = new GameData(new SpellTemplates(List.of()),
            new SpellTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of(), List.of()),
            new CreatureTables(List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(), List.of(),
                    List.of(), List.of()));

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

    public static GameData read(Connection c) {
        SpellTemplates spells = SpellTemplateReader.read(c);
        return new GameData(spells, SpellTablesReader.read(c), CreatureTablesReader.read(c, called(spells)));
    }

    /** The creatures that some spell summons. */
    private static Collection<Integer> called(SpellTemplates spells) {
        Collection<Integer> out = new TreeSet<>();
        spells.forEach(s -> s.effects().stream().filter(e -> e.kind() == SpellEngine.EFFECT_SUMMON)
                .forEach(e -> out.add(e.misc())));
        return out;
    }
}
