package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.training.FreeEquipment;

import java.util.concurrent.ThreadLocalRandom;
import java.util.function.DoubleSupplier;
import java.util.function.IntBinaryOperator;

/**
 * How one blow lands: one roll decides between miss, dodge, parry, block, glancing, crit, crushing and a normal hit,
 * and then the damage follows. spec/05-domain/combat-and-threat.md
 *
 * <p>Changes when: the chances or the damage of a blow change.
 * <p>Works with: {@link Avoidance} (who can dodge, parry or block now), {@link Armor} and {@link Resistance} (what is
 * taken off), {@link CritRules} and {@link Versus} (what this victim changes), {@link Combat} (asks for the roll).
 */
public final class MeleeTable {
    public enum Outcome { HIT, MISS, DODGE, PARRY, BLOCK, GLANCE, CRIT, CRUSH, EVADE, IMMUNE }

    /** {@code resisted} is below 0 for a vulnerable victim; {@code school} is a mask. */
    public record Result(Outcome outcome, int damage, int threat, int blocked, int absorbed, int resisted, int school) {
        public Result(Outcome outcome, int damage, int threat) {
            this(outcome, damage, threat, 0, 0, 0, SCHOOL_MASK_NORMAL);
        }

        public Result(Outcome outcome, int damage, int threat, int blocked) {
            this(outcome, damage, threat, blocked, 0, 0, SCHOOL_MASK_NORMAL);
        }

        /** What is left once the shields of the victim took their part. */
        public Result after(int dealt, int taken) {
            return after(dealt, taken, resisted, school);
        }

        /** What is left once the resistance and the shields of the victim took their part. */
        public Result after(int dealt, int taken, int notFelt, int schoolMask) {
            return new Result(outcome, dealt, dealt, blocked, taken, notFelt, schoolMask);
        }

        /** It touched the victim, even when a shield took all of it. */
        public boolean struck() {
            return damage > 0 || absorbed > 0;
        }
    }

    private static final int SCHOOL_MASK_NORMAL = 1;
    public static final MeleeTable DEFAULT = new MeleeTable();

    private final DoubleSupplier unitRoll;
    private final IntBinaryOperator damageRoll;

    public MeleeTable() {
        this(() -> ThreadLocalRandom.current().nextDouble(),
                (min, max) -> min >= max ? min : ThreadLocalRandom.current().nextInt(min, max + 1));
    }

    public MeleeTable(DoubleSupplier unitRoll, IntBinaryOperator damageRoll) {
        this.unitRoll = unitRoll;
        this.damageRoll = damageRoll;
    }

    /** Unit::GetMeleeDamageSchoolMask: the blows of some creatures are fire or frost. */
    static int school(Unit attacker) {
        return attacker instanceof Creature c ? c.swingSchool : SCHOOL_MASK_NORMAL;
    }

    /** What {@code victim} resists of a blow that is not physical. */
    int resisted(Unit attacker, Unit victim, int damage) {
        float percent = Resistance.percent(attacker, victim, school(attacker), false);
        return percent == 0f ? 0 : Resistance.resisted(percent, damage, 1 - unitRoll.getAsDouble(), true);
    }

    public static MeleeTable alwaysHit() {
        return new MeleeTable(() -> 0.99d, (min, max) -> min);
    }

    public static Result roll(Unit attacker, Unit victim, int weaponMin, int weaponMax) {
        return DEFAULT.rollOne(attacker, victim, weaponMin, weaponMax);
    }

    public Result rollOne(Unit attacker, Unit victim, int weaponMin, int weaponMax) {
        return rollOne(attacker, victim, weaponMin, weaponMax, false);
    }

