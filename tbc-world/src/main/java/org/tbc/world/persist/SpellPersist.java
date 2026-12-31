package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.SpellCooldowns;

/**
 * The spells, skills and cooldowns of a character.
 *
 * <p>Changes when: a character has to remember something else about one of these.
 * <p>Works with: {@link SpellCooldowns} (what is still waiting), {@link SavedRows} (skips what did not change).
 */
final class SpellPersist {

    private static final SavedRows.Table SPELLS = SavedRows.Table.of("character_spell", 1, "spell_id");
    private static final SavedRows.Table SKILLS =
            SavedRows.Table.of("character_skill", 1, "skill_id", "points", "maximum");
    private static final SavedRows.Table COOLDOWNS =
            SavedRows.Table.of("character_spell_cooldown", 1, "spell_id", "ready_at");
    private static final SavedRows.Table CATEGORIES =
            SavedRows.Table.of("character_category_cooldown", 1, "category_id", "spell_id", "ready_at");
    private static final SavedRows.Table CATEGORY_ITEMS =
            SavedRows.Table.of("character_category_cooldown_item", 1, "category_id", "item_kind_id");

    private SpellPersist() {
    }

    static void writeSpells(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int spell : p.spells) {
            if (spell > 0) {
                rows.add(List.of(spell));
            }
        }
        saved.write(c, SPELLS, Guid.low(p.guid), rows);
    }

    static void writeSkills(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int slot = 0; slot < 127; slot++) {
            int base = org.tbc.world.net.wow8606.UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            int skill = p.getInt(base) & 0xFFFF;
            if (skill == 0) {
                continue;
            }
            int packed = p.getInt(base + 1);
            rows.add(List.of(skill, packed & 0xFFFF, (packed >>> 16) & 0xFFFF));
        }
        saved.write(c, SKILLS, Guid.low(p.guid), rows);
    }

    /** @return true if at least one spell row was loaded (replaces create defaults). */
    static boolean loadSpells(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT spell_id FROM character_spell WHERE character_id = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        List<Integer> loaded = new ArrayList<>();
        while (rs.next()) {
            loaded.add(rs.getInt(1));
        }
        if (loaded.isEmpty()) {
            return false;
        }
        p.spells.clear();
        p.spells.addAll(loaded);
        return true;
    }

    /** @return true if at least one skill row was loaded. */
    static boolean loadSkills(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT skill_id, points, maximum FROM character_skill WHERE character_id = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        boolean any = false;
        while (rs.next()) {
            any = true;
            int skill = rs.getInt(1);
            int value = rs.getInt(2);
            int max = rs.getInt(3);
            p.skills.learnSkill(skill, value, max, 0);
        }
        return any;
    }

    static void loadSpellCooldowns(Connection c, Player p) throws Exception {
        long nowMs = System.currentTimeMillis();
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT spell_id, ready_at FROM character_spell_cooldown WHERE character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                p.cooldowns.restoreSpell(rs.getInt(1), rs.getLong(2), nowMs);
            }
        }
        try (PreparedStatement ps = c.prepareStatement("SELECT w.category_id, w.ready_at, w.spell_id, i.item_kind_id "
                + "FROM character_category_cooldown w LEFT JOIN character_category_cooldown_item i "
                + "ON i.character_id = w.character_id AND i.category_id = w.category_id WHERE w.character_id = ?")) {
            ps.setInt(1, Guid.low(p.guid));
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                p.cooldowns.restoreCategory(rs.getInt(1), rs.getLong(2), rs.getInt(3), rs.getInt(4), nowMs);
            }
        }
    }

    static void writeSpellCooldowns(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> spells = new ArrayList<>();
        List<List<Object>> categories = new ArrayList<>();
        List<List<Object>> items = new ArrayList<>();
        for (var row : p.cooldowns.unexpiredRows(System.currentTimeMillis())) {
            if (row.spellExpireMs() != 0) {
                spells.add(List.of(row.spellId(), row.spellExpireMs()));
            }
            if (row.category() != 0) {
                categories.add(List.of(row.category(), row.spellId(), row.categoryExpireMs()));
                if (row.itemId() != 0) {
                    items.add(List.of(row.category(), row.itemId()));
                }
            }
        }
        saved.write(c, COOLDOWNS, Guid.low(p.guid), spells);
        saved.write(c, Guid.low(p.guid), new SavedRows.Rows(CATEGORIES, categories),
                new SavedRows.Rows(CATEGORY_ITEMS, items));
    }
}
