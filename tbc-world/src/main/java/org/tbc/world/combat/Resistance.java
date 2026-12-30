package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What the magic resistance of a unit does to a spell or to a blow of a school: nothing, a part, or all of it (CMaNGOS
 * Unit.cpp).
 *
 * <p>Changes when: resistance stops spells in another way. Which spells can be resisted at all is in
 * {@code SpellResists}.
 * <p>Works with: {@code SpellResists} (asks it for spells), {@link MeleeTable} (blows of a school, such as those of a
 * fire elemental), {@code CreatureElements} (what a creature resists), {@code EnvironmentalDamage} (fire and lava).
 */
public final class Resistance {
    public static final int HOLY = 0x02;
    /** Every school but physical. */
    public static final int MAGIC = 0x7E;
    private static final int PHYSICAL = 0x01;
    private static final int SCHOOLS = 7;
    private static final int WORLD_BOSS = 3;
    private static final int BOSS_LEVELS = 3;
    private static final int LOWEST_SKILL = 100;
    private static final float SHARE_OF_SKILL = 0.75f;
    private static final float PER_SKILL_POINT = 0.4f;
    private static final float CAP = 75f;
    /** Above this a direct hit never lands in full. */
    private static final float NEVER_IN_FULL = 54f;
    /** Resisting everything is part of the hit roll; what is left are fifths. */
    private static final int PORTIONS = 5;
    private static final int ALL = 4;
    /** Per percent of resistance the chances to resist nothing, one to three portions, and everything. */
    private static final int[][] CHANCES = {
            {100, 0, 0, 0, 0}, {97, 2, 1, 0, 0}, {94, 4, 2, 0, 0}, {90, 8, 2, 0, 0}, {87, 10, 3, 0, 0},
            {84, 12, 4, 0, 0}, {82, 13, 4, 1, 0}, {79, 15, 5, 1, 0}, {76, 17, 6, 1, 0}, {73, 19, 7, 1, 0},
            {69, 23, 7, 1, 0}, {66, 25, 8, 1, 0}, {63, 27, 9, 1, 0}, {60, 29, 10, 1, 0}, {58, 30, 10, 2, 0},
            {54, 33, 11, 2, 0}, {51, 36, 11, 2, 0}, {48, 38, 12, 2, 0}, {44, 42, 12, 2, 0}, {41, 44, 13, 2, 0},
            {37, 48, 13, 2, 0}, {34, 50, 14, 2, 0}, {31, 52, 15, 2, 0}, {30, 52, 15, 2, 1}, {28, 53, 15, 3, 1},
            {25, 55, 16, 3, 1}, {24, 54, 17, 4, 1}, {23, 53, 18, 5, 1}, {22, 51, 21, 5, 1}, {21, 50, 22, 6, 1},
            {20, 49, 24, 6, 1}, {19, 47, 26, 7, 1}, {18, 46, 27, 8, 1}, {17, 44, 30, 8, 1}, {16, 43, 31, 9, 1},
            {15, 42, 32, 10, 1}, {14, 41, 33, 11, 1}, {13, 39, 36, 11, 1}, {13, 36, 38, 12, 1}, {12, 35, 39, 13, 1},
            {11, 34, 40, 14, 1}, {10, 33, 41, 15, 1}, {9, 31, 44, 15, 1}, {8, 30, 45, 16, 1}, {8, 27, 47, 17, 1},
            {7, 26, 48, 18, 1}, {6, 25, 49, 19, 1}, {6, 23, 50, 19, 2}, {5, 22, 51, 20, 2}, {3, 22, 53, 20, 2},
            {2, 21, 54, 21, 2}, {2, 20, 53, 22, 3}, {2, 20, 51, 22, 5}, {2, 19, 50, 23, 6}, {1, 19, 49, 25, 6},
            {1, 18, 48, 26, 7}, {1, 17, 47, 27, 8}, {1, 16, 45, 30, 8}, {1, 15, 44, 31, 9}, {1, 15, 41, 33, 10},
            {1, 14, 40, 34, 11}, {1, 13, 39, 35, 12}, {1, 12, 38, 36, 13}, {1, 11, 36, 39, 13}, {1, 11, 33, 41, 14},
            {1, 10, 32, 42, 15}, {1, 9, 31, 43, 16}, {1, 8, 30, 44, 17}, {1, 8, 27, 46, 18}, {1, 7, 26, 47, 19},
            {1, 6, 24, 49, 20}, {1, 6, 22, 50, 21}, {1, 5, 21, 51, 22}, {1, 5, 18, 53, 23}, {1, 4, 17, 54, 24},
            {1, 3, 16, 55, 25}
    };

