package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Passive spells a player knows: talents and racial traits. CMaNGOS casts them on the player when they are learned and
 * at login; they have no icon. They are not among {@code Unit.auras}, so nothing saves, dispels or cancels them.
 *
 * <p>Only the effects in {@link #KINDS} are put on here. {@link Procs} and {@link ThreatModifiers} read their own from
 * the known spells.
 */
public final class Passives {
    private static final Logger log = LoggerFactory.getLogger(Passives.class);
    private static final int ATTR_PASSIVE = 0x40;
    private static final Set<Integer> KINDS = Set.of(SpellModifiers.SPELLMOD_FLAT, SpellModifiers.SPELLMOD_PCT);

    /** {@code line} and {@code rank} as in {@link ProcRules.Rule}; {@code stances} 0 is every form. */
    public record Row(String line, int rank, int itemClass, int subClasses, int stances) {
    }

    private final Map<Integer, Row> rows = new HashMap<>();

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    /** Puts on what the player should have now and takes off what no longer fits: a form, a weapon, a lost talent. */
    public void refresh(SpellEngine e, Player p) {
        if (rows.isEmpty()) {
            return;
        }
        List<Item> worn = p.items.values().stream().filter(i -> i.bag == 0 && i.slot < Player.EQUIPMENT_SLOT_END)
                .map(i -> p.usable(i.slot)).filter(Objects::nonNull).toList();
        int state = Objects.hash(p.spells, p.shapeshiftForm(), worn.stream().map(i -> i.entry).sorted().toList());
        if (state == p.passivesState) {
            return;
        }
        p.passivesState = state;
        Set<Integer> due = due(p, worn);
        for (int gone : p.passives.stream().filter(id -> !due.contains(id)).toList()) {
            p.passives.remove(gone);
            e.rules.sheets.touch(p);
            e.unapplyAura(p, gone);
        }
        for (int spell : due) {
            if (p.passives.add(spell)) {
                e.rules.sheets.touch(p);
                p.applied.begin(spell);
                effects(e, spell).forEach(effect -> AuraModifiers.apply(e, p, p, effect));
            }
        }
    }

    private Set<Integer> due(Player p, List<Item> worn) {
        Map<String, Integer> best = new TreeMap<>();
        for (int spell : p.spells) {
            Row row = rows.get(spell);
            if (row != null && !p.hasAura(spell) && fits(row, p, worn)) {
                best.merge(row.rank() == 0 ? "#" + spell : row.line(), spell,
                        (a, b) -> rows.get(a).rank() > rows.get(b).rank() ? a : b);
            }
        }
        return new TreeSet<>(best.values());
    }

    private static boolean fits(Row row, Player p, List<Item> worn) {
        int form = p.shapeshiftForm();
        boolean formFits = row.stances() == 0 || form > 0 && (row.stances() & 1 << form - 1) != 0;
        return formFits && (row.itemClass() < 0 || worn.stream().anyMatch(i -> i.itemClass == row.itemClass()
                && (row.subClasses() == 0 || (row.subClasses() & 1 << i.subClass) != 0)));
    }

    private static List<SpellInfo> effects(SpellEngine e, int spell) {
        List<SpellInfo> all = new ArrayList<>();
        SpellInfo first = e.info(spell);
        if (first != null) {
            all.add(first);
        }
        all.addAll(Objects.requireNonNullElse(e.extraEffectsOf(spell), List.of()));
        all.removeIf(sp -> sp.effect() != SpellEngine.EFFECT_APPLY_AURA || !KINDS.contains(sp.aura()));
        return all;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT * FROM spell_template WHERE EffectApplyAuraName1 <> 0 "
                     + "OR EffectApplyAuraName2 <> 0 OR EffectApplyAuraName3 <> 0")) {
            while (rs.next()) {
                if ((SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_PASSIVE) != 0 && applies(rs)) {
                    put(rs.getInt("Id"), new Row(rs.getString("SpellName") + ":" + rs.getInt("SpellFamilyName"),
                            ProcRules.rank(rs.getString("Rank1")), rs.getInt("EquippedItemClass"),
                            SpellTemplateLoader.sqlInt(rs, "EquippedItemSubClassMask"),
                            SpellTemplateLoader.sqlInt(rs, "Stances")));
                }
            }
        } catch (Exception e) {
            log.warn("passive spells not loaded, talents change no spell: {}", e.getMessage());
        }
    }

    private static boolean applies(ResultSet rs) throws SQLException {
        for (int i = 1; i <= 3; i++) {
            if (KINDS.contains(rs.getInt("EffectApplyAuraName" + i))) {
                return true;
            }
        }
        return false;
    }
}
