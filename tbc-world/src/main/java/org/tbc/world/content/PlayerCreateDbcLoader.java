package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Reads from the client files what a new character wears (CharStartOutfit.dbc) and the talents (Talent.dbc,
 * TalentTab.dbc).
 */
final class PlayerCreateDbcLoader {
    private static final Logger log = LoggerFactory.getLogger(PlayerCreateDbcLoader.class);

    private PlayerCreateDbcLoader() {}

    static void loadStartOutfit(Path dataDir, Map<Integer, List<Integer>> startOutfit) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("CharStartOutfit.dbc");
        if (!Files.isRegularFile(file)) {
            log.debug("CharStartOutfit.dbc not at {}", file);
            return;
        }
        try {
            DbcFile dbc = DbcFile.load(file);
            int n = 0;
            for (int[] row : dbc.records) {
                if (row.length < 14) {
                    continue;
                }
                int rcg = row[1] & 0x00FFFFFF;
                List<Integer> ids = new ArrayList<>();
                for (int i = 2; i <= 13; i++) {
                    if (row[i] > 0) {
                        ids.add(row[i]);
                    }
                }
                if (!ids.isEmpty()) {
                    startOutfit.put(rcg, ids);
                    n++;
                }
            }
            log.info("CharStartOutfit {} race-class-gender rows from {}", n, file);
        } catch (Exception e) {
            log.warn("CharStartOutfit load failed: {}", e.getMessage());
        }
    }

    /** Talent.dbc / TalentTab.dbc. In-memory seed is Improved Heroic Strike 124 when DataDir is absent. */
    static void loadTalents(Path dataDir, Map<Integer, Talent> talents, Map<Integer, TalentTab> talentTabs) {
        if (dataDir == null) {
            return;
        }
        Path talentFile = dataDir.resolve("dbc").resolve("Talent.dbc");
        if (Files.isRegularFile(talentFile)) {
            try {
                DbcFile dbc = DbcFile.load(talentFile);
                for (int[] row : dbc.records) {
                    if (row.length < 21 || row[0] == 0) {
                        continue;
                    }
                    talents.put(row[0], new Talent(row[0], row[1], row[2], row[3],
                            row[4], row[5], row[6], row[7], row[8],
                            row[13], row[16], row[20]));
                }
            } catch (Exception e) {
                log.warn("Talent.dbc load failed: {}", e.getMessage());
            }
        }
        Path tabFile = dataDir.resolve("dbc").resolve("TalentTab.dbc");
        if (Files.isRegularFile(tabFile)) {
            try {
                DbcFile dbc = DbcFile.load(tabFile);
                for (int[] row : dbc.records) {
                    if (row.length < 21 || row[0] == 0) {
                        continue;
                    }
                    talentTabs.put(row[0], new TalentTab(row[0], row[20]));
                }
            } catch (Exception e) {
                log.warn("TalentTab.dbc load failed: {}", e.getMessage());
            }
        }
    }
}
