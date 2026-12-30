package org.tbc.world.ai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The rows of creature_ai_scripts, by creature entry and by single spawn, and the places where they summon helpers.
 *
 * <p>Changes when: those tables or their meaning change.
 * <p>Works with: {@link EventAi} (carries the rows out), {@code CreatureBrains} (gives a creature its rows).
 */
public final class EventAiStore {
    private static final Logger log = LoggerFactory.getLogger(EventAiStore.class);
    private static final String SELECT = "SELECT id, creature_id, event_type, event_inverse_phase_mask, event_chance, event_flags, "
            + "event_param1, event_param2, event_param3, event_param4, event_param5, event_param6, "
            + "action1_type, action1_param1, action1_param2, action1_param3, "
            + "action2_type, action2_param1, action2_param2, action2_param3, "
            + "action3_type, action3_param1, action3_param2, action3_param3 "
            + "FROM creature_ai_scripts ORDER BY id";

    /** creature_ai_summons: where the creature of ACTION_T_SUMMON_ID appears; it leaves after this time without a fight. */
    public record SummonSpot(float x, float y, float z, float o, int lifeMs) {
    }

    private final Map<Integer, SummonSpot> summonSpots = new HashMap<>();
    private final Map<Integer, List<EventAi.Script>> byEntry = new HashMap<>();
    private final Map<Integer, List<EventAi.Script>> byGuid = new HashMap<>();

