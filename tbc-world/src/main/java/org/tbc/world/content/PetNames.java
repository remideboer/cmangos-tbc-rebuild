package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

/** pet_name_generation: the two halves from which a demon gets a name of its own (ObjectMgr::GeneratePetName). */
public final class PetNames {
    private static final Logger log = LoggerFactory.getLogger(PetNames.class);

    private final Map<Integer, List<String>> first = new HashMap<>();
    private final Map<Integer, List<String>> second = new HashMap<>();

    public void put(int entry, boolean secondHalf, String word) {
        (secondHalf ? second : first).computeIfAbsent(entry, e -> new ArrayList<>()).add(word);
    }

    /** A new name for a pet of this template, or {@code otherwise} when the template has no halves. */
    public String pick(int entry, String otherwise) {
        List<String> start = first.get(entry);
        List<String> end = second.get(entry);
        return start == null || end == null ? otherwise : any(start) + any(end);
    }

    private static String any(List<String> words) {
        return words.get(ThreadLocalRandom.current().nextInt(words.size()));
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT entry, half, word FROM pet_name_generation ORDER BY id")) {
            while (rs.next()) {
                put(rs.getInt(1), rs.getBoolean(2), rs.getString(3));
            }
            log.info("loaded names for {} kinds of demon", first.size());
        } catch (Exception e) {
            log.warn("pet_name_generation not loaded, demons carry the name of their kind: {}", e.getMessage());
        }
    }
}
