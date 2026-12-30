package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AppliedAuras;
import org.tbc.world.spell.SpellEngine;

/**
 * The buffs and debuffs that a character still has at logout, and what is left of them at login
 * ({@code character_aura}, CMaNGOS Player::_SaveAuras and _LoadAuras). docs/aura-persist-on-login.md
 *
 * <p>Changes when: another part of an aura has to survive a logout, or an aura may not.
 * <p>Works with: {@link AppliedAuras} (what the character wears), {@link SavedRows} (skips what did not change).
 */
final class AuraPersist {
    private static final Logger log = LoggerFactory.getLogger(AuraPersist.class);

    private static final int EFFECTS = 3;
    /** Bit of effIndexMask above those of the three effects: basepoints0-2 hold what the aura was worth. */
    private static final int AMOUNTS_KEPT = 0x80;

    private static final SavedRows.Table AURAS =
            SavedRows.Table.of("character_aura", 0, "caster_guid", "item_guid", "spell", "stackcount", "remaincharges",
                    "basepoints0", "basepoints1", "basepoints2", "periodictime0", "periodictime1", "periodictime2",
                    "maxduration", "remaintime", "effIndexMask");

    private AuraPersist() {
    }
    /**
     * Player::_SaveAuras — DELETE-all then INSERT, also here: the time left differs every save. Skip passive Battle Stance 2457 and expired
     * timed holders. remaintime/maxduration are milliseconds; permanent uses remaintime −1.
     */
    static void write(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        long nowMs = System.currentTimeMillis();
        for (Unit.Aura a : p.auras) {
            if (a.spellId() <= 0 || a.spellId() == SpellEngine.SPELL_BATTLE_STANCE) {
                continue;
            }
            int remaintime;
            if (a.expireAtMs() <= 0) {
                // Timed holders must not be written as permanent (−1) — client shows 0s forever.
                remaintime = a.durationMs() > 0 ? a.durationMs() : -1;
            } else {
                long left = a.expireAtMs() - nowMs;
                if (left <= 0) {
                    continue;
                }
                remaintime = (int) Math.min(Integer.MAX_VALUE, left);
            }
            long caster = a.casterGuid() != 0 ? a.casterGuid() : p.guid;
            Unit.Charges left = p.charges.get(a.spellId());
            int charges = left != null && left.expireAtMs() == a.expireAtMs() ? left.count() : 0;
            AppliedAuras.Saved worth = p.shields.worthOf(a);
            int[] amounts = worth == null ? new int[EFFECTS] : worth.values();
            // character_aura.caster_guid is BIGINT UNSIGNED. A creature/pet guid has the high bit set.
            // Rows from before the amounts were kept have mask 1 and no amounts.
            rows.add(List.of(Long.toUnsignedString(caster), 0, a.spellId(), Math.max(1, a.stacks()), charges,
                    amounts[0], amounts[1], amounts[2], a.amplitudeMs(), 0, 0, a.durationMs(), remaintime,
                    worth == null ? 1 : worth.mask() | AMOUNTS_KEPT));
        }
        saved.write(c, AURAS, Guid.low(p.guid), rows);
    }

    /**
     * Player::_LoadAuras — restore holders; positive buffs keep full remaintime (no offline tick).
     * expireAtMs = now + remaintime when remaintime ≥ 0; permanent when remaintime &lt; 0.
     */
    static void load(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT caster_guid, item_guid, spell, stackcount, remaincharges, "
                        + "basepoints0, basepoints1, basepoints2, periodictime0, periodictime1, periodictime2, "
                        + "maxduration, remaintime, effIndexMask FROM character_aura WHERE guid = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        long nowMs = System.currentTimeMillis();
        while (rs.next()) {
            int spellId = 0;
            try {
                spellId = rs.getInt("spell");
                if (spellId <= 0 || spellId == SpellEngine.SPELL_BATTLE_STANCE) {
                    continue;
                }
                int stacks = Math.max(1, rs.getInt("stackcount"));
                int maxduration = rs.getInt("maxduration");
                int remaintime = rs.getInt("remaintime");
                int amplitude = rs.getInt("periodictime0");
                long caster = unsignedCaster(rs.getString("caster_guid"));
                long expireAt;
                if (remaintime < 0) {
                    // Heal bad rows: timed maxduration saved as permanent remaintime −1.
                    expireAt = maxduration > 0 ? nowMs + maxduration : 0;
                } else {
                    expireAt = nowMs + remaintime;
                }
                long nextTick = amplitude > 0 && expireAt > 0 ? nowMs + amplitude : 0;
                p.auras.add(new Unit.Aura(spellId, maxduration, stacks, 0, expireAt, amplitude, nextTick, caster));
                int mask = rs.getInt("effIndexMask");
                if ((mask & AMOUNTS_KEPT) != 0) {
                    p.applied.remember(spellId, new AppliedAuras.Saved(stacks, mask & ~AMOUNTS_KEPT,
                            rs.getInt("basepoints0"), rs.getInt("basepoints1"), rs.getInt("basepoints2")));
                }
                int charges = rs.getInt("remaincharges");
                if (charges > 0) {
                    p.charges.put(spellId, new Unit.Charges(expireAt, charges));
                }
            } catch (RuntimeException | SQLException e) {
                log.warn("skip aura spell {}: {}", spellId, e.getMessage());
            }
        }
    }

    /** character_aura.caster_guid is BIGINT UNSIGNED. Pet guids do not fit in a signed long. */
    private static long unsignedCaster(String text) {
        if (text == null || text.isEmpty()) {
            return 0;
        }
        return Long.parseUnsignedLong(text);
    }
}
