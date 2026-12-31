package org.tbc.world.persist;

import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import java.sql.ResultSet;
import java.util.List;

/**
 * Reads the rows of {@code player_character} into players, for the character list and for the login.
 *
 * <p>Changes when: {@link CharacterWritePersist} writes another column.
 * <p>Works with: {@link CharacterEnumPersist} and {@link CharacterLoadPersist} (choose the rows),
 * {@code ClasslessCharacterPolicy} (stats and powers of a Hero).
 */
final class CharacterRowMapper {
    static final String SELECT = "SELECT p.*, n.name, a.item_kind_id AS ammo, w.list_index AS watched, r.cost AS reset_cost, "
            + "r.reset_at FROM player_character p LEFT JOIN character_name n ON n.character_id = p.id "
            + "LEFT JOIN character_ammo a ON a.character_id = p.id "
            + "LEFT JOIN character_watched_faction w ON w.character_id = p.id "
            + "LEFT JOIN character_talent_reset r ON r.character_id = p.id "
            + "WHERE NOT EXISTS (SELECT 1 FROM archived_character d WHERE d.character_id = p.id) AND ";

    private CharacterRowMapper() {}

    static Player from(ResultSet rs, int accountId, ObjectMgr mgr) throws Exception {
        Player p = new Player();
        p.guid = Guid.player(rs.getInt("id"));
        p.accountId = accountId;
        p.name = rs.getString("name");
        p.race = rs.getInt("race_id");
        p.clazz = rs.getInt("class_id");
        p.gender = rs.getInt("gender");
        p.level = rs.getInt("level");
        p.zoneId = rs.getInt("area_id");
        p.mapId = rs.getInt("map_id");
        p.relocate(rs.getFloat("x"), rs.getFloat("y"), rs.getFloat("z"), rs.getFloat("facing"));
        p.skin = rs.getInt("skin");
        p.face = rs.getInt("face");
        p.hairStyle = rs.getInt("hair_style");
        p.hairColor = rs.getInt("hair_color");
        p.facialHair = rs.getInt("facial_hair");
        p.atLogin = rs.getInt("login_tasks");
        if (p.name == null) {
            p.name = "";
            p.atLogin |= Player.AT_LOGIN_RENAME;
        }
        p.cinematic = rs.getInt("intro_seen");
        p.money = rs.getInt("money");
        p.honorPoints = rs.getInt("honor");
        p.experience.xp = rs.getInt("xp");
        p.watchedFaction = rs.getInt("watched");
        if (rs.wasNull()) {
            p.watchedFaction = CharacterWritePersist.NO_FACTION;
        }
        p.talentResetCost = rs.getInt("reset_cost");
        p.talentResetSec = rs.getLong("reset_at") / 1000;
        // Custom: heroic asks for no level (FR-INS-003).
        p.difficulty = rs.getInt("heroic");
        p.stableSlots = rs.getInt("stable_stalls");
        p.rest.resting = rs.getInt("resting") != 0;
        p.rest.restBonus = rs.getFloat("rested_xp");
        p.rest.logoutTimeSec = rs.getLong("logged_out_at") / 1000;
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
            // Skills loaded from character_skill after the row; create defaults only if empty.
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
        int flags = rs.getInt("flags");
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FLAGS, flags);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_AMMO_ID, rs.getInt("ammo"));
        int actionBars = rs.getInt("action_bars");
        int shift = Player.PLAYER_FIELD_BYTES_OFFSET_ACTION_BAR_TOGGLES * 8;
        int fieldBytes = p.getInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES);
        fieldBytes = (fieldBytes & ~(0xFF << shift)) | (actionBars << shift);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.PLAYER_FIELD_BYTES, fieldBytes);
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_HEALTH, Math.max(1, rs.getInt("health")));
        p.pools.rememberPools(p.health(), rs.getInt("mana"));
        if ((flags & Player.PLAYER_FLAGS_GHOST) != 0) {
            p.setGhost(true);
        }
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER1,
                Math.min(rs.getInt("mana"), p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXPOWER1)));
        p.setInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_POWER4,
                Math.min(rs.getInt("energy"), p.getInt(org.tbc.world.net.wow8606.UpdateFields.UNIT_FIELD_MAXPOWER4)));
        if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
            org.tbc.world.classless.ClasslessCharacterPolicy.applyPowers(p);
            org.tbc.world.classless.ClasslessCharacterPolicy.ensureStartingProficiencies(p);
        }
        return p;
    }
}
