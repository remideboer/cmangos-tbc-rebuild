package org.tbc.world.gamedata;

import java.util.List;

/**
 * What the spell rules want to know about creatures, pets, food for pets and the maps where nobody rides.
 *
 * <p>Changes when: a rule needs another list, or something more of a row.
 * <p>Works with: {@link CreatureTablesReader} (fills it).
 */
public record CreatureTables(List<Kind> kinds, List<ClassLevel> classLevels, List<PetLevel> petLevels,
                             List<PetLevel> guardianLevels, List<Knows> petSpells, List<Knows> totemSpells,
                             List<Knows> charmedSpells, List<RacialModel> racialModels, List<Food> food,
                             List<Integer> mapsOnFoot) {
    CreatureTables withFood(List<Food> other) {
        return new CreatureTables(kinds, classLevels, petLevels, guardianLevels, petSpells, totemSpells, charmedSpells,
                racialModels, other, mapsOnFoot);
    }

    /** {@code outland} is the expansion: it has a column of its own for health and damage. */
    public record Kind(int entry, int minLevel, int maxLevel, int unitClass, int expansion, int attackMs, float health,
                       float power, float armor, float damage, float variance, float minShot, float maxShot,
                       int immuneMechanics, int immuneSchools, int petSpellData) {
    }

    /** What a creature of this class and level has before the factors of its kind. */
    public record ClassLevel(int unitClass, int level, int health, int outlandHealth, int mana, int armor,
                             float damage, float outlandDamage, int attackPower) {
    }

    /** {@code stats} is strength, agility, stamina, intellect and spirit; empty where the game data has none. */
    public record PetLevel(int entry, int level, int attackMs, int health, int mana, int armor, float damage,
                           List<Integer> stats) {
    }

    public record Knows(int entry, int spell) {
    }

    /** The same shape or totem looks different for another race. */
    public record RacialModel(int model, int races, int own) {
    }

    public record Food(int item, int type, int level) {
    }
}
