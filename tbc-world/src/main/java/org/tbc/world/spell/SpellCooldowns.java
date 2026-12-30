package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.Set;
import java.util.function.IntPredicate;

/**
 * What a unit has to wait for: the global cooldown for each group of spells, and the cooldown of a spell and of its
 * category (CMaNGOS WorldObject::m_GCDCatMap, m_cooldownMap).
 *
 * <p>Changes when: spells have to keep each other waiting in another way.
 * <p>Works with: {@code Player} (holds one), {@link SpellCategories} (which spells and items share a cooldown),
 * {@link CastReadiness} and {@link SpellEngine} (ask and start it).
 */
public final class SpellCooldowns {
    /** Spell.dbc StartRecoveryCategory shared by almost every player spell. */
    public static final int GCD_CATEGORY_NORMAL = 133;
    /** Spell.dbc StartRecoveryTime for that category. */
    public static final int GCD_NORMAL_MS = 1500;

    private final Map<Integer, Long> gcdUntilMs = new HashMap<>();
    /** WorldObject::m_cooldownMap by spell id — expire time of RecoveryTime. */
    private final Map<Integer, Long> spellUntilMs = new HashMap<>();
    /** m_cooldownMap by category — expire time of CategoryRecoveryTime, with the spell / item that set it. */
    private final Map<Integer, CategoryCooldown> categoryUntil = new HashMap<>();

    /** One category cooldown: expire time plus the spell and item that started it (client keys it by spell). */
    public record CategoryCooldown(long untilMs, int spellId, int itemId) {}

    /** WorldObject::AddGCD: a zero duration adds nothing. */
    public void addGcd(int category, int durationMs, long nowMs) {
        if (durationMs <= 0) {
            return;
        }
        gcdUntilMs.put(category, nowMs + durationMs);
    }

    /** WorldObject::HasGCD for the spell's category. */
    public boolean hasGcd(int category, long nowMs) {
        Long until = gcdUntilMs.get(category);
        return until != null && until > nowMs;
    }

    /** Spell::cancel → ResetGCD: a cancelled cast gives the GCD back. */
    public void resetGcd(int category) {
        gcdUntilMs.remove(category);
    }

    /** Player::RemoveSomeCooldown: forget every cooldown whose spell matches; returns those spells. */
    public List<Integer> clearIf(IntPredicate which) {
        TreeSet<Integer> gone = new TreeSet<>();
        spellUntilMs.keySet().stream().filter(which::test).forEach(gone::add);
        categoryUntil.values().stream().map(CategoryCooldown::spellId).filter(which::test).forEach(gone::add);
        spellUntilMs.keySet().removeAll(gone);
        categoryUntil.values().removeIf(cd -> gone.contains(cd.spellId()));
        return new ArrayList<>(gone);
    }

    /** Player::AddCooldown RecoveryTime for this spell id. Zero duration adds nothing. */
    public void addSpell(int spellId, int recoveryMs, long nowMs) {
        if (recoveryMs <= 0) {
            return;
        }
        spellUntilMs.put(spellId, nowMs + recoveryMs);
    }

    /**
     * Player::AddCooldown with category: RecoveryTime on the spell id and CategoryRecoveryTime on
     * the category (shared by every spell / item of that category). Zero durations add nothing.
     */
    public void addSpell(int spellId, int recoveryMs, int category, int categoryRecoveryMs, int itemId, long nowMs) {
        addSpell(spellId, recoveryMs, nowMs);
        if (category != 0 && categoryRecoveryMs > 0) {
            categoryUntil.put(category, new CategoryCooldown(nowMs + categoryRecoveryMs, spellId, itemId));
        }
    }

    /** Player::AddCooldown for a resolved {@link SpellCategories.Cooldown}. */
    public void add(SpellCategories.Cooldown cd, long nowMs) {
        addSpell(cd.spellId(), cd.recoveryMs(), cd.category(), cd.categoryRecoveryMs(), cd.itemId(), nowMs);
    }

