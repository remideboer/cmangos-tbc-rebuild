package org.tbc.world.persist;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.ResultSet;
import java.util.List;

/**
 * Maps a {@code characters} ResultSet row into a Player (shared by enum + load).
 *
 * <p>Changes when: the {@code characters} table gets another column that a Player needs.
 * <p>Works with: {@link CharacterStore} and {@link CharacterLoadPersist} (read the rows),
 * {@code ClasslessCharacterPolicy} (stats and powers of a Hero).
 */
final class CharacterRowMapper {
    private CharacterRowMapper() {}

    static Player from(ResultSet rs, int accountId, ObjectMgr mgr) throws Exception {
        Player p = new Player();
        p.guid = Guid.player(rs.getInt("guid"));
        p.accountId = accountId;
        p.name = rs.getString("name");
        p.race = rs.getInt("race");
        p.clazz = rs.getInt("class");
        p.gender = rs.getInt("gender");
        p.level = rs.getInt("level");
        p.zoneId = rs.getInt("zone");
        p.mapId = rs.getInt("map");
        p.relocate(rs.getFloat("position_x"), rs.getFloat("position_y"), rs.getFloat("position_z"),
                col(rs, "orientation", 0f));
        int pb = rs.getInt("playerBytes");
        p.skin = pb & 0xFF;
        p.face = (pb >>> 8) & 0xFF;
        p.hairStyle = (pb >>> 16) & 0xFF;
        p.hairColor = (pb >>> 24) & 0xFF;
        p.facialHair = rs.getInt("playerBytes2") & 0xFF;
        p.atLogin = rs.getInt("at_login");
        p.cinematic = rs.getInt("cinematic");
        p.money = col(rs, "money", 0);
        p.experience.xp = col(rs, "xp", 0);
        p.watchedFaction = (int) col(rs, "watchedFaction", 0L); // unsigned: none is 4294967295
        // Player::LoadFromDB: an unknown difficulty is normal. Custom: heroic asks for no level (FR-INS-003).
        p.difficulty = col(rs, "dungeon_difficulty", 0) == 1 ? 1 : 0;
        p.rest.resting = col(rs, "is_logout_resting", 0) != 0;
        p.rest.restBonus = col(rs, "rest_bonus", 0f);
        p.rest.logoutTimeSec = col(rs, "logout_time", 0L);
        CharacterStore.fillRace(p);
        if (mgr != null) {
            var ci = mgr.create(p.race, p.clazz);
            if (p.spells.isEmpty() && !org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
                List<Integer> sp = mgr.createSpells.get((int) ObjectMgr.key(p.race, p.clazz));
                if (sp != null) {
                    p.spells.addAll(sp);
                }
            }
            if (p.bindMap == 0) {
                p.bindMap = ci.map();
                p.bindZone = ci.zone();
                p.bindX = ci.x();
                p.bindY = ci.y();
                p.bindZ = ci.z();
            }
            // Skills loaded from character_skills after row; create defaults only if empty.
        }
        if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyStartingStats(p,
                    mgr != null && mgr.levelStats != null ? mgr.levelStats : null);
        } else {
            CharacterStore.initStatsForLevel(p, mgr);
        }
        p.applyCreateFields();
        CharacterStore.applyOfflineRest(p);
        if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyPowers(p);
        }
        int flags = col(rs, "playerFlags", 0);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS, flags);
        // CMaNGOS LoadFromDB fields[57] → PLAYER_AMMO_ID.
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID, col(rs, "ammoId", 0));
        // CMaNGOS LoadFromDB fields[59] → SetByteValue(PLAYER_FIELD_BYTES, ACTION_BAR_TOGGLES).
        int actionBars = col(rs, "actionBars", 0) & 0xFF;
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        int fieldBytes = p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES);
        fieldBytes = (fieldBytes & ~(0xFF << shift)) | (actionBars << shift);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES, fieldBytes);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_HEALTH, Math.max(1, col(rs, "health", 50)));
        p.pools.rememberPools(p.health(), col(rs, "power1", 0));
        if ((flags & Player.PLAYER_FLAGS_GHOST) != 0) {
            p.setGhost(true);
        }
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER1,
                Math.min(col(rs, "power1", 0), p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXPOWER1)));
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER4,
                Math.min(col(rs, "power4", 0), p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXPOWER4)));
        if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyPowers(p);
            org.tbc.world.classless.ClasslessCharacterPolicy.ensureStartingProficiencies(p);
        }
        return p;
    }

    static int col(ResultSet rs, String n, int def) {
        try {
            return rs.getInt(n);
        } catch (Exception e) {
            return def;
        }
    }

    static float col(ResultSet rs, String n, float def) {
        try {
            return rs.getFloat(n);
        } catch (Exception e) {
            return def;
        }
    }

    static long col(ResultSet rs, String n, long def) {
        try {
            return rs.getLong(n);
        } catch (Exception e) {
            return def;
        }
    }
}
