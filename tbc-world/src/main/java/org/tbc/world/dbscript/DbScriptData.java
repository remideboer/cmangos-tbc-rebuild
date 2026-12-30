package org.tbc.world.dbscript;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.LootRow;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import java.util.function.IntUnaryOperator;

/**
 * Tables the dbscripts_on_* steps refer to: broadcast_text, conditions, dbscript_random_templates,
 * the quest start/end script ids and Emotes.dbc (one-shot or lasting emote).
 *
 * <p>Changes when: a script step refers to another table.
 * <p>Works with: {@code ObjectMgr} (loads and holds it), {@link BroadcastText} and {@link Condition} (rows it keeps),
 * {@code CreatureCasts} and {@link UnitCommands} (choose a text or a script from a template).
 */
public final class DbScriptData {
    private static final Logger log = LoggerFactory.getLogger(DbScriptData.class);

    public static final int TEMPLATE_TEXT = 0;
    public static final int TEMPLATE_RELAY = 1;

    /** Emotes.dbc rows with a lasting EmoteType. Used when the DBC file is absent. */
    private static final Set<Integer> LASTING_EMOTES = Set.of(10, 12, 13, 26, 27, 28, 29, 30, 64, 65, 68, 69, 93,
            133, 173, 193, 214, 233, 234, 253, 313, 333, 353, 373, 375, 376, 378, 379, 382, 383, 384, 385, 386,
            391, 392, 398, 400, 412, 415, 422, 423);

    private record Choice(int target, int chance) {
    }

    private final Map<Integer, BroadcastText> texts = new HashMap<>();
    private final Map<Integer, Condition> conditions = new HashMap<>();
    private final Map<Long, List<Choice>> templates = new HashMap<>();
    private final Map<Integer, List<LootRow>> mailLoot = new HashMap<>();
    private final Map<Integer, Integer> questStart = new HashMap<>();
    private final Map<Integer, Integer> questEnd = new HashMap<>();
    private Set<Integer> lastingEmotes = LASTING_EMOTES;
    /** EmotesText.dbc: the gesture behind a text emote. Empty when the DBC file is absent. */
    private final Map<Integer, Integer> gestures = new HashMap<>();
    /** Random int in [0, bound). Tests may fix it. */
    public IntUnaryOperator random = bound -> ThreadLocalRandom.current().nextInt(bound);

    public void put(BroadcastText text) {
        texts.put(text.id(), text);
    }

    public void put(Condition condition) {
        conditions.put(condition.id(), condition);
    }

    public void addTemplate(int id, int type, int target, int chance) {
        templates.computeIfAbsent(templateKey(type, id), k -> new ArrayList<>()).add(new Choice(target, chance));
    }

    /** mail_loot_template: what is in the mails of a MailTemplate.dbc row. */
    public void addMailLoot(int templateId, LootRow row) {
        mailLoot.computeIfAbsent(templateId, k -> new ArrayList<>()).add(row);
    }

    public List<LootRow> mailLoot(int templateId) {
        return mailLoot.getOrDefault(templateId, List.of());
    }

    public void questStartScript(int questId, int scriptId) {
        questStart.put(questId, scriptId);
    }

    public void questEndScript(int questId, int scriptId) {
        questEnd.put(questId, scriptId);
    }

    public BroadcastText text(int id) {
        return texts.get(id);
    }

    public Condition condition(int id) {
        return conditions.get(id);
    }

    public int questStartScript(int questId) {
        return questStart.getOrDefault(questId, 0);
    }

    public int questEndScript(int questId) {
        return questEnd.getOrDefault(questId, 0);
    }

    public boolean lastingEmote(int emote) {
        return lastingEmotes.contains(emote);
    }

    public void gesture(int textEmote, int emote) {
        gestures.put(textEmote, emote);
    }

    /** 0 = the text emote has no gesture; -1 = there is no such text emote. */
    public int gesture(int textEmote) {
        return gestures.getOrDefault(textEmote, gestures.isEmpty() ? 0 : -1);
    }

    /** One target of the random template; rows with a chance first, the others share what is left. 0 = no row. */
    public int pickTemplate(int type, int id) {
        List<Choice> rows = templates.getOrDefault(templateKey(type, id), List.of());
        int roll = random.applyAsInt(100);
        List<Choice> equal = new ArrayList<>();
        for (Choice c : rows) {
            if (c.chance() == 0) {
                equal.add(c);
            } else if (roll < c.chance()) {
                return c.target();
            } else {
                roll -= c.chance();
            }
        }
        return equal.isEmpty() ? 0 : equal.get(random.applyAsInt(equal.size())).target();
    }

