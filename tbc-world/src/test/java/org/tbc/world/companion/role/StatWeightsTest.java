package org.tbc.world.companion.role;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.world.companion.role.StatWeights.Stat;
import org.tbc.world.companion.role.StatWeights.Style;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-1216: the weights are a file that anyone can change. */
class StatWeightsTest {
    @TempDir
    Path dir;

    @Test
    void theFileOfTheServerHasTheBuiltInNumbers() throws Exception {
        Path file = Path.of("..").resolve(StatWeights.FILE);
        assertTrue(Files.exists(file));
        assertEquals(StatWeights.read(dir.resolve("none.yaml")), StatWeights.read(file));
    }

    @Test
    void anotherNumberCountsAndTheRestStays() throws Exception {
        Path file = Files.writeString(dir.resolve("weights.yaml"), "TANK:\n  stamina: 3\n");
        assertEquals(3, StatWeights.read(file).get(Style.TANK).get(Stat.STAMINA));
        assertEquals(2, StatWeights.read(file).get(Style.HEALER).get(Stat.MP5));
    }

    @Test
    void aMistakeInTheFileLeavesTheBuiltInNumbers() throws Exception {
        Path file = Files.writeString(dir.resolve("weights.yaml"), "TANK:\n  stamnia: 3\n");
        assertEquals(1, StatWeights.read(file).get(Style.TANK).get(Stat.STAMINA));
    }
}
