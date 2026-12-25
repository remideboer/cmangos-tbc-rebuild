package org.tbc.world.entity;

import java.util.ArrayList;
import java.util.List;

/**
 * What the "Equip:" lines of worn items and their enchants add up to. The same line on two items counts twice, which is
 * why these are sums and not auras on the character. Rebuilt from scratch at every gear change.
 */
public final class GearPower {
    public static final int RATINGS = 24;
    private static final int SCHOOLS = 7;
    private static final int STATS = 5;
    private static final int NORMAL = 1;

    /** [school mask, amount] per line. */
    private final List<int[]> spellDamage = new ArrayList<>();
    /** [shapeshift mask, amount]: attack power in cat, bear and moonkin form only. */
    private final List<int[]> formAttackPower = new ArrayList<>();
    /** Every spell of an "Equip:" line, an enchant, a gem or a set, once for each time it is worn. */
    public final List<Integer> spells = new ArrayList<>();
    private int attackPower;
    private int physical;
    public int rangedAttackPower;
    public int healing;
    /** Mana per 5 seconds. */
    public int mp5;
    /** Health per 5 seconds, also in combat. */
    public int hp5;
    public int block;
    /** Percent; of two quivers only the best counts. */
    public int ammoHaste;
    /** Negative: the target counts with that much less. */
    public int targetArmor;
    public int targetResistance;
    public final int[] stats = new int[STATS];
    /** Index 0 is armor. */
    public final int[] resistances = new int[SCHOOLS];
    public final int[] ratings = new int[RATINGS];

    /** Flat damage of scopes and other enchants: main hand, offhand, ranged. */
    private final int[] weaponDamage = new int[3];

    public void addWeaponDamage(int equipmentSlot, int amount) {
        if (equipmentSlot >= Player.EQUIPMENT_SLOT_MAINHAND && equipmentSlot <= Player.EQUIPMENT_SLOT_RANGED) {
            weaponDamage[equipmentSlot - Player.EQUIPMENT_SLOT_MAINHAND] += amount;
        }
    }

    public int weaponDamage(int equipmentSlot) {
        return physical + weaponDamage[equipmentSlot - Player.EQUIPMENT_SLOT_MAINHAND];
    }

    /** The physical school is damage of every weapon, the other schools are spell damage. */
    public void addDamage(int schoolMask, int amount) {
        if ((schoolMask & NORMAL) != 0) {
            physical += amount;
        }
        spellDamage.add(new int[] {schoolMask & ~NORMAL, amount});
    }

    public int physical() {
        return physical;
    }

    /** {@code forms} 0 counts in every form. */
    public void addAttackPower(int forms, int amount) {
        if (forms == 0) {
            attackPower += amount;
        } else {
            formAttackPower.add(new int[] {forms, amount});
        }
    }

    /** A line for several schools counts once for a spell of two of them. */
    public int spellDamage(int schoolMask) {
        return spellDamage.stream().filter(d -> (d[0] & schoolMask) != 0).mapToInt(d -> d[1]).sum();
    }

    public int attackPower(int form) {
        int mask = form <= 0 ? 0 : 1 << (form - 1);
        return attackPower + formAttackPower.stream().filter(a -> (a[0] & mask) != 0).mapToInt(a -> a[1]).sum();
    }
}
