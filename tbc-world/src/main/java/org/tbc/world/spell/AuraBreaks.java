package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/** Auras that damage ends: always (Polymorph, Gouge, Sap), or with a chance (fear and roots). */
public final class AuraBreaks {
    private static final Logger log = LoggerFactory.getLogger(AuraBreaks.class);

    /** PROC_FLAG_TAKE_*: every way to get hurt. */
    private static final int PROC_TAKEN_DAMAGE = 0x1A22A8;

    private final Set<Integer> always = new HashSet<>();
    private final Set<Integer> byChance = new HashSet<>();

    public void putAlways(int spell) {
        always.add(spell);
    }

    public void putByChance(int spell) {
        byChance.add(spell);
    }

    /**
     * The auras on {@code target} that {@code damage} ends. An aura that was put on at or after {@code sinceMs} stays:
     * the damage came with the same spell (CMaNGOS DealDamage: "Not drop auras added by self").
     */
    public List<Integer> brokenBy(Unit target, int damage, long sinceMs, DoubleSupplier roll) {
        List<Integer> broken = new ArrayList<>();
        for (Unit.Aura a : target.auras) {
            boolean fresh = a.expireAtMs() > 0 && a.expireAtMs() - a.durationMs() >= sinceMs;
            if (!fresh && (always.contains(a.spellId())
                    || byChance.contains(a.spellId()) && roll.getAsDouble() < chance(target.level, damage))) {
                broken.add(a.spellId());
            }
        }
        return broken;
    }

    /** Polymorph, Sap, Freezing Trap: whatever damage it takes ends the hold. */
    public boolean endsWithAnyBlow(Unit target) {
        return target.auras.stream().anyMatch(a -> always.contains(a.spellId()));
    }

    /** Unit::HandleRemoveByDamageChanceProc. */
    static double chance(int level, int damage) {
        return damage / (double) (level > 8 ? 25 * level - 150 : 50);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT Id FROM spell_template WHERE AuraInterruptFlags & "
                    + SpellEngine.AURA_INTERRUPT_FLAG_DAMAGE)) {
                while (rs.next()) {
                    putAlways(rs.getInt(1));
                }
            }
            String broken = "(" + AuraEngine.SPELL_AURA_MOD_FEAR + ", " + AuraEngine.SPELL_AURA_MOD_ROOT + ", "
                    + AuraEngine.SPELL_AURA_MOD_PACIFY_SILENCE + ")";
            try (ResultSet rs = st.executeQuery("SELECT Id FROM spell_template WHERE ProcFlags & " + PROC_TAKEN_DAMAGE + " AND ("
                    + "EffectApplyAuraName1 IN " + broken + " OR EffectApplyAuraName2 IN " + broken
                    + " OR EffectApplyAuraName3 IN " + broken + ")")) {
                while (rs.next()) {
                    putByChance(rs.getInt(1));
                }
            }
        } catch (Exception e) {
            log.warn("auras that damage ends not loaded: {}", e.getMessage());
        }
    }
}
