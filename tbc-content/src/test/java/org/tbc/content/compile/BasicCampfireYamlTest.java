package org.tbc.content.compile;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Basic Campfire 818 — client Spell.dbc reagents cleared (no Flint/Wood). */
class BasicCampfireYamlTest {

    @Test
    void basicCampfireYamlWhenLoadedShouldClearAllReagentFields() throws Exception {
        Path yaml = Path.of(System.getProperty("user.dir"))
                .resolve("../content/spells/basic-campfire.yaml")
                .normalize();
        if (!Files.isRegularFile(yaml)) {
            yaml = Path.of("d:/projecten/wow/tbc-server/content/spells/basic-campfire.yaml");
        }
        assertTrue(Files.isRegularFile(yaml), "missing " + yaml.toAbsolutePath());
        List<ContentDelta> deltas = YamlDeltaLoader.loadFile(yaml);
        assertEquals(1, deltas.size());
        ContentDelta d = deltas.getFirst();
        assertEquals("spell", d.kind());
        assertEquals(818, d.id());
        Map<String, Object> spell = d.client().get("Spell");
        assertEquals(0, ((Number) spell.get("Totem1")).intValue(), "Totem1 Flint and Tinder");
        assertEquals(0, ((Number) spell.get("Totem2")).intValue(), "Totem2");
        assertEquals(0, ((Number) spell.get("TotemCategory1")).intValue());
        assertEquals(0, ((Number) spell.get("TotemCategory2")).intValue());
        for (int i = 1; i <= 8; i++) {
            assertEquals(0, ((Number) spell.get("Reagent" + i)).intValue(), "Reagent" + i);
            assertEquals(0, ((Number) spell.get("ReagentCount" + i)).intValue(), "ReagentCount" + i);
        }
    }
}
