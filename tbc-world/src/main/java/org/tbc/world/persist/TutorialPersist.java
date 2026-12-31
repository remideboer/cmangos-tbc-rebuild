package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** The tips of the client that an account has seen ({@code account_tutorial}); the client has a bit for each. */
final class TutorialPersist {
    private static final Logger log = LoggerFactory.getLogger(TutorialPersist.class);
    private static final int WORDS = 8;
    private static final Upsert SEEN = Upsert.of("account_tutorial", "account_id", "tutorial_id");
    private final Map<Integer, int[]> memory = new ConcurrentHashMap<>();

    int[] load(DbPool chars, int accountId) {
        if (chars != null) {
            CharacterSaveWriter.forPool(chars).flush(0);
            try (Connection c = chars.get();
                 PreparedStatement ps = c.prepareStatement(
                         "SELECT tutorial_id FROM account_tutorial WHERE account_id = ?")) {
                ps.setInt(1, accountId);
                ResultSet rs = ps.executeQuery();
                int[] tut = new int[WORDS];
                while (rs.next()) {
                    tut[rs.getInt(1) / Integer.SIZE] |= 1 << rs.getInt(1) % Integer.SIZE;
                }
                memory.put(accountId, tut.clone());
                return tut;
            } catch (Exception e) {
                log.warn("loadTutorials {}", e.getMessage());
            }
        }
        int[] mem = memory.get(accountId);
        return mem == null ? new int[WORDS] : mem.clone();
    }

    void save(DbPool chars, int accountId, int[] tut) {
        if (accountId == 0 || tut == null || tut.length < WORDS) {
            return;
        }
        int[] copy = Arrays.copyOf(tut, WORDS);
        memory.put(accountId, copy);
        List<List<Object>> seen = new ArrayList<>();
        for (int id = 0; id < WORDS * Integer.SIZE; id++) {
            if ((copy[id / Integer.SIZE] >>> id % Integer.SIZE & 1) != 0) {
                seen.add(List.of(accountId, id));
            }
        }
        CharacterSaveWriter.forPool(chars).submit((c, saved) -> {
            ItemPersist.update(c, "DELETE FROM account_tutorial WHERE account_id = " + accountId);
            SEEN.write(c, seen);
        }, 0);
    }
}
