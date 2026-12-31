package org.tbc.world.persist;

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
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AppliedAuras;
import org.tbc.world.spell.SpellEngine;

/**
 * The buffs and debuffs that a character still has at logout, and what is left of them at login
 * ({@code character_aura} and what hangs from it). docs/aura-persist-on-login.md
 *
 * <p>Changes when: another part of an aura has to survive a logout, or an aura may not.
 * <p>Works with: {@link AppliedAuras} (what the character wears), {@link SavedRows} (skips what did not change).
 */
final class AuraPersist {
    private static final Logger log = LoggerFactory.getLogger(AuraPersist.class);

    private static final int EFFECTS = 3;

    private static final SavedRows.Table AURAS =
            SavedRows.Table.of("character_aura", 2, "spell_id", "caster_guid", "stacks", "duration_ms", "tick_ms");
    private static final SavedRows.Table TIMERS =
            SavedRows.Table.of("character_aura_timer", 2, "spell_id", "caster_guid", "remaining_ms");
    private static final SavedRows.Table CHARGES =
            SavedRows.Table.of("character_aura_charge", 2, "spell_id", "caster_guid", "charges");
    private static final SavedRows.Table AMOUNTS =
            SavedRows.Table.of("character_aura_amount", 3, "spell_id", "caster_guid", "effect", "amount");

    private AuraPersist() {
    }

    /** Not the passive Battle Stance, and not what has run out. Without a timer an aura lasts until it is taken away. */
    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> auras = new ArrayList<>();
        List<List<Object>> timers = new ArrayList<>();
        List<List<Object>> charges = new ArrayList<>();
        List<List<Object>> amounts = new ArrayList<>();
        long nowMs = System.currentTimeMillis();
        for (Unit.Aura a : p.auras) {
            // One without an end but with a duration has not started to count yet.
            long left = a.expireAtMs() > 0 ? a.expireAtMs() - nowMs : a.durationMs();
            if (a.spellId() <= 0 || a.spellId() == SpellEngine.SPELL_BATTLE_STANCE || a.expireAtMs() > 0 && left <= 0) {
                continue;
            }
            int spell = a.spellId();
            long caster = a.casterGuid() != 0 ? a.casterGuid() : p.guid;
            auras.add(List.of(spell, caster, Math.max(1, a.stacks()), a.durationMs(), a.amplitudeMs()));
            if (left > 0) {
                timers.add(List.of(spell, caster, (int) Math.min(Integer.MAX_VALUE, left)));
            }
            Unit.Charges of = p.charges.get(spell);
            if (of != null && of.expireAtMs() == a.expireAtMs() && of.count() > 0) {
                charges.add(List.of(spell, caster, of.count()));
            }
            AppliedAuras.Saved worth = p.shields.worthOf(a);
            for (int effect = 0; worth != null && effect < EFFECTS; effect++) {
                if ((worth.mask() & 1 << effect) != 0) {
                    amounts.add(List.of(spell, caster, effect, worth.values()[effect]));
                }
            }
        }
        saved.write(c, Guid.low(p.guid), new SavedRows.Rows(AURAS, auras), new SavedRows.Rows(TIMERS, timers),
                new SavedRows.Rows(CHARGES, charges), new SavedRows.Rows(AMOUNTS, amounts));
    }

    /** The clock of an aura stands still while the character is away. */
    static void load(Connection c, Player p) throws SQLException {
        Map<Integer, int[]> worth = new HashMap<>();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT spell_id, effect, amount FROM character_aura_amount WHERE character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int[] of = worth.computeIfAbsent(rs.getInt(1), spell -> new int[EFFECTS + 1]);
                of[rs.getInt(2)] = rs.getInt(3);
                of[EFFECTS] |= 1 << rs.getInt(2);
            }
        }
        long nowMs = System.currentTimeMillis();
        try (PreparedStatement ps = c.prepareStatement("SELECT a.spell_id, a.caster_guid, a.stacks, a.duration_ms, "
                + "a.tick_ms, t.remaining_ms, n.charges FROM character_aura a "
                + "LEFT JOIN character_aura_timer t ON t.character_id = a.character_id AND t.spell_id = a.spell_id "
                + "AND t.caster_guid = a.caster_guid "
                + "LEFT JOIN character_aura_charge n ON n.character_id = a.character_id AND n.spell_id = a.spell_id "
                + "AND n.caster_guid = a.caster_guid WHERE a.character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                int spell = rs.getInt(1);
                int stacks = rs.getInt(3);
                int tick = rs.getInt(5);
                int left = rs.getInt(6);
                long until = left == 0 ? 0 : nowMs + left;
                p.auras.add(new Unit.Aura(spell, rs.getInt(4), stacks, 0, until, tick,
                        tick > 0 && until > 0 ? nowMs + tick : 0, rs.getLong(2)));
                int[] of = worth.get(spell);
                if (of != null) {
                    p.applied.remember(spell, new AppliedAuras.Saved(stacks, of[EFFECTS], of[0], of[1], of[2]));
                }
                if (rs.getInt(7) > 0) {
                    p.charges.put(spell, new Unit.Charges(until, rs.getInt(7)));
                }
            }
        }
    }
}
