package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.gamedata.CreatureTables;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.UpdateFields;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.TreeMap;

/**
 * Pet::InitStatsForLevel and InitPetCreateSpells: what a demon or a tamed beast is worth at its level.
 *
 * <p>Changes when: a pet has other stats or first spells at its level.
 * <p>Works with: {@link SpellRules} (holds it), {@link Pet} (what it fills), {@link PetScaling} (adds the share of the
 * owner), {@link DbcFile} (which spells belong to a kind of pet).
 */
public final class PetStats {
    private static final Logger log = LoggerFactory.getLogger(PetStats.class);
    /** pet_levelstats has one row per level for all beasts. */
    public static final int BEAST = 1;
    private static final int SPELL_SLOTS = 4;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int SWING_MS = 2_000;
    private static final float REACH = 1.5f;
    private static final float SPREAD = 1.5f;

    /** {@code damage} 0: a beast, whose blows follow from its level alone. */
    public record Level(int health, int mana, int armor, float damage, int... stats) {
    }

    private record Key(int entry, int level) {
    }

    private final Map<Key, Level> levels = new HashMap<>();
    /** Creature::SelectLevel: a guardian takes the values of its template for a level within its own bounds. */
    private final Map<Integer, NavigableMap<Integer, Level>> guardians = new HashMap<>();
    private final Map<Integer, Integer> swings = new HashMap<>();
    private final Map<Integer, List<Integer>> spells = new HashMap<>();
    private final Map<Integer, Integer> dataOf = new HashMap<>();
    private final Map<Integer, List<Integer>> ofData = new HashMap<>();

    public void put(int entry, int level, Level row) {
        levels.put(new Key(entry, level), row);
    }

    public void putGuardian(int entry, int level, Level row) {
        guardians.computeIfAbsent(entry, k -> new TreeMap<>()).put(level, row);
    }

    /** creature_template.MeleeBaseAttackTime. */
    public void putSwing(int entry, int ms) {
        swings.put(entry, ms);
    }

    private Map.Entry<Integer, Level> guardian(int entry, int level) {
        NavigableMap<Integer, Level> rows = guardians.getOrDefault(entry, Collections.emptyNavigableMap());
        var row = rows.floorEntry(level);
        return row != null || rows.isEmpty() ? row : rows.firstEntry();
    }

    public void teach(int entry, int spell) {
        spells.computeIfAbsent(entry, k -> new ArrayList<>()).add(spell);
    }

    /** creature_template.PetSpellDataId. */
    public void bind(int entry, int spellData) {
        dataOf.put(entry, spellData);
    }

    /** What this kind of pet knows from the start: its row of CreatureSpellData.dbc goes before petcreateinfo_spell. */
    List<Integer> spellsOf(int entry) {
        List<Integer> own = ofData.get(dataOf.getOrDefault(entry, 0));
        return own != null ? own : spells.getOrDefault(entry, List.of());
    }

    /** Without the file a tamed beast only bites and claws with plain blows. */
    public void load(Path dataDir) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve("CreatureSpellData.dbc");
        if (file == null || !Files.isRegularFile(file)) {
            log.warn("CreatureSpellData.dbc not found: tamed beasts know no spells");
            return;
        }
        try {
            for (int[] row : DbcFile.load(file).records) {
                ofData.put(row[0], Arrays.stream(row, 1, 1 + SPELL_SLOTS).filter(spell -> spell > 0).boxed().toList());
            }
        } catch (Exception e) {
            log.warn("CreatureSpellData.dbc not loaded: {}", e.getMessage());
        }
    }

    /** Full health and mana at {@code level}. Without a row the body keeps what it had. */
    public void apply(SpellEngine e, Creature body, Pet pet, int level) {
        e.rules.petPassives.takeOff(e, pet, body);
        pet.level = level;
        body.level = level;
        body.setInt(UpdateFields.UNIT_FIELD_LEVEL, level);
        Level row = levels.get(new Key(pet.petType == Pet.HUNTER_PET ? BEAST : pet.entry, level));
        if (pet.petType == Pet.GUARDIAN_PET || row == null) {
            var own = guardian(pet.entry, level);
            row = own == null ? null : own.getValue();
            if (own != null && pet.petType == Pet.GUARDIAN_PET) {
                pet.level = own.getKey();
                body.level = own.getKey();
                body.setInt(UpdateFields.UNIT_FIELD_LEVEL, own.getKey());
            }
        }
        if (row == null) {
            return;
        }
        PetScaling.clear(pet, body);
        pet.born = new int[] {row.stats[STAMINA], row.stats[INTELLECT]};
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
        body.applyCombatStats(min + attackPower / 14f, min * SPREAD + attackPower / 14f,
                swings.getOrDefault(pet.entry, SWING_MS), REACH);
        if (pet.petType != Pet.HUNTER_PET) {
            body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, row.mana);
            body.setPower(row.mana);
        }
    }

    void load(CreatureTables creatures) {
        for (CreatureTables.PetLevel p : creatures.petLevels()) {
            put(p.entry(), p.level(), new Level(p.health(), p.mana(), p.armor(), p.entry() == BEAST ? 0 : p.damage(),
                    p.stats().stream().mapToInt(Integer::intValue).toArray()));
        }
        for (CreatureTables.PetLevel g : creatures.guardianLevels()) {
            putGuardian(g.entry(), g.level(), new Level(g.health(), g.mana(), g.armor(), g.damage(), 0, 0, 0, 0, 0));
            putSwing(g.entry(), g.attackMs());
        }
        creatures.petSpells().forEach(k -> teach(k.entry(), k.spell()));
        creatures.kinds().stream().filter(k -> k.petSpellData() != 0).forEach(k -> bind(k.entry(), k.petSpellData()));
    }
}