    /** Random one of the filled ids. */
    public int pickOne(int... ids) {
        int[] filled = java.util.Arrays.stream(ids).filter(i -> i > 0).toArray();
        return filled.length == 0 ? 0 : filled[random.applyAsInt(filled.length)];
    }

    public void load(Connection conn, Path dataDir) {
        loadEmotes(dataDir);
        if (conn == null) {
            return;
        }
        read(conn, "broadcast_text", "SELECT Id, Text, Text1, ChatTypeID, LanguageID, SoundEntriesID1, EmoteID1 "
                + "FROM broadcast_text", rs -> put(new BroadcastText(rs.getInt(1), nz(rs.getString(2)),
                nz(rs.getString(3)), rs.getInt(4), rs.getInt(5), rs.getInt(6), rs.getInt(7))));
        // The older scripts name their lines by these ids, all below zero.
        read(conn, "script_texts", "SELECT s.entry, s.content_default, COALESCE(b.Text1, ''), s.type, s.language, "
                + "s.sound, s.emote FROM script_texts s LEFT JOIN broadcast_text b ON b.Id = s.broadcast_text_id",
                rs -> put(new BroadcastText(rs.getInt(1), nz(rs.getString(2)), nz(rs.getString(3)), rs.getInt(4),
                        rs.getInt(5), rs.getInt(6), rs.getInt(7))));
        read(conn, "conditions", "SELECT condition_entry, type, value1, value2, value3, value4, flags FROM conditions",
                rs -> put(new Condition(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5),
                        rs.getInt(6), rs.getInt(7))));
        read(conn, "dbscript_random_templates", "SELECT id, type, target_id, chance FROM dbscript_random_templates",
                rs -> addTemplate(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)));
        read(conn, "mail_loot_template", "SELECT entry, item, ChanceOrQuestChance, mincountOrRef, maxcount "
                + "FROM mail_loot_template WHERE mincountOrRef > 0", rs -> addMailLoot(rs.getInt(1),
                new LootRow(rs.getInt(2), rs.getFloat(3), rs.getInt(4), rs.getInt(5), false, 0)));
        read(conn, "quest_template scripts", "SELECT entry, StartScript, CompleteScript FROM quest_template "
                + "WHERE StartScript <> 0 OR CompleteScript <> 0", rs -> {
                    questStartScript(rs.getInt(1), rs.getInt(2));
                    questEndScript(rs.getInt(1), rs.getInt(3));
                });
    }

    private void loadEmotes(Path dataDir) {
        Set<Integer> lasting = new HashSet<>();
        if (dbc(dataDir, "Emotes.dbc", 5, row -> {
            if (row[4] != 0) {
                lasting.add(row[0]);
            }
        })) {
            lastingEmotes = lasting;
        }
        dbc(dataDir, "EmotesText.dbc", 3, row -> gesture(row[0], row[2]));
    }

    private static boolean dbc(Path dataDir, String file, int columns, Consumer<int[]> row) {
        Path dbc = dataDir == null ? null : dataDir.resolve("dbc").resolve(file);
        if (dbc == null || !Files.isRegularFile(dbc)) {
            return false;
        }
        try {
            for (int[] r : DbcFile.load(dbc).records) {
                if (r.length >= columns) {
                    row.accept(r);
                }
            }
            return true;
        } catch (Exception e) {
            log.warn("{} skipped: {}", file, e.getMessage());
            return false;
        }
    }

    @FunctionalInterface
    private interface Row {
        void accept(ResultSet rs) throws SQLException;
    }

    private static void read(Connection conn, String what, String sql, Row row) {
        int n = 0;
        try (Statement st = conn.createStatement(); ResultSet rs = st.executeQuery(sql)) {
            while (rs.next()) {
                row.accept(rs);
                n++;
            }
            log.info("loaded {} {} rows", n, what);
        } catch (SQLException e) {
            log.warn("{} load failed: {}", what, e.getMessage());
        }
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }

    private static long templateKey(int type, int id) {
        return ((long) type << 32) | (id & 0xFFFFFFFFL);
    }
}
