package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Load-time check: every creature_template entry must have a display the spawn can pick, and (when
 * dbc/CreatureDisplayInfo.dbc is in the data dir) every pickable display must exist in the client DBC.
 * An invalid display shows as a wisp in the client.
 */
final class CreatureDisplayCheck {
    private static final Logger log = LoggerFactory.getLogger(CreatureDisplayCheck.class);

    private CreatureDisplayCheck() {
    }

    /** Entries with no valid display; known == null skips the DBC part. */
    static List<Integer> invalidEntries(Map<Integer, CreatureTemplate> creatures, Map<Integer, int[]> chances,
                                        Map<Integer, Integer> otherGender, Set<Integer> known) {
        List<Integer> bad = new ArrayList<>();
        for (CreatureTemplate t : creatures.values()) {
            Set<Integer> cands = CreatureDisplayPicker.candidates(CreatureDisplayPicker.displays(t),
                    chances.get(t.entry()), otherGender);
            if (cands.isEmpty() || (known != null && !known.containsAll(cands))) {
                bad.add(t.entry());
            }
        }
        bad.sort(Integer::compare);
        return bad;
    }

    static Set<Integer> displayInfoIds(Path dataDir) {
        if (dataDir == null) {
            return null;
        }
        Path p = dataDir.resolve("dbc").resolve("CreatureDisplayInfo.dbc");
        if (!Files.isRegularFile(p)) {
            return null;
        }
        try {
            DbcFile dbc = DbcFile.load(p);
            Set<Integer> ids = new HashSet<>();
            for (int[] r : dbc.records) {
                ids.add(r[0]);
            }
            return ids;
        } catch (Exception e) {
            log.warn("CreatureDisplayInfo.dbc read failed: {}", e.getMessage());
            return null;
        }
    }

    static void run(ObjectMgr m, Path dataDir) {
        Set<Integer> known = displayInfoIds(dataDir);
        List<Integer> bad = invalidEntries(m.creatures, m.models.displayChances, m.models.otherGender, known);
        for (int entry : bad) {
            CreatureTemplate t = m.creatures.get(entry);
            log.warn("creature_template {} '{}' has no valid display: {} {} {} {} chances {}", entry, t.name(),
                    t.display(), t.display2(), t.display3(), t.display4(),
                    java.util.Arrays.toString(m.models.displayChances.get(entry)));
        }
        log.info("creature display check: {} of {} entries without a valid display (CreatureDisplayInfo.dbc {})",
                bad.size(), m.creatures.size(), known == null ? "not found" : known.size() + " ids");
    }
}
