package org.tbc.world.persist;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.Bn;
import org.tbc.common.DbPool;
import org.tbc.common.Srp6;
import org.tbc.world.entity.Guid;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

/** SQL of the local test account: the login row, and the rows a deleted test character leaves behind. */
public final class TestAccountPersist {
    private static final Logger log = LoggerFactory.getLogger(TestAccountPersist.class);
    private static final int EXPANSION_TBC = 1;

    /**
     * {@link CharacterStore#delete} removes the characters row only. After a restart MAX(guid)+1 can hand the
     * guid out again, and the new character would inherit what is still stored under it. Children go first.
     */
    private static final List<String> CHARACTER_ROWS = List.of(
            "DELETE FROM pet_aura WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM pet_spell WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM pet_spell_cooldown WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM character_pet WHERE owner = ?",
            "DELETE FROM character_pet_declinedname WHERE owner = ?",
            "DELETE FROM mail_items WHERE receiver = ?",
            "DELETE FROM mail WHERE receiver = ?",
            "DELETE FROM item_loot WHERE owner_guid = ?",
            "DELETE FROM item_instance WHERE owner_guid = ?",
            "DELETE FROM character_social WHERE friend = ?",
            "DELETE FROM corpse WHERE player = ?",
            "DELETE FROM petition WHERE ownerguid = ?",
            "DELETE FROM petition_sign WHERE playerguid = ?",
            "DELETE FROM group_member WHERE memberGuid = ?");
    private static final List<String> TABLES_BY_GUID = List.of(
            "character_account_data", "character_action", "character_aura", "character_battleground_data",
            "character_declinedname", "character_gifts", "character_hero_stats", "character_hero_trainer_tier",
            "character_homebind",
            "character_instance", "character_inventory", "character_queststatus", "character_queststatus_daily",
            "character_queststatus_weekly", "character_queststatus_monthly", "character_reputation",
            "character_skills", "character_social", "character_spell", "character_spell_cooldown",
            "character_stats", "guild_member", "arena_team_member");

    private TestAccountPersist() {}

    /** Creates the account as a normal player, or sets its password back. Other columns are left alone. */
    public static void ensureAccount(DbPool login, String username, String password) {
        if (login == null) {
            return;
        }
        Srp6.Verifier v = Srp6.makeVerifier(username, password);
        String verifier = Bn.leToBeHex(v.vLe());
        String salt = Bn.leToBeHex(v.salt());
        try (Connection c = login.get()) {
            try (PreparedStatement ps = c.prepareStatement("UPDATE account SET v = ?, s = ? WHERE username = ?")) {
                ps.setString(1, verifier);
                ps.setString(2, salt);
                ps.setString(3, username);
                if (ps.executeUpdate() > 0) {
                    return;
                }
            }
            try (PreparedStatement ps = c.prepareStatement("INSERT INTO account (username, v, s, joindate, "
                    + "expansion, gmlevel) VALUES (?, ?, ?, NOW(), ?, 0)")) {
                ps.setString(1, username);
                ps.setString(2, verifier);
                ps.setString(3, salt);
                ps.setInt(4, EXPANSION_TBC);
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            log.warn("test account {}: {}", username, e.getMessage());
        }
    }

    /** A table this database does not have is skipped. */
    public static void purgeCharacter(DbPool chars, long guid) {
        if (chars == null) {
            return;
        }
        try (Connection c = chars.get()) {
            for (String sql : CHARACTER_ROWS) {
                delete(c, sql, Guid.low(guid));
            }
            for (String table : TABLES_BY_GUID) {
                delete(c, "DELETE FROM " + table + " WHERE guid = ?", Guid.low(guid));
            }
        } catch (SQLException e) {
            log.warn("test character {}: {}", Guid.low(guid), e.getMessage());
        }
    }

    private static void delete(Connection c, String sql, int guid) {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, guid);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.debug("test character {}: {}", guid, e.getMessage());
        }
    }
}