    public void load(Connection conn) {
        byEntry.clear();
        byGuid.clear();
        if (conn == null) {
            log.warn("creature_ai_scripts skipped: no connection");
            return;
        }
        int n = 0;
        try (PreparedStatement ps = conn.prepareStatement(SELECT); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                int flags = rs.getInt(6);
                if ((flags & EventAi.EFLAG_DEBUG_ONLY) != 0) {
                    continue;
                }
                EventAi.Script script = new EventAi.Script(
                        rs.getInt(3), rs.getInt(4), rs.getInt(5), flags,
                        rs.getInt(7), rs.getInt(8), rs.getInt(9), rs.getInt(10), rs.getInt(11), rs.getInt(12),
                        mapAction(rs.getInt(13), rs.getInt(14), rs.getInt(15), rs.getInt(16)),
                        mapAction(rs.getInt(17), rs.getInt(18), rs.getInt(19), rs.getInt(20)),
                        mapAction(rs.getInt(21), rs.getInt(22), rs.getInt(23), rs.getInt(24)));
                int keyField = rs.getInt(2);
                if (keyField > 0) {
                    byEntry.computeIfAbsent(keyField, k -> new ArrayList<>()).add(script);
                } else {
                    byGuid.computeIfAbsent(-keyField, k -> new ArrayList<>()).add(script);
                }
                n++;
            }
        } catch (SQLException e) {
            byEntry.clear();
            byGuid.clear();
            n = 0;
            log.warn("creature_ai_scripts load failed: {}", e.getMessage());
        }
        log.info("loaded {} CreatureEventAI scripts", n);
        loadSummonSpots(conn);
    }

    private void loadSummonSpots(Connection conn) {
        summonSpots.clear();
        try (PreparedStatement ps = conn.prepareStatement("SELECT id, position_x, position_y, position_z, orientation, "
                + "spawntimesecs FROM creature_ai_summons"); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                put(rs.getInt(1), new SummonSpot(rs.getFloat(2), rs.getFloat(3), rs.getFloat(4), rs.getFloat(5),
                        rs.getInt(6)));
            }
        } catch (SQLException e) {
            log.warn("creature_ai_summons load failed: {}", e.getMessage());
        }
    }

    public SummonSpot summonSpot(int id) {
        return summonSpots.get(id);
    }

    public void put(int id, SummonSpot spot) {
        summonSpots.put(id, spot);
    }

    /** The rows of its kind, then the rows of this one spawn: CreatureEventAI::InitAI takes both. */
    public List<EventAi.Script> scriptsFor(int entry, int spawnGuid) {
        List<EventAi.Script> rows = new ArrayList<>(byEntry.getOrDefault(entry, List.of()));
        rows.addAll(byGuid.getOrDefault(spawnGuid, List.of()));
        return List.copyOf(rows);
    }

    /** Test / in-memory seed when creature_ai_scripts is not loaded from MySQL. */
    public void put(int entry, EventAi.Script... scripts) {
        byEntry.put(entry, List.of(scripts));
    }

    /** The same for rows of one spawn (a negative creature_id in the table). */
    public void putForSpawn(int spawnGuid, EventAi.Script... scripts) {
        byGuid.put(spawnGuid, List.of(scripts));
    }

    private static EventAi.Action mapAction(int type, int p1, int p2, int p3) {
        return switch (type) {
            case EventAi.ACTION_NONE,
                    EventAi.ACTION_MORPH,
                    EventAi.ACTION_SOUND,
                    EventAi.ACTION_EMOTE,
                    EventAi.ACTION_RANDOM_SOUND,
                    EventAi.ACTION_RANDOM_EMOTE,
                    EventAi.ACTION_QUEST_EVENT,
                    EventAi.ACTION_SET_UNIT_FIELD,
                    EventAi.ACTION_REMOVE_AURAS,
                    EventAi.ACTION_KILLED_MONSTER,
                    EventAi.ACTION_UPDATE_TEMPLATE,
                    EventAi.ACTION_ZONE_COMBAT_PULSE,
                    EventAi.ACTION_CALL_FOR_HELP,
                    EventAi.ACTION_SET_SHEATH,
                    EventAi.ACTION_MOUNT,
                    EventAi.ACTION_SET_STAND_STATE,
                    EventAi.ACTION_CHANGE_MOVEMENT,
                    EventAi.ACTION_PAUSE_WAYPOINTS,
                    EventAi.ACTION_INTERRUPT_SPELL,
                    EventAi.ACTION_ATTACK_START,
                    EventAi.ACTION_DESPAWN_GUARDIANS,
                    EventAi.ACTION_SET_FACING,
                    EventAi.ACTION_TEXT,
                    EventAi.ACTION_SET_FACTION,
                    EventAi.ACTION_CAST,
                    EventAi.ACTION_SPAWN,
                    EventAi.ACTION_SET_WALK,
                    EventAi.ACTION_SET_IMMOBILIZED,
                    EventAi.ACTION_SET_FOLLOW,
                    EventAi.ACTION_SUMMON_ID,
                    EventAi.ACTION_THREAT_SINGLE,
                    EventAi.ACTION_THREAT_ALL_PCT,
                    EventAi.ACTION_SET_UNIT_FLAG,
                    EventAi.ACTION_REMOVE_UNIT_FLAG,
                    EventAi.ACTION_AUTO_ATTACK,
                    EventAi.ACTION_COMBAT_MOVEMENT,
                    EventAi.ACTION_SET_PHASE,
                    EventAi.ACTION_INC_PHASE,
                    EventAi.ACTION_EVADE,
                    EventAi.ACTION_FLEE,
                    EventAi.ACTION_RANDOM_PHASE,
                    EventAi.ACTION_RANDOM_PHASE_RANGE,
                    EventAi.ACTION_FORCE_DESPAWN,
                    EventAi.ACTION_SET_DEATH_PREVENTION,
                    EventAi.ACTION_THROW_AI_EVENT,
                    EventAi.ACTION_START_RELAY_SCRIPT,
                    EventAi.ACTION_TEXT_NEW,
                    EventAi.ACTION_SET_RANGED_MODE,
                    EventAi.ACTION_SET_REACT_STATE,
                    EventAi.ACTION_DIE -> new EventAi.Action(type, p1, p2, p3);
            default -> EventAi.Action.none();
        };
    }
}
