package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** spell_template reagents: one odd row must not cost the spells after it their reagents. */
class SpellReagentsLoadTest {
    @Test
    void loadWhenACountIsMinusOneUnsignedShouldSkipItAndKeepTheRest() throws Exception {
        StringBuilder columns = new StringBuilder("Id INT PRIMARY KEY");
        for (int i = 1; i <= 8; i++) {
            columns.append(", Reagent").append(i).append(" INT DEFAULT 0, ReagentCount").append(i)
                    .append(" BIGINT DEFAULT 0");
        }
        String url = "jdbc:h2:mem:reagents_" + UUID.randomUUID().toString().replace("-", "")
                + ";MODE=MySQL;DB_CLOSE_DELAY=-1";
        try (DbPool worldDb = new DbPool(url, "sa", "", "reagents-test"); Connection c = worldDb.get()) {
            try (Statement st = c.createStatement()) {
                st.execute("CREATE TABLE spell_template (" + columns + ")");
                st.execute("INSERT INTO spell_template (Id, Reagent1, ReagentCount1) VALUES (44864, 31080, 4294967295)");
                st.execute("INSERT INTO spell_template (Id, Reagent1, ReagentCount1) VALUES (45765, 22449, 2)");
            }
            SpellReagents reagents = new SpellReagents();
            reagents.load(c);
            assertEquals(List.of(), reagents.of(44864));
            assertEquals(List.of(new SpellReagents.Need(22449, 2)), reagents.of(45765));
        }
    }
}