    public Result rollOne(Unit attacker, Unit victim, int weaponMin, int weaponMax, boolean offhand) {
        if (victim instanceof Creature creature && (creature.evading || creature.evadeTimerMs > 0)) {
            return new Result(Outcome.EVADE, 0, 0);
        }
        if (victim.immunities.isImmuneToDamage(school(attacker))) {
            return new Result(Outcome.IMMUNE, 0, 0);
        }
        double r = unitRoll.getAsDouble();
        double acc = missChance(attacker, victim, offhand)
                + Resistance.allChance(Resistance.percent(attacker, victim, school(attacker), false)) / 100;
        if (r < acc) {
            return miss();
        }
        if (victim instanceof Player && !victim.posture.isStanding()
                && !FreeEquipment.untrained(attacker.holder(), offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK)) {
            return crit(attacker, victim, weaponDamage(attacker, victim, weaponMin, weaponMax, offhand));
        }
        acc += Avoidance.dodges(attacker, victim) ? dodgeChance(attacker, victim, offhand) : 0;
        if (r < acc) {
            return new Result(Outcome.DODGE, 0, 0);
        }
        acc += Avoidance.parries(attacker, victim) ? parryChance(attacker, victim, offhand) : 0;
        if (r < acc) {
            return new Result(Outcome.PARRY, 0, 0);
        }
        // Fire and frost go through a shield.
        acc += school(attacker) == SCHOOL_MASK_NORMAL && Avoidance.blocks(attacker, victim) ? blockChance(attacker, victim) : 0;
        if (r < acc) {
            int raw = weaponDamage(attacker, victim, weaponMin, weaponMax, offhand);
            int shield = shieldBlock(victim);
            int dmg = raw - shield;
            if (dmg < 0) {
                dmg = 0;
            }
            return new Result(Outcome.BLOCK, dmg, dmg, raw - dmg);
        }
        acc += glanceChance(attacker, victim);
        if (r < acc) {
            int raw = weaponDamage(attacker, victim, weaponMin, weaponMax, offhand);
            int dmg = glanceDamage(raw, attacker, victim);
            return new Result(Outcome.GLANCE, dmg, dmg);
        }
        double crit = critChance(attacker, victim, offhand);
        acc += crit;
        if (r < acc) {
            return crit(attacker, victim, weaponDamage(attacker, victim, weaponMin, weaponMax, offhand));
        }
        acc += crushChance(attacker, victim);
        if (r < acc) {
            int crush = weaponDamage(attacker, victim, weaponMin, weaponMax, offhand) * 3 / 2;
            return new Result(Outcome.CRUSH, crush, crush);
        }
        int dmg = weaponDamage(attacker, victim, weaponMin, weaponMax, offhand);
        return new Result(Outcome.HIT, dmg, dmg);
    }

    /** GetShieldBlockValue. */
    public static int shieldBlock(Unit victim) {
        Player holder = victim.holder();
        return holder != null ? holder.getInt(UpdateFields.PLAYER_SHIELD_BLOCK)
                : victim.level / 2 + victim.getInt(UpdateFields.UNIT_FIELD_STAT0) / 20;
    }

    private static Result crit(Unit attacker, Unit victim, int normal) {
        int damage = CritRules.damage(attacker, victim, normal, 2f, CritRules.Blow.MELEE, 1);
        return new Result(Outcome.CRIT, damage, damage);
    }

    /** Unit::CalculateMeleeDamage: armor comes off before the outcome doubles, glances or blocks. */
    private int weaponDamage(Unit attacker, Unit victim, int weaponMin, int weaponMax, boolean offhand) {
        return Armor.reduce(attacker, victim, Versus.swing(attacker, victim, offhand,
                damageRoll.applyAsInt(weaponMin, weaponMax)), school(attacker));
    }

    private static Result miss() {
        return new Result(Outcome.MISS, 0, 0);
    }

    /** Base 5%. Dual-wield white +19 unless a next-melee swing is queued. Vs NPC, defense − skill: ≤10 at 0.1 each; above that leftover at 0.2+0.4. */
    static double missChance(Unit attacker, Unit victim) {
        return missChance(attacker, victim, false);
    }

    /** CMaNGOS CalculateEffectiveMissChance — subtract GetHitChance(attType). */
    public static double missChance(Unit attacker, Unit victim, boolean offhand) {
        Player holder = attacker.holder();
        boolean dualWield = holder != null && holder.hasOffhandWeapon() && !holder.nextSwing.hasNextMeleeSwingQueued();
        return missChance(attacker, victim, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, dualWield);
    }

    /** An ability never takes the dual-wield penalty. */
    static double abilityMissChance(Unit attacker, Unit victim, boolean offhand) {
        return missChance(attacker, victim, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK, false);
    }

