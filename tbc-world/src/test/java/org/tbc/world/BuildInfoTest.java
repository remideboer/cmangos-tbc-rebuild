package org.tbc.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Properties;

import org.junit.jupiter.api.Test;

/** Build line shown on login, `.server info`, and world startup. */
class BuildInfoTest {
    @Test
    void formatWhenCleanCommitShouldShowAbbrevDateAndSubject() {
        Properties p = props("a1b2c3d4e5", "2026-12-20 18:12", "false",
                "Fix companion buff priority\n\nLonger body must not appear.");
        assertEquals("Build: a1b2c3d (2026-12-20 18:12) – Fix companion buff priority",
                BuildInfo.from(p).line());
    }

    @Test
    void formatWhenDirtyTreeShouldAppendDirtyMarker() {
        Properties p = props("a1b2c3d", "2026-12-20 18:12", "true", "Fix companion buff priority");
        assertEquals("Build: a1b2c3d (2026-12-20 18:12) – Fix companion buff priority +dirty",
                BuildInfo.from(p).line());
    }

    @Test
    void formatWhenPropertiesMissingShouldShowUnknown() {
        assertEquals("Build: unknown", BuildInfo.from(null).line());
        assertEquals("Build: unknown", BuildInfo.from(new Properties()).line());
    }

    @Test
    void formatWhenSubjectLongerThanLimitShouldTruncate() {
        String subject = "A".repeat(120);
        Properties p = props("deadbee", "2026-12-20 18:12", "false", subject);
        String line = BuildInfo.from(p).line();
        assertTrue(line.startsWith("Build: deadbee (2026-12-20 18:12) – "));
        String shown = line.substring("Build: deadbee (2026-12-20 18:12) – ".length());
        assertEquals(100, shown.length());
        assertEquals("A".repeat(100), shown);
    }

    private static Properties props(String id, String time, String dirty, String message) {
        Properties p = new Properties();
        p.setProperty("git.commit.id.abbrev", id);
        p.setProperty("git.commit.time", time);
        p.setProperty("git.dirty", dirty);
        p.setProperty("git.commit.message.short", message);
        p.setProperty("git.commit.message.full", message);
        return p;
    }
}
