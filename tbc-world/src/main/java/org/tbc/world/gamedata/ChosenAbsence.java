package org.tbc.world.gamedata;

import java.sql.SQLException;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * The tables and columns that a world database may lack (ADR-0006). Anything else that is missing stops the start.
 *
 * <p>Changes when: we decide that the server can do without something, or no longer can.
 * <p>Works with: {@link FailedQueries} (asks whether a failure is on this list).
 */
enum ChosenAbsence {
    DISPLAY_CHANCES("DisplayIdProbability1",
            "A database from before core update s2479 has no chances: every look of a creature is as likely."),
    REPUTATION_FLAGS("RewFactionFlags",
            "A database from before core update s2481 does not know it: the reputation of every quest spills over."),
    SPELL_GROUPS("spell_group_spell", 
            "A database from before core update s2483 does not have it: the server uses groups of its own.");

    /** Column or table not found; MySQL's driver has a state of its own for a column that a result lacks. */
    private static final Set<String> NOT_FOUND = Set.of("42S02", "42S22", "S0022");

    final String name;
    final String instead;
    private final Pattern whole;

    ChosenAbsence(String name, String instead) {
        this.name = name;
        this.instead = instead;
        this.whole = Pattern.compile("\\b" + name + "\\b", Pattern.CASE_INSENSITIVE);
    }

    static Optional<ChosenAbsence> of(SQLException e) {
        String message = FailedQueries.firstLine(e);
        return !NOT_FOUND.contains(String.valueOf(e.getSQLState())) ? Optional.empty()
                : Arrays.stream(values()).filter(a -> a.whole.matcher(message).find()).findFirst();
    }
}
