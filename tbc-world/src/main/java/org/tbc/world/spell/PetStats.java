package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.net.wow8606.UpdateFields;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Pet::InitStatsForLevel and InitPetCreateSpells: what a demon or a tamed beast is worth at its level. */
public final class PetStats {
    private static final Logger log = LoggerFactory.getLogger(PetStats.class);
    /** pet_levelstats has one row per level for all beasts. */
    public static final int BEAST = 1;
    private static final int SWING_MS = 2_000;
    private static final float REACH = 1.5f;
    private static final float SPREAD = 1.5f;

    /** {@code damage} 0: a beast, whose blows follow from its level alone. */
    public record Level(int health, int mana, int armor, float damage, int... stats) {
    }

    private record Key(int entry, int level) {
    }

    private final Map<Key, Level> levels = new HashMap<>();
    private final Map<Integer, List<Integer>> spells = new HashMap<>();

    public void put(int entry, int level, Level row) {
        levels.put(new Key(entry, level), row);
    }

    public void teach(int entry, int spell) {
        spells.computeIfAbsent(entry, k -> new ArrayList<>()).add(spell);
    }

    /** What this kind of pet knows from the start. */
    List<Integer> spellsOf(int entry) {
        return spells.getOrDefault(entry, List.of());
    }

    /** Full health and mana at {@code level}. Without a row the body keeps what it had. */
    public void apply(Creature body, Pet pet, int level) {
        pet.level = level;
        body.level = level;
        body.setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        Level row = levels.get(new Key(pet.petType == Pet.HUNTER_PET ? BEAST : pet.entry, level));
        if (row == null) {
            return;
        }
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, row.health);
        body.setHealth(row.health);
        for (int i = 0; i < row.stats.length; i++) {
            body.setInt(UpdateFields.UNIT_FIELD_STAT0 + i, row.stats[i]);
        }
        // Pet::UpdateArmor adds nothing for the agility it is born with.
        body.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, row.armor);
        int attackPower = Math.max(0, 2 * row.stats[0] - 20);
        body.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, attackPower);
        float min = row.damage > 0 ? row.damage : level * 0.75f;
        body.applyCombatStats(min + attackPower / 14f, min * SPREAD + attackPower / 14f, SWING_MS, REACH);
        if (pet.petType != Pet.HUNTER_PET) {
            body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, row.mana);
            body.setPower(row.mana);
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT p.creature_entry, p.level, p.hp, p.mana, p.armor, p.str, p.agi, "
                    + "p.sta, p.inte, p.spi, (IF(t.Expansion > 0, s.BaseDamageExp1, s.BaseDamageExp0) * t.DamageVariance "
                    + "+ s.BaseMeleeAttackPower / 14 * t.MeleeBaseAttackTime / 1000) * t.DamageMultiplier AS damage "
                    + "FROM pet_levelstats p LEFT JOIN creature_template t ON t.Entry = p.creature_entry "
                    + "LEFT JOIN creature_template_classlevelstats s ON s.Class = t.UnitClass AND s.Level = p.level")) {
                while (rs.next()) {
                    int entry = rs.getInt(1);
                    put(entry, rs.getInt(2), new Level(rs.getInt(3), rs.getInt(4), rs.getInt(5),
                            entry == BEAST ? 0 : rs.getFloat("damage"),
                            rs.getInt(6), rs.getInt(7), rs.getInt(8), rs.getInt(9), rs.getInt(10)));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT entry, Spell1, Spell2, Spell3, Spell4 FROM petcreateinfo_spell")) {
                while (rs.next()) {
                    for (int i = 2; i <= 5; i++) {
                        if (rs.getInt(i) > 0) {
                            teach(rs.getInt(1), rs.getInt(i));
                        }
                    }
                }
            }
        } catch (SQLException e) {
            log.warn("pets keep the values of their template: {}", e.getMessage());
        }
    }
}