    static double shotMissChance(Unit attacker, Unit victim) {
        return missChance(attacker, victim, Unit.RANGED_ATTACK, false);
    }

    private static double missChance(Unit attacker, Unit victim, int hand, boolean dualWield) {
        double pct = 5.0;
        if (victim instanceof Creature creature && creature.totem) {
            return 0;
        }
        if (dualWield) {
            pct += 19.0;
        }
        int difference = defenseSkill(victim, attacker) - weaponSkill(attacker, victim, hand);
        if (wild(victim)) {
            if (difference > 10) {
                pct += 1.0;
                int leftover = difference - 10;
                pct += leftover * 0.2;
                pct += leftover * 0.4;
            } else if (difference > 0) {
                pct += difference * 0.1;
            } else {
                pct += difference * 0.04;
            }
        } else {
            pct += difference * 0.04;
        }
        // chance -= GetHitChance(attType); Unit.cpp CalculateEffectiveMissChance.
        pct -= attacker.weaponHitChance(hand);
        if (attacker instanceof Player player && hand != Unit.RANGED_ATTACK) {
            pct += org.tbc.world.classless.WeaponPenaltyPolicy.missAddPercent(player, hand == Unit.OFF_ATTACK);
        }
        if (pct < 0) {
            pct = 0;
        }
        if (pct > 100) {
            pct = 100;
        }
        return pct / 100.0;
    }

    /** A creature that no player controls: only these gain extra from being of a higher level, deal crushing blows and take glancing ones. */
    private static boolean wild(Unit victim) {
        return victim instanceof Creature c && !c.playerControlledPet && !c.playerControlled();
    }

    /** CREATURE_EXTRA_FLAG_NO_PARRY and NO_BLOCK. */
    private static int denied(int playerField) {
        return switch (playerField) {
            case UpdateFields.PLAYER_PARRY_PERCENTAGE -> 0x04;
            case UpdateFields.PLAYER_BLOCK_PERCENTAGE -> 0x10;
            default -> 0;
        };
    }

    static double dodgeChance(Unit attacker, Unit victim, boolean offhand) {
        double chance = skillAvoid(attacker, victim, UpdateFields.PLAYER_DODGE_PERCENTAGE, 0.1, 0.1, offhand);
        chance += attacker.chances.combatResultChanceBonus(Unit.VICTIMSTATE_DODGE) / 100.0;
        chance += attacker.chances.enemyDodgeBonus() / 100.0;
        return minusExpertise(chance, attacker, offhand);
    }

    static double parryChance(Unit attacker, Unit victim, boolean offhand) {
        double chance = skillAvoid(attacker, victim, UpdateFields.PLAYER_PARRY_PERCENTAGE, 0.1, 0.6, offhand);
        chance += attacker.chances.combatResultChanceBonus(Unit.VICTIMSTATE_PARRY) / 100.0;
        return minusExpertise(chance, attacker, offhand);
    }

    static double blockChance(Unit attacker, Unit victim) {
        double chance = skillAvoid(attacker, victim, UpdateFields.PLAYER_BLOCK_PERCENTAGE, 0.0, 0.0, false);
        chance += attacker.chances.combatResultChanceBonus(Unit.VICTIMSTATE_BLOCKS) / 100.0;
        if (chance < 0) {
            return 0;
        }
        if (chance > 1) {
            return 1;
        }
        return chance;
    }

    /** PLAYER_EXPERTISE / 4 percent; offhand uses PLAYER_OFFHAND_EXPERTISE. spec/03-protocol/update-fields.yaml */
    static double minusExpertise(double chance, Unit attacker, boolean offhand) {
        Player p = attacker.holder();
        if (p == null) {
            return chance;
        }
        int field = offhand ? UpdateFields.PLAYER_OFFHAND_EXPERTISE : UpdateFields.PLAYER_EXPERTISE;
        chance -= p.getInt(field) * 0.25 / 100.0;
        if (chance < 0) {
            return 0;
        }
        return chance;
    }

