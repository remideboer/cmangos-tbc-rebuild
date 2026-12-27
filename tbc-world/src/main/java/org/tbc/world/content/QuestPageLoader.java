package org.tbc.world.content;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** quest_template and game_event_quest into the {@link QuestBook}. */
final class QuestPageLoader {
    private static final Logger log = LoggerFactory.getLogger(QuestPageLoader.class);
    private static final int CHOICES = 6;
    private static final int PER_QUEST = 4;

    private final ResultSet row;
    private final int entry;

    private QuestPageLoader(ResultSet row) throws SQLException {
        this.row = row;
        this.entry = row.getInt("entry");
    }

    static void load(ObjectMgr m, Connection c) {
        Map<Integer, List<Integer>> events = pairs(c, "SELECT quest, event FROM game_event_quest WHERE event <> 0");
        m.questBook.dailyEvents.clear();
        m.questBook.dailyEvents.addAll(pairs(c,
                "SELECT EventGroup, entry FROM game_event WHERE EventGroup <> 0 AND length = 1440").values());
        try (PreparedStatement ps = c.prepareStatement("SELECT * FROM quest_template"); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                QuestPageLoader quest = new QuestPageLoader(rs);
                m.questBook.put(quest.entry, new QuestPage(quest.rewards(), quest.words(),
                        quest.terms(events.getOrDefault(quest.entry, List.of()))));
            }
        } catch (SQLException e) {
            log.warn("quest pages not loaded: {}", e.getMessage());
        }
    }

    private static Map<Integer, List<Integer>> pairs(Connection c, String sql) {
        Map<Integer, List<Integer>> out = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                out.computeIfAbsent(rs.getInt(1), k -> new ArrayList<>()).add(rs.getInt(2));
            }
        } catch (SQLException e) {
            log.warn("game events of quests not loaded: {}", e.getMessage());
        }
        return out;
    }

    private QuestPage.Rewards rewards() throws SQLException {
        return new QuestPage.Rewards(stacks("RewItem", PER_QUEST), stacks("RewChoiceItem", CHOICES), number("RewSpell"),
                number("RewSpellCast"), number("RewHonorableKills"), number("CharTitleId"), number("RewMailTemplateId"),
                number("RewMailDelaySecs"));
    }

    private QuestPage.Words words() throws SQLException {
        List<String> objectives = new ArrayList<>();
        for (int i = 1; i <= PER_QUEST; i++) {
            objectives.add(text("ObjectiveText" + i));
        }
        List<QuestPage.Emote> offer = emotes("OfferRewardEmote");
        int spoken = (int) offer.stream().takeWhile(e -> e.id() != 0).count();
        return new QuestPage.Words(text("OfferRewardText"), text("RequestItemsText"), text("EndText"), objectives,
                emotes("DetailsEmote"), offer.subList(0, spoken),
                new QuestPage.Emote(number("IncompleteEmoteDelay"), number("IncompleteEmote")),
                new QuestPage.Emote(number("CompleteEmoteDelay"), number("CompleteEmote")));
    }

    private QuestPage.Terms terms(List<Integer> events) throws SQLException {
        return new QuestPage.Terms(number("Method"), number("RequiredClasses"), number("RequiredSkill"),
                number("RequiredSkillValue"), number("RequiredCondition"), number("ExclusiveGroup"), number("NextQuestId"),
                number("NextQuestInChain"), number("BreadcrumbForQuestId"), number("SuggestedPlayers"),
                stacks("ReqSource", PER_QUEST), events);
    }

    /** {@code nameId1}, {@code nameCount1} and so on. */
    private List<QuestPage.Stack> stacks(String name, int many) throws SQLException {
        int[] pairs = new int[many * 2];
        for (int i = 0; i < many; i++) {
            pairs[i * 2] = number(name + "Id" + (i + 1));
            pairs[i * 2 + 1] = number(name + "Count" + (i + 1));
        }
        return QuestPage.stacks(pairs);
    }

    private List<QuestPage.Emote> emotes(String name) throws SQLException {
        List<QuestPage.Emote> out = new ArrayList<>();
        for (int i = 1; i <= PER_QUEST; i++) {
            out.add(new QuestPage.Emote(number(name + "Delay" + i), number(name + i)));
        }
        return out;
    }

    private int number(String column) throws SQLException {
        return row.getInt(column);
    }

    private String text(String column) throws SQLException {
        return SqlText.nz(row.getString(column));
    }
}
