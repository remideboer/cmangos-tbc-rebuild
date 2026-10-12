package org.tbc.content.compile;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YamlDeltaLoaderCompanionSkipTest {
    @TempDir
    Path tmp;

    @Test
    void loadTreeWhenRoleYamlUnderContentCompanionsShouldSkipAndStillLoadSpells() throws Exception {
        Path spells = tmp.resolve("spells");
        Files.createDirectories(spells);
        Files.writeString(spells.resolve("seal.yaml"), """
                kind: spell
                id: 20154
                client:
                  Spell:
                    Description_lang_enUS: "ok"
                """);
        Path roles = tmp.resolve("companions").resolve("roles");
        Files.createDirectories(roles);
        Files.writeString(roles.resolve("dps.yaml"), """
                role: DPS
                combatMinMissingPct: 0.15
                healEfficiencyMin: 0.50
                selfCriticalPct: 0.40
                dpsWhenIdle: true
                healPriority:
                  - HEAL
                damagePriority:
                  - SCHOOL_DAMAGE
                """);

        List<ContentDelta> deltas = YamlDeltaLoader.loadTree(tmp);
        assertEquals(1, deltas.size());
        assertEquals("spell", deltas.get(0).kind());
        assertEquals(20154, deltas.get(0).id());
        assertTrue(YamlDeltaLoader.underCompanions(tmp, roles.resolve("dps.yaml")));
    }
}
