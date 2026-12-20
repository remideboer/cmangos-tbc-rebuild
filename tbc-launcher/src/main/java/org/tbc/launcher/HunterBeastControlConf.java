package org.tbc.launcher;

import org.tbc.common.Conf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** {@code HunterBeastControlSpells} in the world conf the launcher already prefers. Default on. */
public final class HunterBeastControlConf {
    public static final String KEY = "HunterBeastControlSpells";

    private HunterBeastControlConf() {
    }

    public static Path file(Path home) {
        return home.resolve(ServerProcessService.LOCAL_MANGOSD);
    }

    public static boolean read(Path home) {
        try {
            return Conf.load(file(home), null).getBool(KEY, true);
        } catch (IOException e) {
            return true;
        }
    }

    public static void write(Path home, boolean on) throws IOException {
        Path file = file(home);
        Files.createDirectories(file.getParent());
        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
        String row = KEY + " = " + (on ? "1" : "0");
        boolean found = false;
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0 && KEY.equals(trimmed.substring(0, eq).trim())) {
                lines.set(i, row);
                found = true;
            }
        }
        if (!found) {
            lines.add(row);
        }
        Files.write(file, lines);
    }
}
