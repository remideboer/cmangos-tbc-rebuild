package org.tbc.world.ecology;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shared recovery clock of a habitat, and the files it comes from. */
class HabitatPopulationTest {
    private static final long INTERVAL = 600_000;
    private final HabitatPopulation wolves =
            new HabitatPopulation(new HabitatSpec("wolves", "Wolves", 0, 1922, INTERVAL, 0, 0, List.of(3, 1, 2)));

    @Test
    void advanceWhenAllDiedAtOnceShouldReturnOnePerInterval() {
        wolves.advance(INTERVAL);
        assertFalse(wolves.due(), "nobody is missing");
        List.of(1, 2, 3).forEach(wolves::died);
        assertEquals(0, wolves.alive());
        wolves.advance(INTERVAL - 1);
        assertFalse(wolves.due(), "time without a missing wolf does not count");
        wolves.advance(1);
        assertTrue(wolves.due());
        assertEquals(1, wolves.recover(spawn -> true));
        assertFalse(wolves.due(), "the next one takes a full interval again");
        assertEquals(List.of(2, 3), wolves.missing());
    }

    @Test
    void recoverWhenPlaceIsNotFreeShouldTakeTheNextOrWait() {
        wolves.died(1);
        wolves.died(2);
        wolves.advance(INTERVAL);
        assertEquals(0, wolves.recover(spawn -> false));
        assertTrue(wolves.due(), "it stays due");
        assertEquals(2, wolves.recover(spawn -> spawn != 1));
    }

    @Test
    void catchUpShouldReturnOnePerWholeIntervalAndKeepTheRest() {
        List.of(1, 2, 3).forEach(wolves::died);
        wolves.advance(INTERVAL / 2);
        wolves.catchUp(INTERVAL / 2 + INTERVAL + 1000);
        assertEquals(List.of(3), wolves.missing());
        assertEquals(INTERVAL - 1000, wolves.nextInMs());
        wolves.catchUp(-5000);
        assertEquals(INTERVAL - 1000, wolves.nextInMs(), "a clock set back changes nothing");
        wolves.catchUp(Long.MAX_VALUE);
        assertEquals(3, wolves.alive());
    }

    @Test
    void restoreWhenHabitatChangedShouldDropUnknownSpawnsAndClampTheClock() {
        wolves.restore(List.of(2, 99), INTERVAL * 5);
        assertEquals(List.of(2), wolves.missing());
        assertEquals(INTERVAL, wolves.nextInMs());
    }

    @Test
    void readWhenFileIsWrongShouldKeepTheOthers(@TempDir Path dir) throws Exception {
        String good = "id: %s\nname: Wolves\nmap: 0\nnpc: 1922\nrecoveryMinutes: %s\nspawns: %s\n";
        Files.writeString(dir.resolve("a.yaml"), good.formatted("a", "0.5", "[1, 2]"));
        Files.writeString(dir.resolve("b.yaml"), good.formatted("b", "10", "[2, 3]"));
        Files.writeString(dir.resolve("c.yaml"), good.formatted("c", "0", "[4]"));
        Files.writeString(dir.resolve("d.yaml"), good.formatted("d", "10", "[5, 5]"));
        Files.writeString(dir.resolve("e.yaml"), "nonsense");
        Files.writeString(dir.resolve("f.yaml"), good.formatted("a", "10", "[6]"));
        List<HabitatSpec> read = HabitatCatalog.read(dir);
        assertEquals(List.of("a"), read.stream().map(HabitatSpec::id).toList());
        assertEquals(30_000, read.get(0).recoveryMs());
    }

    /** A mistake in a shipped habitat is only a warning at run time, so it has to fail here. */
    @Test
    void shippedHabitatsShouldAllLoad() throws Exception {
        Path shipped = Path.of("..", "content", "worldsim");
        try (var files = Files.list(shipped)) {
            assertEquals(files.filter(f -> f.toString().endsWith(".yaml")).count(), HabitatCatalog.read(shipped).size());
        }
        assertEquals(25, HabitatCatalog.read(shipped).get(0).spawns().size());
    }
}
