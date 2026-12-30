package org.tbc.world;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/**
 * Which commit and which build this server is, so that a log or a player can tell whether it is the latest. Maven
 * writes it into {@code git.properties}; git itself is not needed.
 */
public final class BuildInfo {
    static final int SUBJECT_MAX = 100;
    static final int ABBREV_LEN = 7;
    static final String UNKNOWN = "Build: unknown";

    private static final BuildInfo CURRENT = loadClasspath();

    private final String line;

    private BuildInfo(String line) {
        this.line = line;
    }

    public static BuildInfo current() {
        return CURRENT;
    }

    public static BuildInfo from(Properties props) {
        if (props == null) {
            return new BuildInfo(UNKNOWN);
        }
        String abbrev = firstNonBlank(props.getProperty("git.commit.id.abbrev"),
                props.getProperty("git.commit.id"));
        if (abbrev == null) {
            return new BuildInfo(UNKNOWN);
        }
        if (abbrev.length() > ABBREV_LEN) {
            abbrev = abbrev.substring(0, ABBREV_LEN);
        }
        String time = blankToEmpty(props.getProperty("git.commit.time"));
        String subject = subject(props);
        StringBuilder line = new StringBuilder("Build: ").append(abbrev);
        if (!time.isEmpty()) {
            line.append(" (").append(time).append(')');
        }
        if (!subject.isEmpty()) {
            line.append(" – ").append(subject);
        }
        if (Boolean.parseBoolean(props.getProperty("git.dirty", "false"))) {
            line.append(" +dirty");
        }
        return new BuildInfo(line.toString());
    }

    public String line() {
        return line;
    }

    private static BuildInfo loadClasspath() {
        try (InputStream in = BuildInfo.class.getClassLoader().getResourceAsStream("git.properties")) {
            if (in == null) {
                return from(null);
            }
            Properties props = new Properties();
            props.load(in);
            return from(props);
        } catch (IOException e) {
            return from(null);
        }
    }

    private static String subject(Properties props) {
        String raw = firstNonBlank(props.getProperty("git.commit.message.short"),
                props.getProperty("git.commit.message.full"));
        if (raw == null) {
            return "";
        }
        String first = raw.split("\\R", 2)[0].trim();
        if (first.length() > SUBJECT_MAX) {
            return first.substring(0, SUBJECT_MAX);
        }
        return first;
    }

    private static String firstNonBlank(String a, String b) {
        if (a != null && !a.isBlank()) {
            return a.trim();
        }
        if (b != null && !b.isBlank()) {
            return b.trim();
        }
        return null;
    }

    private static String blankToEmpty(String s) {
        return s == null ? "" : s.trim();
    }
}
