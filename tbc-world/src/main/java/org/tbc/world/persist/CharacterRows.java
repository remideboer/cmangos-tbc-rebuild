package org.tbc.world.persist;

import org.tbc.common.DbPool;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * Every row that belongs to one character, in all tables: what has to go when the character is deleted, and which
 * number is still free for a new one. The database has no foreign keys that could do this.
 *
 * <p>Changes when: a table is added that keeps something per character.
 * <p>Works with: {@link CharacterStore} (asks for both), {@link MissingTable} (a smaller database is fine).
 */
final class CharacterRows {
    private record Column(String table, String name) {
    }

    /**
     * Children go before the rows that lead to them. A parcel that still has to be paid for is not of its receiver
     * yet: CMaNGOS sends it back, here it stays, and {@link #firstFree} keeps its number from being used again.
     * A wrapped gift that was given away stays with whoever has it.
     */
    private static final List<String> LINKED = List.of(
            "DELETE FROM pet_aura WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM pet_spell WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM pet_spell_cooldown WHERE guid IN (SELECT id FROM character_pet WHERE owner = ?)",
            "DELETE FROM item_instance WHERE guid IN (SELECT mi.item_guid FROM mail_items mi JOIN mail m "
                    + "ON m.id = mi.mail_id WHERE m.receiver = ? AND m.cod = 0)",
            "DELETE FROM mail_items WHERE mail_id IN (SELECT id FROM mail WHERE receiver = ? AND cod = 0)",
            "DELETE FROM mail WHERE receiver = ? AND cod = 0",
            "DELETE FROM character_gifts WHERE item_guid IN (SELECT guid FROM item_instance WHERE owner_guid = ?)",
            "UPDATE character_gifts SET guid = 0 WHERE guid = ?");

    private static final List<Column> OWNED = List.of(
            new Column("character_pet", "owner"), new Column("character_pet_declinedname", "owner"),
            new Column("item_loot", "owner_guid"), new Column("item_instance", "owner_guid"),
            new Column("character_social", "guid"), new Column("character_social", "friend"),
            new Column("corpse", "player"), new Column("petition", "ownerguid"),
            new Column("petition_sign", "playerguid"), new Column("group_member", "memberGuid"),
            new Column("group_instance", "leaderGuid"), new Column("guild_member", "guid"),
            new Column("arena_team_member", "guid"), new Column("character_account_data", "guid"),
            new Column("character_action", "guid"), new Column("character_aura", "guid"),
            new Column("character_battleground_data", "guid"), new Column("character_daily_quest", "guid"),
            new Column("character_declinedname", "guid"), new Column("character_hero_stats", "guid"),
            new Column("character_hero_trainer_tier", "guid"), new Column("character_homebind", "guid"),
            new Column("character_instance", "guid"), new Column("character_inventory", "guid"),
            new Column("character_queststatus", "guid"), new Column("character_queststatus_daily", "guid"),
            new Column("character_queststatus_weekly", "guid"), new Column("character_queststatus_monthly", "guid"),
            new Column("character_reputation", "guid"), new Column("character_skills", "guid"),
            new Column("character_spell", "guid"), new Column("character_spell_cooldown", "guid"),
            new Column("character_stats", "guid"), new Column("characters", "guid"));

    /** Not deleted, but whoever gets the number would get this too. */
    private static final List<Column> REFERRING = List.of(
            new Column("mail", "receiver"), new Column("auction", "itemowner"), new Column("auction", "buyguid"));

    private CharacterRows() {}

    /** Everything goes, or nothing. A table that this database does not have is skipped. */
    private static void deleteAll(DbPool chars, int guid) throws SQLException {
        try (Connection c = chars.get()) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                delete(c, guid);
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        }
    }

    private static void delete(Connection c, int guid) throws SQLException {
        for (String sql : LINKED) {
            run(c, sql, guid);
        }
        for (Column column : OWNED) {
            run(c, "DELETE FROM " + column.table() + " WHERE " + column.name() + " = ?", guid);
        }
    }

    private static void run(Connection c, String sql, int guid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, guid);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (!MissingTable.is(e)) {
                throw e;
            }
        }
    }

    /** Above every number that a row still mentions, so that a new character never gets what another left behind. */
    static int firstFree(Connection c) throws SQLException {
        long highest = 0;
        for (List<Column> columns : List.of(OWNED, REFERRING)) {
            for (Column column : columns) {
                highest = Math.max(highest, highest(c, column));
            }
        }
        return (int) (highest + 1);
    }

    private static long highest(Connection c, Column column) throws SQLException {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT MAX(" + column.name() + ") FROM " + column.table())) {
            return rs.next() ? rs.getLong(1) : 0;
        } catch (SQLException e) {
            if (MissingTable.is(e)) {
                return 0;
            }
            throw e;
        }
    }

    /** Refused for a guild leader, and for a character of another account: the number comes from the client. */
    static CharacterStore.Deletion deleteOf(DbPool chars, int accountId, int guid) throws SQLException {
        try (Connection c = chars.get()) {
            if (leadsGuild(c, guid)) {
                return CharacterStore.Deletion.GUILD_LEADER;
            }
            if (!CharacterLoadPersist.exists(c, accountId, guid)) {
                return CharacterStore.Deletion.FAILED;
            }
        }
        deleteAll(chars, guid);
        return CharacterStore.Deletion.DONE;
    }

    /** Characters that were marked as deleted before {@code cutoffSec}. */
    static void deleteExpired(DbPool chars, long cutoffSec) throws SQLException {
        List<Integer> expired = new ArrayList<>();
        try (Connection c = chars.get();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT guid FROM characters WHERE deleteDate IS NOT NULL AND deleteDate < ?")) {
            ps.setLong(1, cutoffSec);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    expired.add(rs.getInt(1));
                }
            }
        }
        for (int guid : expired) {
            deleteAll(chars, guid);
        }
    }

    private static boolean leadsGuild(Connection c, int guid) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT 1 FROM guild WHERE leaderGuid = ?")) {
            ps.setInt(1, guid);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            if (MissingTable.is(e)) {
                return false;
            }
            throw e;
        }
    }
}