    /** Base then (defense − skill) × factor. NPC positive difference: dodge 0.1; parry 0.1 or 0.6 if > 10. */
    static double skillAvoid(Unit attacker, Unit victim, int playerField, double npcPos, double npcHigh, boolean offhand) {
        if (victim instanceof Creature c && (c.totem || (c.extraFlags & denied(playerField)) != 0)) {
            return 0;
        }
        Player holder = victim.holder();
        double pct = holder == null ? 5.0 : holder.getFloat(playerField) - holder.defenseShown;
        if (holder != null && pct <= 0 && playerField != UpdateFields.PLAYER_DODGE_PERCENTAGE) {
            // Nobody parries or blocks without the skill or the shield.
            return 0;
        }
        pct += victim == holder ? 0 : switch (playerField) {
                    case UpdateFields.PLAYER_DODGE_PERCENTAGE -> victim.chances.dodgeBonus();
                    case UpdateFields.PLAYER_PARRY_PERCENTAGE -> victim.chances.parryBonus();
                    default -> victim.chances.blockBonus();
                };
        if (pct < 0.005) {
            return 0;
        }
        int difference = defenseSkill(victim, attacker) - weaponSkill(attacker, victim, offhand);
        double factor = 0.04;
        if (wild(victim) && difference > 0) {
            factor = difference > 10 ? npcHigh : npcPos;
        }
        pct += difference * factor;
        if (pct < 0) {
            pct = 0;
        }
        if (pct > 100) {
            pct = 100;
        }
        return pct / 100.0;
    }

    static double critChance(Unit attacker, Unit victim, boolean offhand) {
        Player holder = attacker.holder();
        if (FreeEquipment.untrained(holder, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK)) {
            return 0;
        }
        double pct = holder == null ? 5.0 : holder.getFloat(offhand
                ? UpdateFields.PLAYER_OFFHAND_CRIT_PERCENTAGE
                : UpdateFields.PLAYER_CRIT_PERCENTAGE);
        if (attacker != holder) {
            pct += attacker.chances.critChanceBonus() * FreeEquipment.crit(holder);
        }
        // Vs NPC: GetSkillMaxForLevel (weapon skill does not raise crit). Vs player: weapon skill (PvP max).
        int skill = victim instanceof Creature
                ? attacker.level * 5
                : weaponSkill(attacker, victim, offhand);
        int defense = defenseSkill(victim, attacker);
        if (victim instanceof Creature) {
            pct += 0.2 * (skill - defense);
        } else {
            pct += 0.04 * (skill - defense);
        }
        pct += CritRules.chance(victim, CritRules.Blow.MELEE, 1);
        if (pct < 0) {
            pct = 0;
        }
        if (pct > 100) {
            pct = 100;
        }
        return pct / 100.0;
    }

    /** Player, companion or pet vs NPC level > 10: 10 + (defense − skill), or wand-user below 30: level + (defense − skill). */
    static double glanceChance(Unit attacker, Unit victim) {
        if (wild(attacker) || !wild(victim) || victim.level <= 10) {
            return 0;
        }
        int skill = glancingSkill(attacker, victim);
        int defense = defenseSkill(victim, attacker);
        double pct = wandUser(attacker) && attacker.level < 30
                ? attacker.level + (defense - skill)
                : 10.0 + (defense - skill);
        if (pct < 0) {
            pct = 0;
        }
        if (pct > 100) {
            pct = 100;
        }
        return pct / 100.0;
    }

    /** Glance: roll multiplier between lowEnd and highEnd. Casters 0.9/0.6; others 1.2/1.3. */
    int glanceDamage(int raw, Unit attacker, Unit victim) {
        int difference = defenseSkill(victim, attacker) - glancingSkill(attacker, victim);
        if (difference < 0) {
            return raw;
        }
        boolean caster = wandUser(attacker);
        float baseHighEnd = caster ? 0.9f : 1.2f;
        float baseLowEnd = caster ? 0.6f : 1.3f;
        float maxLowEnd = caster ? 0.6f : 0.91f;
        float highEnd = Math.min(Math.max(baseHighEnd - 0.03f * difference, 0.20f), 0.99f);
        float lowEnd = Math.min(Math.max(baseLowEnd - 0.05f * difference, 0.01f), Math.min(maxLowEnd, highEnd));
        int lo = (int) (lowEnd * 100);
        int hi = (int) (highEnd * 100);
        int hundredths = damageRoll.applyAsInt(lo, hi);
        return raw * hundredths / 100;
    }

