package org.tbc.world.persist;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

/** character_spell, character_skills and character_spell_cooldown rows (CMaNGOS Player::_SaveSpells / _SaveSkills / _SaveSpellCooldowns and their loaders). Split out of CharacterStore; CharacterStore.save/load stay the public surface. */
final class SpellPersist {

    private static final SavedRows.Table SPELLS =
            SavedRows.Table.of("character_spell", 1, "spell", "active", "disabled");
    private static final SavedRows.Table SKILLS =
            SavedRows.Table.of("character_skills", 1, "skill", "`value`", "`max`");
    private static final SavedRows.Table COOLDOWNS =
            SavedRows.Table.of("character_spell_cooldown", 1, "SpellId", "SpellExpireTime", "Category",
                    "CategoryExpireTime", "ItemId");

    private SpellPersist() {
    }

    static void writeSpells(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (int spell : p.spells) {
            if (spell > 0) {
                rows.add(List.of(spell, 1, 0));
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
                "SELECT spell FROM character_spell WHERE guid = ? AND disabled = 0");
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
                "SELECT skill, `value`, `max` FROM character_skills WHERE guid = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        boolean any = false;
        while (rs.next()) {
            any = true;
            int skill = rs.getInt(1);
            int value = rs.getInt(2);
            int max = rs.getInt(3);
            p.learnSkill(skill, value, max, 0);
        }
        return any;
    }

    /** Player::_LoadSpellCooldowns — SpellExpireTime is unix seconds. */
    static void loadSpellCooldowns(Connection c, Player p) throws Exception {
        PreparedStatement ps = c.prepareStatement(
                "SELECT SpellId, SpellExpireTime, Category, CategoryExpireTime, ItemId FROM character_spell_cooldown WHERE guid = ?");
        ps.setInt(1, Guid.low(p.guid));
        ResultSet rs = ps.executeQuery();
        long nowMs = System.currentTimeMillis();
        while (rs.next()) {
            int spellId = rs.getInt("SpellId");
            long expireMs = rs.getLong("SpellExpireTime") * 1000L;
            p.cooldowns.restoreSpell(spellId, expireMs, nowMs);
            p.cooldowns.restoreCategory(rs.getInt("Category"), rs.getLong("CategoryExpireTime") * 1000L,
                    spellId, rs.getInt("ItemId"), nowMs);
        }
    }

    /** Player::_SaveSpellCooldowns; expire as unix seconds. */
    static void writeSpellCooldowns(Connection c, Player p, SavedRows saved) throws Exception {
        List<List<Object>> rows = new ArrayList<>();
        for (var row : p.cooldowns.unexpiredRows(System.currentTimeMillis())) {
            rows.add(List.of(row.spellId(), row.spellExpireMs() / 1000L, row.category(),
                    row.categoryExpireMs() / 1000L, row.itemId()));
        }
        saved.write(c, COOLDOWNS, Guid.low(p.guid), rows);
    }
}
