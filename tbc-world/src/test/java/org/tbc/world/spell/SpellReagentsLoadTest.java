package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.DbPool;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.sql.Connection;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** spell_template reagents: which rows count, and which spell is free on this server. */
class SpellReagentsLoadTest {
    @Test
    void loadWhenACountIsMinusOneUnsignedShouldSkipItAndKeepTheRest() throws Exception {
        SpellReagents reagents = new SpellReagents();
        load(reagents, "(44864, 31080, 4294967295)", "(45765, 22449, 2)");
        assertEquals(List.of(), reagents.of(44864));
        assertEquals(List.of(new SpellReagents.Need(22449, 2)), reagents.of(45765));
    }

    /** The row of Basic Campfire asks for Simple Wood; content/spells/basic-campfire.yaml takes it off the client. */
    @Test
    void loadWhenTheRowOfBasicCampfireAsksForWoodShouldStillLightItWithEmptyBags() throws Exception {
        SpellEngine eng = SpellEngine.alwaysHit();
        eng.catalog.putTemplate(CreateSecondaries.SPELL_BASIC_CAMPFIRE, SpellEngine.EFFECT_TRANS_DOOR,
                0, 0, 0, 0, 0, 0f,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, 0, 0,
                0, 0, SpellProfessionSeed.GO_BASIC_CAMPFIRE, 0, 0);
        load(eng.reagents, "(" + CreateSecondaries.SPELL_BASIC_CAMPFIRE + ", 4470, 1)");
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_BASIC_CAMPFIRE);
        GameMap map = new GameMap(0, 0);
        map.add(p);

        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_BASIC_CAMPFIRE, 1,
                new WowBuffer(new byte[0]), (op, payload) -> { }));

        assertNotNull(p.lastTransmittedObject());
        assertEquals(SpellProfessionSeed.GO_BASIC_CAMPFIRE, p.lastTransmittedObject().entry);
    }

    private static void load(SpellReagents reagents, String... rows) throws Exception {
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
                for (String row : rows) {
                    st.execute("INSERT INTO spell_template (Id, Reagent1, ReagentCount1) VALUES " + row);
                }
            }
            reagents.load(c);
        }
    }
}
