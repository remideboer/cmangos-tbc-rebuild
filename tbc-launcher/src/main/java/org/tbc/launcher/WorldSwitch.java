package org.tbc.launcher;

import org.tbc.common.Conf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A setting of the world that is on or off, in the world conf the launcher already prefers. Read at world start. */
record WorldSwitch(String key, boolean byDefault) {
    static final WorldSwitch FREE_EQUIPMENT = new WorldSwitch("FreeEquipment.Enable", false);
    static final WorldSwitch TRAVEL_DONKEY = new WorldSwitch("TravelDonkey.Enable", true);
    static final WorldSwitch HOLIDAYS = new WorldSwitch("Holidays.Enable", true);

    private static Path file(Path home) {
        return home.resolve(ServerProcessService.LOCAL_MANGOSD);
    }

    boolean read(Path home) {
        try {
            return Conf.load(file(home), null).getBool(key, byDefault);
        } catch (IOException e) {
            return byDefault;
        }
    }

    void write(Path home, boolean on) throws IOException {
        Path file = file(home);
        Files.createDirectories(file.getParent());
        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
        String row = key + " = " + (on ? "1" : "0");
        boolean found = false;
        for (int i = 0; i < lines.size(); i++) {
            String trimmed = lines.get(i).trim();
            int eq = trimmed.indexOf('=');
            if (eq > 0 && key.equals(trimmed.substring(0, eq).trim())) {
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