    static double crushChance(Unit attacker, Unit victim) {
        if (!wild(attacker) || wild(victim)) {
            return 0;
        }
        // Defense above the maximum of the level does not help against a crushing blow.
        int deficit = weaponSkill(attacker, victim, false) - Math.min(defenseSkill(victim, attacker), victim.level * 5);
        if (deficit < 15) {
            return 0;
        }
        return (2.0 * deficit - 15) / 100.0;
    }

    boolean dazes(Creature attacker, Unit victim) {
        return unitRoll.getAsDouble() < dazeChance(attacker, victim);
    }

    /** Unit::CalculateEffectiveDazeChance: 20% from level 30, less below it, 0.16% for each point of skill, at most 40%. */
    static double dazeChance(Creature attacker, Unit victim) {
        double pct = victim.level < 30 ? 0.65 * victim.level + 0.5 : 20.0;
        pct += (weaponSkill(attacker, victim, false) - defenseSkill(victim, attacker)) * 0.16;
        return Math.clamp(pct, 0.0, 40.0) / 100.0;
    }

    /**
     * CMaNGOS GetWeaponSkillValue — players use skillValue (PvP: max(skill, skillMax));
     * creatures use level×5. Unlearned player skill falls back to level×5 (create default).
     */
    static int weaponSkill(Unit attacker, Unit victim, boolean offhand) {
        return weaponSkill(attacker, victim, offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK);
    }

    private static int weaponSkill(Unit attacker, Unit victim, int hand) {
        if (FreeEquipment.untrained(attacker.holder(), hand)) {
            return FreeEquipment.skill(attacker.holder(), hand, attacker.level)
                    + skillRatings(attacker.holder(), hand);
        }
        Player p = attacker.holder();
        if (p == null || p.attackTimes.claws()) {
            return attacker.level * 5;
        }
        return skill(attacker, p.skills.weaponSkillIdForAttack(hand), victim, WEAPON_SHORTFALL) + skillRatings(p, hand);
    }

    private static int skillRatings(Player p, int hand) {
        return (int) p.ratingBonus(CombatRatings.CR_WEAPON_SKILL)
                + (int) p.ratingBonus(CombatRatings.CR_WEAPON_SKILL_MAINHAND + hand);
    }

    /**
     * How far a companion can be short of the full skill of its level: as much as with a weapon that nobody taught, and
     * so little defense that a normal enemy lands no crushing blows. docs/features/companion-parity.md.
     */
    private static final int WEAPON_SHORTFALL = 25;
    private static final int DEFENSE_SHORTFALL = 10;

    private static boolean wandUser(Unit attacker) {
        return attacker.holder() != null && attacker.holder().isWandUser();
    }

    /** Skill above the maximum of the level does not help. An untrained weapon misses more, but does not glance more. */
    private static int glancingSkill(Unit attacker, Unit victim) {
        int full = attacker.level * 5;
        return FreeEquipment.untrained(attacker.holder(), Unit.BASE_ATTACK)
                ? full : Math.min(full, weaponSkill(attacker, victim, false));
    }

    /**
     * The skill itself; against another player a skill that is not yet full counts as full.
     *
     * @param shortfall how far below the full skill of its level that of a companion can count
     */
    private static int skill(Unit unit, int skillId, Unit other, int shortfall) {
        Player p = unit.holder();
        int max = p.skills.skillMax(skillId);
        if (max == 0) {
            return unit.level * 5;
        }
        int least = unit == p ? 0 : unit.level * 5 - shortfall;
        return Math.max(other instanceof Player ? max : least, p.skills.skillValue(skillId));
    }

    /**
     * CMaNGOS GetDefenseSkillValue — players use defense skillValue (PvP max) plus defense rating;
     * creatures use level×5. Unlearned falls back to level×5.
     */
    static int defenseSkill(Unit defender, Unit attacker) {
        Player p = defender.holder();
        if (p == null) {
            return defender.level * 5;
        }
        return skill(defender, WeaponSkills.SKILL_DEFENSE, attacker, DEFENSE_SHORTFALL)
                + (int) p.ratingBonus(CombatRatings.CR_DEFENSE_SKILL);
    }
}