    private Resistance() {
    }

    /** Unit::GetLevelForTarget: a world boss is three levels above whoever it meets. */
    public static int level(Unit unit, Unit against) {
        return unit instanceof Creature c && c.rank == WORLD_BOSS && !c.playerControlled() && against != null
                ? against.level + BOSS_LEVELS : unit.level;
    }

    /**
     * Unit::CalculateEffectiveMagicResistancePercent: 0 to 75, or below 0 for a victim that is vulnerable.
     * {@code whole}: the spell lands or fails as one, and then the level of the victim does not count.
     */
    public static float percent(Unit attacker, Unit victim, int schoolMask, boolean whole) {
        if ((schoolMask & MAGIC) == 0 || (schoolMask & PHYSICAL) != 0) {
            return 0f;
        }
        int resistance = lowest(attacker, victim, schoolMask);
        int against = skill(attacker == null ? victim : attacker, victim);
        if (resistance < 0) {
            return resistance * 100f / skill(victim, attacker);
        }
        float percent = resistance * 100f / against * SHARE_OF_SKILL;
        if (!whole && victim instanceof Creature && !victim.playerControlled()) {
            percent += PER_SKILL_POINT * Math.max(level(victim, attacker) * 5 - against, 0);
        }
        return Math.min(percent, CAP);
    }

    private static int skill(Unit unit, Unit against) {
        return Math.max(level(unit, against) * 5, LOWEST_SKILL);
    }

    /** A spell of two schools meets the lower resistance. Holy never counts. */
    private static int lowest(Unit attacker, Unit victim, int schoolMask) {
        int lowest = 0;
        for (int school = 2; school < SCHOOLS; school++) {
            if ((schoolMask & 1 << school) == 0) {
                continue;
            }
            int amount = victim.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + school);
            // Spell penetration is a negative number on the attacker, and cannot make anybody vulnerable.
            Player holder = attacker == null ? null : attacker.holder();
            int ignored = holder == null ? 0 : holder.getInt(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE);
            int left = Math.max(amount + ignored, Math.min(amount, 0));
            if (lowest == 0 || left < lowest) {
                lowest = left;
            }
        }
        return lowest;
    }

    /** The chance in percent that a player or pet does nothing at all with a spell that can also land in part. */
    public static float allChance(float percent) {
        return percent <= 0f ? 0f : chance(percent, ALL);
    }

    /** What {@code victim} resists of {@code damage}; below 0 the damage grows. {@code roll} is 0 to 1. */
    public static int resisted(float percent, int damage, double roll, boolean direct) {
        if (percent <= 0f) {
            return (int) (damage * percent / 100f);
        }
        int portions = 0;
        double upTo = chance(percent, 0);
        while (portions < ALL && roll * 100 >= upTo) {
            upTo += chance(percent, ++portions);
        }
        if (portions == 0 && percent > NEVER_IN_FULL && direct) {
            portions = 1;
        }
        return damage * portions / PORTIONS;
    }

    private static float chance(float percent, int portions) {
        int row = Math.min((int) percent, CHANCES.length - 1);
        int next = Math.min(row + 1, CHANCES.length - 1);
        float from = CHANCES[row][portions];
        return from + (CHANCES[next][portions] - from) * (percent - row);
    }
}
