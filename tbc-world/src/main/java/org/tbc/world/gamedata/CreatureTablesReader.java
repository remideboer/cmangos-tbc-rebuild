package org.tbc.world.gamedata;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.stream.Collectors;

import static org.tbc.world.gamedata.GameTable.bits;
import static org.tbc.world.gamedata.GameTable.rows;

/**
 * Reads the tables about creatures and pets for the spell rules.
 *
 * <p>Changes when: one of these tables changes, or {@link CreatureTables} gets something new.
 * <p>Works with: {@link CreatureTables} (what it makes), {@link GameTable} (runs the queries).
 */
public final class CreatureTablesReader {
    /** A weapon does one point of damage per second for every fourteen points of attack power. */
    private static final String DAMAGE = "(CASE WHEN t.Expansion > 0 THEN s.BaseDamageExp1 ELSE s.BaseDamageExp0 END * t.DamageVariance "
            + "+ s.BaseMeleeAttackPower / 14 * t.MeleeBaseAttackTime / 1000) * t.DamageMultiplier AS damage ";
    private static final int PET_SPELLS = 4;
    private static final int TOTEM_SPELLS = 10;

    private CreatureTablesReader() {
    }

    /** {@code guardians} are the creatures that a spell can call: only for them every level is worked out. */
    public static CreatureTables read(Connection c, Collection<Integer> guardians) {
        return new CreatureTables(
                rows(c, "kinds of creatures", "SELECT Entry, MinLevel, MaxLevel, UnitClass, Expansion, "
                        + "MeleeBaseAttackTime, HealthMultiplier, PowerMultiplier, ArmorMultiplier, DamageMultiplier, "
                        + "DamageVariance, MinRangedDmg, MaxRangedDmg, MechanicImmuneMask, SchoolImmuneMask, "
                        + "PetSpellDataId FROM creature_template", CreatureTablesReader::kind),
                rows(c, "health and damage of creatures by level", "SELECT Class, Level, BaseHealthExp0, "
                        + "BaseHealthExp1, BaseMana, BaseArmor, BaseDamageExp0, BaseDamageExp1, BaseMeleeAttackPower "
                        + "FROM creature_template_classlevelstats",
                        rs -> new CreatureTables.ClassLevel(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt(4),
                                rs.getInt(5), rs.getInt(6), rs.getFloat(7), rs.getFloat(8), rs.getInt(9))),
                rows(c, "levels of pets", "SELECT p.creature_entry, p.level, p.hp, p.mana, p.armor, p.str, p.agi, p.sta, "
                        + "p.inte, p.spi, " + DAMAGE + "FROM pet_levelstats p "
                        + "LEFT JOIN creature_template t ON t.Entry = p.creature_entry "
                        + "LEFT JOIN creature_template_classlevelstats s ON s.Class = t.UnitClass AND s.Level = p.level",
                        rs -> new CreatureTables.PetLevel(rs.getInt(1), rs.getInt(2), 0, rs.getInt(3), rs.getInt(4),
                                rs.getInt(5), rs.getFloat("damage"), List.of(rs.getInt(6), rs.getInt(7), rs.getInt(8),
                                rs.getInt(9), rs.getInt(10)))),
                guardians(c, guardians),
                spells(c, "spells of pets", "petcreateinfo_spell", "", PET_SPELLS),
                spells(c, "spells of totems", "creature_template_spells", " WHERE setId = 0", TOTEM_SPELLS),
                rows(c, "spells under Mind Control", "SELECT t.Entry, l.SpellId FROM creature_template t "
                        + "JOIN creature_spell_list l ON l.Id = t.CharmedSpellList WHERE t.CharmedSpellList <> 0 "
                        + "ORDER BY t.Entry, l.Position",
                        rs -> new CreatureTables.Knows(rs.getInt(1), rs.getInt(2))),
                rows(c, "models by race", "SELECT modelid, racemask, modelid_racial FROM creature_model_race "
                        + "WHERE modelid_racial <> 0",
                        rs -> new CreatureTables.RacialModel(rs.getInt(1), rs.getInt(2), rs.getInt(3))),
                rows(c, "food for pets", "SELECT entry, FoodType, ItemLevel FROM item_template WHERE FoodType > 0",
                        rs -> new CreatureTables.Food(rs.getInt(1), rs.getInt(2), rs.getInt(3))),
                rows(c, "maps without mounts", "SELECT map FROM instance_template WHERE mountAllowed = 0",
                        rs -> rs.getInt(1)));
    }

    private static CreatureTables.Kind kind(ResultSet rs) throws SQLException {
        return new CreatureTables.Kind(rs.getInt("Entry"), rs.getInt("MinLevel"), rs.getInt("MaxLevel"),
                rs.getInt("UnitClass"), rs.getInt("Expansion"), rs.getInt("MeleeBaseAttackTime"),
                rs.getFloat("HealthMultiplier"), rs.getFloat("PowerMultiplier"), rs.getFloat("ArmorMultiplier"),
                rs.getFloat("DamageMultiplier"), rs.getFloat("DamageVariance"), rs.getFloat("MinRangedDmg"),
                rs.getFloat("MaxRangedDmg"), bits(rs, "MechanicImmuneMask"), bits(rs, "SchoolImmuneMask"),
                rs.getInt("PetSpellDataId"));
    }

    private static List<CreatureTables.PetLevel> guardians(Connection c, Collection<Integer> entries) {
        if (entries.isEmpty()) {
            return List.of();
        }
        String called = entries.stream().map(String::valueOf).collect(Collectors.joining(", "));
        return rows(c, "levels of creatures that a spell calls", "SELECT t.Entry, s.Level, t.MeleeBaseAttackTime, "
                + "CASE WHEN t.Expansion > 0 THEN s.BaseHealthExp1 ELSE s.BaseHealthExp0 END * t.HealthMultiplier AS health, "
                + "s.BaseMana * t.PowerMultiplier AS mana, s.BaseArmor * t.ArmorMultiplier AS armor, " + DAMAGE
                + "FROM creature_template t JOIN creature_template_classlevelstats s ON s.Class = t.UnitClass "
                + "AND s.Level BETWEEN t.MinLevel AND t.MaxLevel WHERE t.Entry IN (" + called + ")",
                rs -> new CreatureTables.PetLevel(rs.getInt(1), rs.getInt(2), rs.getInt(3), rs.getInt("health"),
                        rs.getInt("mana"), rs.getInt("armor"), rs.getFloat("damage"), List.of()));
    }

    /** The numbered spell columns of one table, without the empty places. */
    private static List<CreatureTables.Knows> spells(Connection c, String what, String table, String where, int places) {
        List<CreatureTables.Knows> out = new ArrayList<>();
        rows(c, what, "SELECT * FROM " + table + where, rs -> {
            for (int i = 1; i <= places; i++) {
                int spell = rs.getInt("spell" + i);
                if (spell > 0) {
                    out.add(new CreatureTables.Knows(rs.getInt("entry"), spell));
                }
            }
            return null;
        });
        return out;
    }
}
