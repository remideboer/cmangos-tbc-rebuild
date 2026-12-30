package org.tbc.launcher;

import org.tbc.common.Conf;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** A setting of the world that is on or off, in the world conf the launcher already prefers. Read at world start. */
record WorldSwitch(String key, boolean byDefault) {
    static final WorldSwitch FREE_EQUIPMENT = new WorldSwitch("FreeEquipment.Enable", false);
    static final WorldSwitch TRAVEL_DONKEY = new WorldSwitch("TravelDonkey.Enable", true);
    static final WorldSwitch HOLIDAYS = new WorldSwitch("Holidays.Enable", true);

    /** Where the server differs from 2.4.3 on purpose, by the text of the checkbox. docs/features/deviation-settings.md */
    static final Map<String, WorldSwitch> DEVIATIONS = deviations();

    private static Map<String, WorldSwitch> deviations() {
        Map<String, WorldSwitch> all = new LinkedHashMap<>();
        all.put("Every weapon master teaches all weapons", new WorldSwitch("WeaponMasters.TeachAll", true));
        all.put("No limit on primary professions", new WorldSwitch("UnlimitedProfessions.Enable", true));
        all.put("Cooking, fishing and riding from the start",
                new WorldSwitch("StartingProfessions.Enable", true));
        all.put("Smiths turn ore into coin at a forge", new WorldSwitch("CoinFromOre.Enable", true));
        all.put("Quests without a minimum level", new WorldSwitch("QuestsWithoutLevel.Enable", true));
        all.put("A seal stays after Judgement", new WorldSwitch("LastingSeals.Enable", true));
        all.put("Automatic looting with a companion", new WorldSwitch("CompanionLoot.Enable", true));
        all.put("Companions use potions, elixirs and food", new WorldSwitch("CompanionConsumables.Enable", true));
        all.put("Companions put on better gear", new WorldSwitch("CompanionUpgrades.Enable", true));
        all.put("Companions sell gray items at a vendor", new WorldSwitch("CompanionSellJunk.Enable", true));
        all.put("All flight paths known", new WorldSwitch("AllFlightPaths.Enable", true));
        all.put("Custom running speed", new WorldSwitch("CalmPace.Enable", true));
        all.put("A walking character runs in combat", new WorldSwitch("RunInCombat.Enable", true));
        all.put("A Hero pays trainers with XP", new WorldSwitch("Hero.TrainerXp.Enable", false));
        all.put("WorldSim: habitats and guard posts", new WorldSwitch("WorldSim.Enable", false));
        return Collections.unmodifiableMap(all);
    }

    static Path file(Path home) {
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
        put(home, key, on ? "1" : "0");
    }

    /** Sets one key of the world conf and leaves the rest of the file as it is. */
    static void put(Path home, String key, String value) throws IOException {
        Path file = file(home);
        Files.createDirectories(file.getParent());
        List<String> lines = Files.exists(file) ? new ArrayList<>(Files.readAllLines(file)) : new ArrayList<>();
        String row = key + " = " + value;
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
