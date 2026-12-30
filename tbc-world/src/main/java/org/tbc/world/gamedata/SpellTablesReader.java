package org.tbc.world.gamedata;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import static org.tbc.world.gamedata.GameTable.bits;
import static org.tbc.world.gamedata.GameTable.mask;
import static org.tbc.world.gamedata.GameTable.rows;

/**
 * Reads the small tables about spells.
 *
 * <p>Changes when: one of these tables changes, or {@link SpellTables} gets something new.
 * <p>Works with: {@link SpellTables} (what it makes), {@link GameTable} (runs the queries).
 */
public final class SpellTablesReader {
    private static final Logger log = LoggerFactory.getLogger(SpellTablesReader.class);

    private SpellTablesReader() {
    }

    public static SpellTables read(Connection c) {
        return new SpellTables(
                rows(c, "ranks of spells", "SELECT spell_id, prev_spell, first_spell, `rank`, req_spell FROM spell_chain",
                        rs -> new SpellTables.Rank(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getInt(5))),
                rows(c, "spells that talents change", "SELECT entry, effectId, SpellFamilyMask FROM spell_affect",
                        rs -> new SpellTables.Affected(rs.getInt(1), rs.getInt(2), mask(rs, "SpellFamilyMask"))),
                rows(c, "threat of spells", "SELECT entry, Threat, multiplier, ap_bonus FROM spell_threat",
                        rs -> new SpellTables.Threat(rs.getInt(1), rs.getInt(2), rs.getFloat(3), rs.getFloat(4))),
                rows(c, "spells taught together", "SELECT entry, SpellID FROM spell_learn_spell",
                        rs -> new SpellTables.Taught(rs.getInt(1), rs.getInt(2))),
                rows(c, "destinations of spells", "SELECT id, target_map, target_position_x, target_position_y, "
                                + "target_position_z, target_orientation FROM spell_target_position",
                        rs -> new SpellTables.Place(rs.getInt(1), rs.getInt(2), rs.getFloat(3), rs.getFloat(4),
                                rs.getFloat(5), rs.getFloat(6))),
                rows(c, "cones of spells", "SELECT Id, ConeDegrees FROM spell_cone",
                        rs -> new SpellTables.Cone(rs.getInt(1), rs.getInt(2))),
                rows(c, "creatures that spells ask for",
                        "SELECT entry, type, targetEntry, inverseEffectMask FROM spell_script_target",
                        rs -> new SpellTables.Named(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4))),
                rows(c, "talents that strengthen a pet", "SELECT spell, pet, aura FROM spell_pet_auras",
                        rs -> new SpellTables.PetAura(rs.getInt(1), rs.getInt(2), rs.getInt(3))),
                rows(c, "events for procs", "SELECT * FROM spell_proc_event", SpellTablesReader::procEvent),
                rows(c, "procs of enchants", "SELECT entry, ppmRate FROM spell_proc_item_enchant",
                        rs -> new SpellTables.EnchantProc(rs.getInt(1), rs.getFloat(2))),
                rows(c, "auras of areas", "SELECT * FROM spell_area", SpellTablesReader::areaAura),
                groups(c));
    }

    private static SpellTables.ProcEvent procEvent(ResultSet rs) throws SQLException {
        return new SpellTables.ProcEvent(rs.getInt("entry"), rs.getInt("SchoolMask"), rs.getInt("SpellFamilyName"),
                List.of(mask(rs, "SpellFamilyMask0"), mask(rs, "SpellFamilyMask1"), mask(rs, "SpellFamilyMask2")),
                bits(rs, "procFlags"), bits(rs, "procEx"), rs.getFloat("ppmRate"), rs.getFloat("CustomChance"),
                rs.getInt("Cooldown"));
    }

    private static SpellTables.AreaAura areaAura(ResultSet rs) throws SQLException {
        return new SpellTables.AreaAura(rs.getInt("spell"), rs.getInt("area"), rs.getInt("condition_id"),
                rs.getInt("quest_start"), rs.getBoolean("quest_start_active"), rs.getInt("quest_end"),
                rs.getInt("racemask"), rs.getInt("gender"), rs.getInt("aura_spell"), rs.getBoolean("autocast"));
    }

    /** A database without these tables is normal: the server has groups of its own for it. */
    private static List<SpellTables.Grouped> groups(Connection c) {
        List<SpellTables.Grouped> out = new ArrayList<>();
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT s.Id, g.Rule, s.SpellId "
                + "FROM spell_group_spell s JOIN spell_group g ON g.Id = s.Id ORDER BY s.Id")) {
            while (rs.next()) {
                out.add(new SpellTables.Grouped(rs.getInt(1), rs.getInt(2), rs.getInt(3)));
            }
            return out;
        } catch (SQLException e) {
            log.info("no spell_group in this database, using the bundled groups: {}", e.getMessage());
            return List.of();
        }
    }
}