    /** WorldObject::IsSpellReady for RecoveryTime only (no category). */
    public boolean isSpellReady(int spellId, long nowMs) {
        Long until = spellUntilMs.get(spellId);
        return until == null || until <= nowMs;
    }

    /** WorldObject::IsSpellReady: RecoveryTime of the spell and CategoryRecoveryTime of its category. */
    public boolean isSpellReady(int spellId, int category, long nowMs) {
        if (!isSpellReady(spellId, nowMs)) {
            return false;
        }
        if (category == 0) {
            return true;
        }
        CategoryCooldown cd = categoryUntil.get(category);
        return cd == null || cd.untilMs() <= nowMs;
    }

    /**
     * PlayerPersist clone of m_cooldownMap. GCD is not persisted (CMaNGOS _SaveSpellCooldowns).
     */
    public void copyFrom(SpellCooldowns src) {
        spellUntilMs.clear();
        spellUntilMs.putAll(src.spellUntilMs);
        categoryUntil.clear();
        categoryUntil.putAll(src.categoryUntil);
    }

    /** Player::_LoadSpellCooldowns: skip rows whose SpellExpireTime is already past. */
    public void restoreSpell(int spellId, long expireMs, long nowMs) {
        if (expireMs > nowMs) {
            spellUntilMs.put(spellId, expireMs);
        }
    }

    /** Player::_LoadSpellCooldowns: Category / CategoryExpireTime of the same row. */
    public void restoreCategory(int category, long expireMs, int spellId, int itemId, long nowMs) {
        if (category != 0 && expireMs > nowMs) {
            categoryUntil.put(category, new CategoryCooldown(expireMs, spellId, itemId));
        }
    }

    /** Player::_SaveSpellCooldowns: spell id → expire epoch-ms for rows that have not elapsed. */
    public Map<Integer, Long> unexpiredSpellExpireMs(long nowMs) {
        Map<Integer, Long> out = new HashMap<>();
        for (Map.Entry<Integer, Long> e : spellUntilMs.entrySet()) {
            if (e.getValue() > nowMs) {
                out.put(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    /** One character_spell_cooldown row (expire values epoch-ms, 0 = none). */
    public record Row(int spellId, long spellExpireMs, int category, long categoryExpireMs, int itemId) {}

    /** Player::_SaveSpellCooldowns rows: one per spell id, carrying its unexpired category cooldown. */
    public List<Row> unexpiredRows(long nowMs) {
        Map<Integer, Row> bySpell = new TreeMap<>();
        for (Map.Entry<Integer, Long> e : unexpiredSpellExpireMs(nowMs).entrySet()) {
            bySpell.put(e.getKey(), new Row(e.getKey(), e.getValue(), 0, 0, 0));
        }
        for (Map.Entry<Integer, CategoryCooldown> e : categoryUntil.entrySet()) {
            CategoryCooldown cd = e.getValue();
            if (cd.untilMs() <= nowMs) {
                continue;
            }
            Row prev = bySpell.get(cd.spellId());
            long spellExpire = prev == null ? 0 : prev.spellExpireMs();
            bySpell.put(cd.spellId(), new Row(cd.spellId(), spellExpire, e.getKey(), cd.untilMs(), cd.itemId()));
        }
        return new ArrayList<>(bySpell.values());
    }

    /** Player::SendInitialSpells cooldown block — leftover ms per spell and per category. */
    public List<RemainingSpell> remainingSpells(long nowMs) {
        List<RemainingSpell> out = new ArrayList<>();
        for (Row r : unexpiredRows(nowMs)) {
            int remain = r.spellExpireMs() > 0 ? (int) (r.spellExpireMs() - nowMs) : 0;
            int catRemain = r.categoryExpireMs() > 0 ? (int) (r.categoryExpireMs() - nowMs) : 0;
            out.add(new RemainingSpell(r.spellId(), r.itemId(), r.category(), remain, catRemain));
        }
        return out;
    }

    public record RemainingSpell(int spellId, int itemId, int category, int remainMs, int catRemainMs) {}
}
