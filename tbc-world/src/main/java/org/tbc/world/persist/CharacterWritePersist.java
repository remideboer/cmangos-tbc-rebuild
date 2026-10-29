package org.tbc.world.persist;

import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.Statement;

/** SQL writes for the characters row, action bars, and classless hero stats. */
final class CharacterWritePersist {
    private CharacterWritePersist() {}

    static void writeCharactersRow(Connection c, Player p) throws Exception {
        PreparedStatement del = c.prepareStatement("DELETE FROM characters WHERE guid = ?");
        del.setInt(1, Guid.low(p.guid));
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO characters (guid,account,name,race,class,gender,level,xp,money,playerBytes,playerBytes2,playerFlags,position_x,position_y,position_z,map,dungeon_difficulty,orientation,online,cinematic,totaltime,leveltime,logout_time,is_logout_resting,rest_bonus,zone,at_login,health,power1,power2,power3,power4,power5,watchedFaction,actionBars) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)");
        int i = 1;
        ins.setInt(i++, Guid.low(p.guid));
        ins.setInt(i++, p.accountId);
        ins.setString(i++, p.name);
        ins.setInt(i++, p.race);
        ins.setInt(i++, p.clazz);
        ins.setInt(i++, p.gender);
        ins.setInt(i++, p.level);
        ins.setInt(i++, p.xp);
        ins.setInt(i++, p.money);
        int pb = (p.skin & 0xFF) | ((p.face & 0xFF) << 8) | ((p.hairStyle & 0xFF) << 16) | ((p.hairColor & 0xFF) << 24);
        ins.setInt(i++, pb);
        ins.setInt(i++, p.facialHair & 0xFF);
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS));
        ins.setFloat(i++, p.x);
        ins.setFloat(i++, p.y);
        ins.setFloat(i++, p.z);
        ins.setInt(i++, p.mapId);
        ins.setInt(i++, p.difficulty);
        ins.setFloat(i++, p.o);
        ins.setInt(i++, p.online ? 1 : 0);
        ins.setInt(i++, p.cinematic);
        ins.setInt(i++, 0);
        ins.setInt(i++, 0);
        long logoutSec = System.currentTimeMillis() / 1000;
        p.logoutTimeSec = logoutSec;
        ins.setLong(i++, logoutSec);
        // Persist inn rest from live RESTING flag (SetRestType) or the logout resting bit.
        boolean logoutResting = p.resting
                || (p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS) & Player.PLAYER_FLAGS_RESTING) != 0;
        p.resting = logoutResting;
        ins.setInt(i++, logoutResting ? 1 : 0);
        ins.setFloat(i++, p.restBonus);
        ins.setInt(i++, p.zoneId);
        ins.setInt(i++, p.atLogin);
        ins.setInt(i++, p.health());
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER1));
        ins.setInt(i++, 0);
        ins.setInt(i++, 0);
        ins.setInt(i++, p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER4));
        ins.setInt(i++, 0);
        ins.setLong(i++, Integer.toUnsignedLong(p.watchedFaction));
        // CMaNGOS SaveToDB actionBars = GetByteValue(PLAYER_FIELD_BYTES, 2).
        ins.setInt(i++, (p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES) >>> 16) & 0xFF);
        ins.executeUpdate();
    }

    static void writeHeroStats(Connection c, Player p) throws Exception {
        if (!org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            return;
        }
        try (Statement st = c.createStatement()) {
            st.execute("""
                    CREATE TABLE IF NOT EXISTS character_hero_stats (
                      guid INT PRIMARY KEY,
                      unspent INT NOT NULL,
                      str INT NOT NULL,
                      agi INT NOT NULL,
                      sta INT NOT NULL,
                      inte INT NOT NULL,
                      spi INT NOT NULL,
                      reset_count INT NOT NULL DEFAULT 0)
                    """);
            try {
                st.execute("ALTER TABLE character_hero_stats ADD COLUMN reset_count INT NOT NULL DEFAULT 0");
            } catch (Exception ignored) {
                // column already present
            }
        }
        PreparedStatement del = c.prepareStatement("DELETE FROM character_hero_stats WHERE guid = ?");
        del.setInt(1, Guid.low(p.guid));
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_hero_stats (guid, unspent, str, agi, sta, inte, spi, reset_count) "
                        + "VALUES (?,?,?,?,?,?,?,?)");
        ins.setInt(1, Guid.low(p.guid));
        ins.setInt(2, p.heroStats.unspent());
        ins.setInt(3, p.heroStats.spent(org.tbc.world.classless.HeroStatAllocation.STR));
        ins.setInt(4, p.heroStats.spent(org.tbc.world.classless.HeroStatAllocation.AGI));
        ins.setInt(5, p.heroStats.spent(org.tbc.world.classless.HeroStatAllocation.STA));
        ins.setInt(6, p.heroStats.spent(org.tbc.world.classless.HeroStatAllocation.INTELLECT));
        ins.setInt(7, p.heroStats.spent(org.tbc.world.classless.HeroStatAllocation.SPI));
        ins.setInt(8, p.heroStats.resetCount());
        ins.executeUpdate();
    }

    static void writeActions(Connection c, Player p) throws Exception {
        PreparedStatement del = c.prepareStatement("DELETE FROM character_action WHERE guid = ?");
        del.setInt(1, Guid.low(p.guid));
        del.executeUpdate();
        PreparedStatement ins = c.prepareStatement(
                "INSERT INTO character_action (guid, button, action, type) VALUES (?,?,?,?)");
        for (int button = 0; button < 132; button++) {
            int packed = p.actionButtons[button];
            if (packed == 0) {
                continue;
            }
            ins.setInt(1, Guid.low(p.guid));
            ins.setInt(2, button);
            ins.setInt(3, packed & 0xFFFFFF);
            ins.setInt(4, (packed >>> 24) & 0xFF);
            ins.addBatch();
        }
        ins.executeBatch();
    }
}
