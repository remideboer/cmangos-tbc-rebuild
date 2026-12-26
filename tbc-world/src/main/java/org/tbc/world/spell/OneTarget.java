package org.tbc.world.spell;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.SheetDiff;

/**
 * Polymorph, Fear, Hunter's Mark, Earth Shield and the like lie on one target of a caster at a time: the second one
 * ends the first (SPELL_ATTR_EX5_LIMIT_N, SpellMgr::IsSingleTargetSpells). A sheep and a pig count as the same.
 */
public final class OneTarget {
    private static final Logger log = LoggerFactory.getLogger(OneTarget.class);
    private static final int ATTR_EX5_LIMIT_N = 0x20;

    private final Set<Integer> limited = new HashSet<>();

    public void put(int spell) {
        limited.add(spell);
    }

    /** {@code caster} has just put {@code spell} on {@code target}. */
    void follow(SpellEngine e, Unit caster, Unit target, int spell) {
        if (caster == null || !limited.contains(spell)) {
            return;
        }
        for (int other : Set.copyOf(caster.oneTarget.keySet())) {
            Unit before = caster.oneTarget.get(other);
            if (!same(e, spell, other)) {
                continue;
            }
            caster.oneTarget.remove(other);
            if (before != target && before.auras.stream()
                    .anyMatch(a -> a.spellId() == other && a.casterGuid() == caster.guid)) {
                drop(e, before, other);
            }
        }
        caster.oneTarget.put(spell, target);
    }

    private static boolean same(SpellEngine e, int spell, int other) {
        SpellRules.Row a = e.rules.of(spell);
        SpellRules.Row b = e.rules.of(other);
        return spell == other || a.family() != 0 && a.family() == b.family() && (a.familyFlags() & b.familyFlags()) != 0;
    }

    /** Takes {@code spell} off and shows it to everyone near. */
    static void drop(SpellEngine e, Unit target, int spell) {
        GameMap map = e.effectMap;
        SheetDiff sheet = SheetDiff.of(target);
        AuraRemoval.drop(e, target, spell,
                map == null ? e.effectSend : Broadcaster.nearbyAndSelfSink(map, target, GameMap.VISIBILITY));
        if (map != null) {
            sheet.send(map);
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id FROM spell_template WHERE (AttributesEx5 & " + ATTR_EX5_LIMIT_N + ") <> 0")) {
            while (rs.next()) {
                put(rs.getInt(1));
            }
        } catch (Exception e) {
            log.warn("spells for one target at a time not loaded: {}", e.getMessage());
        }
    }
}
