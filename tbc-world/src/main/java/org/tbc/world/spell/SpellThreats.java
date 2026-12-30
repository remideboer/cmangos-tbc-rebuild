package org.tbc.world.spell;

import org.tbc.world.gamedata.GameData;
import org.tbc.world.gamedata.SpellTables;
import org.tbc.world.gamedata.SpellTemplate;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Table spell_threat, and the spells whose attributes forbid threat on an enemy. */
public final class SpellThreats {
    private static final int ATTR_EX_NO_THREAT = 0x400;
    private static final int ATTR_EX_THREAT_ONLY_ON_MISS = 0x200000;
    private static final int ATTR_EX2_NO_INITIAL_THREAT = 0x400000;
    private static final int ATTR_EX3_PVP_ENABLING = 0x1;
    private static final int ATTR_EX4_NO_HARMFUL_THREAT = 0x10;
    private static final Row DEFAULT = new Row(0, 1f, 0f);

    /** {@code flat} comes on top when the spell lands; {@code perAttackPower} is a part of attack power added to it. */
    public record Row(int flat, float multiplier, float perAttackPower) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();
    private final Set<Integer> harmless = new HashSet<>();
    private final Set<Integer> unnoticed = new HashSet<>();
    private final Set<Integer> noticedOnMiss = new HashSet<>();

    public void put(int spellId, Row row) {
        rows.put(spellId, row);
    }

    public void putHarmless(int spellId) {
        harmless.add(spellId);
    }

    public void putAttributes(int spellId, int ex, int ex2, int ex3) {
        if ((ex & ATTR_EX_NO_THREAT) != 0
                || (ex2 & ATTR_EX2_NO_INITIAL_THREAT) != 0 && (ex3 & ATTR_EX3_PVP_ENABLING) == 0) {
            unnoticed.add(spellId);
        }
        if ((ex & ATTR_EX_THREAT_ONLY_ON_MISS) != 0) {
            noticedOnMiss.add(spellId);
        }
    }

    /** The target takes the spell as an attack. Mind Soothe only gives the caster away when it fails. */
    boolean noticed(int spellId, boolean landed) {
        return !unnoticed.contains(spellId) && !(landed && noticedOnMiss.contains(spellId));
    }

    Row of(int spellId) {
        return rows.getOrDefault(spellId, DEFAULT);
    }

    /** The damage of this spell raises no threat. */
    boolean harmless(int spellId) {
        return harmless.contains(spellId);
    }

    void load(GameData data) {
        for (SpellTemplate s : data.spells()) {
            SpellTemplate.Attributes a = s.attributes();
            putAttributes(s.id(), a.ex(), a.ex2(), a.ex3());
            if ((a.ex() & ATTR_EX_NO_THREAT) != 0 || (a.ex4() & ATTR_EX4_NO_HARMFUL_THREAT) != 0) {
                putHarmless(s.id());
            }
        }
        Map<Integer, Row> own = new HashMap<>();
        for (SpellTables.Threat t : data.tables().threats()) {
            own.put(t.spell(), new Row(t.flat(), t.multiplier(), t.perAttackPower()));
        }
        // The row of rank 1 counts for the ranks without a row of their own, so the own rows come last.
        for (SpellTables.Rank rank : data.tables().ranks()) {
            if (own.containsKey(rank.first())) {
                put(rank.spell(), own.get(rank.first()));
            }
        }
        own.forEach(this::put);
    }
}
