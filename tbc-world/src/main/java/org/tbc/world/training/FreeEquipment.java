package org.tbc.world.training;

import org.tbc.common.Conf;
import org.tbc.world.Deviation;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.content.SkillRange;
import org.tbc.world.content.TrainerSpell;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Custom: everyone can wear everything, and training makes it work. Off unless mangosd.conf turns it on.
 * A Hero keeps rules of its own. docs/features/free-equipment-and-proficiency.md
 *
 * <p>Changes when: it changes what untrained gear costs, or how somebody trains for it.
 * <p>Works with: {@code EquipRules} (may this be worn), {@code EquippedItemBonuses}, {@code MeleeTable} and
 * {@code MeleeAbility} (what untrained gear is worth less), {@link WeaponSkills} (the skill of a weapon),
 * {@link ClasslessCharacterPolicy} (a Hero has rules of its own).
 */
public final class FreeEquipment {
    public static final String ENABLE = "FreeEquipment.Enable";

    /** Below 65536, because SMSG_INITIAL_SPELLS has two bytes for a spell. The client patch gives it a name. */
    public static final int WAR_CASTER = 60_001;
    public static final int SHIELD = 9116;
    public static final int WANDS = 5009;
    /** What a weapon master teaches: axes, maces, polearms, swords, staves, bows, guns, daggers and so on. */
    private static final List<Integer> WEAPONS = List.of(196, 197, 198, 199, 200, 201, 202, 227, 264, 266, 1180, 2567,
            WANDS, 5011, 15590);
    private static final int POLEARMS = 200;
    /** Polearms cost ten times as much as the other kinds, as with the masters who teach them in 2.4.3. */
    private static final int POLEARM_PRICE = 10;
    private static final int POLEARM_LEVEL = 20;

    /** Every kind that has a skill. */
    public static final int ALL_WEAPONS = 0x1FF | 1 << 10 | 1 << 13 | 0x1F << 15;
    public static final int ALL_ARMOR = 0b1011110;
    /** Kinds that ask for no skill: exotic weapons, and tools such as a torch. */
    private static final int OTHER_WEAPONS = 1 << 9 | 1 << 11 | 1 << 12 | 1 << 14;
    /** Trinkets, rings, necklaces, cloaks of no kind and what is held in the off hand (0); bucklers; librams, idols, totems. */
    private static final int OTHER_ARMOR = 1 | 1 << 5 | 1 << 7 | 1 << 8 | 1 << 9;
    private static final int FISHING_POLE = 1 << 20;
    private static final int KIND_SHIELD = 1 << 6;
    private static final int CLOTH = 1;
    private static final int PLATE = 4;

    private static final int SHOOT = 3018;
    private static final int THROW = 2764;
    private static final int SHOOT_WAND = 5019;
    private static final int AUTO_SHOT = 75;
    /** Subclass of a ranged weapon, and the button that uses it. */
    private static final Map<Integer, Integer> BUTTONS = Map.of(2, SHOOT, 3, SHOOT, 18, SHOOT, 16, THROW, 19, SHOOT_WAND);

    /** Class and SpellFamilyName of who cannot cast with a shield: mage, warlock, priest, druid. */
    private static final Map<Integer, Integer> CASTERS = Map.of(8, 3, 9, 5, 5, 6, 11, 7);
    private static final int PHYSICAL = 1;

    /** {@code shortfall}: how many skill points an untrained weapon can be short in the hit tables. */
    private record Rules(boolean on, int skillCap, float learning, int shortfall, float weaponBonuses, float block,
                         int trainingCost, int warCasterLevel, int warCasterCost, float hitPenalty, float spellPenalty) {
    }

    private static final Rules OFF = new Rules(false, 5, 0.2f, 25, 0.5f, 0.2f, 1_000, 40, 10_000, 5f, 5f);
    /** For one, two and three kinds of armor above the standard of the class. */
    private static final int[] FACTORS = {0, 2, 3, 5};
    private static volatile Rules rules = OFF;

    private FreeEquipment() {
    }

    public static void configure(Conf conf) {
        rules = new Rules(conf.getBool(ENABLE, false),
                Math.max(1, conf.getInt("FreeEquipment.UntrainedSkill", OFF.skillCap)),
                percent(conf, "FreeEquipment.UntrainedLearningPct", OFF.learning),
                Math.max(0, conf.getInt("FreeEquipment.MaxSkillShortfall", OFF.shortfall)),
                percent(conf, "FreeEquipment.UntrainedWeaponBonusPct", OFF.weaponBonuses),
                percent(conf, "FreeEquipment.UntrainedBlockPct", OFF.block),
                Math.max(0, conf.getInt("FreeEquipment.TrainingCost", OFF.trainingCost)),
                Math.max(1, conf.getInt("FreeEquipment.WarCasterLevel", OFF.warCasterLevel)),
                Math.max(0, conf.getInt("FreeEquipment.WarCasterCost", OFF.warCasterCost)),
                Math.max(0, conf.getInt("FreeEquipment.ArmorHitPenalty", (int) OFF.hitPenalty)),
                Math.max(0, conf.getInt("FreeEquipment.ArmorSpellPenaltyPct", (int) OFF.spellPenalty)));
    }

    private static float percent(Conf conf, String key, float normal) {
        return Math.clamp(conf.getInt(key, Math.round(normal * 100)), 0, 100) / 100f;
    }

    /** The default numbers, on or off. */
    public static void setEnabled(boolean on) {
        rules = new Rules(on, OFF.skillCap, OFF.learning, OFF.shortfall, OFF.weaponBonuses, OFF.block, OFF.trainingCost,
                OFF.warCasterLevel, OFF.warCasterCost, OFF.hitPenalty, OFF.spellPenalty);
    }

    public static boolean applies(Player p) {
        return rules.on && p != null && !ClasslessCharacterPolicy.isClassless(p);
    }

    /**
     * The kinds of item that the client hears are fine for {@code p}. Characters of 2.4.3 learn the kinds without a skill from
     * the spells "Generic"; a Hero does not have those. 0: nobody told what the class can use, and the client asks nothing.
     */
    public static int shown(Player p, int itemClass) {
        boolean weapon = itemClass == Player.ITEM_CLASS_WEAPON;
        int own = weapon ? p.weaponProficiency() : p.armorProficiency();
        int others = weapon ? OTHER_WEAPONS : OTHER_ARMOR;
        if (applies(p)) {
            return own | others | (weapon ? ALL_WEAPONS | FISHING_POLE : ALL_ARMOR);
        }
        return own != 0 && ClasslessCharacterPolicy.isClassless(p) ? own | others : own;
    }

    // Weapons

    /** Whether {@code p} never learned to use this kind of weapon. A mask of 0: nobody told what the class can use. */
    public static boolean untrainedKind(Player p, int kind) {
        return applies(p) && kind >= 0 && p.weaponProficiency() != 0 && (ALL_WEAPONS & 1 << kind) != 0
                && (p.weaponProficiency() & 1 << kind) == 0;
    }

    /** {@code holder}: a player, or the character that a companion stands for; null for anyone else. */
    public static boolean untrained(Player holder, int hand) {
        return applies(holder) && !holder.attackTimes.claws() && untrainedKind(holder, holder.worn.weapon(hand));
    }

    /** The skill that the hit tables count for an untrained weapon. */
    public static int skill(Player holder, int hand, int level) {
        int value = holder.skills.skillValue(WeaponSkills.skillForWeaponSubclass(holder.worn.weapon(hand)));
        return Math.max(Math.min(value, rules.skillCap), level * 5 - rules.shortfall);
    }

    /** The maximum of a skill that grows with the level. */
    public static int skillMax(Player p, int skillId) {
        int full = SkillRange.maxForLevel(p.level);
        return untrainedSkill(p, skillId) ? Math.min(rules.skillCap, full) : full;
    }

    /** Whether the skill is of a kind of weapon that {@code p} never learned to use. */
    public static boolean untrainedSkill(Player p, int skillId) {
        if (!applies(p) || skillId == WeaponSkills.SKILL_UNARMED) {
            return false;
        }
        for (int kind = 0; kind < Integer.SIZE; kind++) {
            if (WeaponSkills.skillForWeaponSubclass(kind) == skillId && untrainedKind(p, kind)) {
                return true;
            }
        }
        return false;
    }

    /** Part of the normal chance of a skill point. */
    public static float learning() {
        return rules.learning;
    }

    /** Part of the stats and "Equip:" lines that an untrained weapon gives. */
    public static float weaponBonuses() {
        return rules.weaponBonuses;
    }

    /**
     * Shows the skill of an untrained weapon from the first time it is held, and gives the button that a bow, a knife or
     * a wand needs. Returns the changed fields; {@code learned} receives the button.
     */
    public static List<Integer> takeUp(Player p, List<Integer> learned) {
        List<Integer> fields = new ArrayList<>();
        if (!applies(p)) {
            return fields;
        }
        for (int hand = Unit.BASE_ATTACK; hand <= Unit.RANGED_ATTACK; hand++) {
            int kind = p.worn.weapon(hand);
            int skill = untrainedKind(p, kind) ? WeaponSkills.skillForWeaponSubclass(kind) : 0;
            if (SkillRange.isLevelRange(skill) && !p.skills.hasSkill(skill)) {
                p.skills.learnSkill(skill, 1, skillMax(p, skill), 0);
                fields.addAll(p.skills.skillFields(skill));
            }
        }
        Integer button = BUTTONS.get(p.worn.ranged());
        if (button != null && !p.spells.contains(button) && !(button == SHOOT && p.spells.contains(AUTO_SHOT))) {
            p.spells.add(button.intValue());
            learned.add(button);
        }
        return fields;
    }

    // Shields

    private static boolean untrainedShield(Player p) {
        return p.armorProficiency() != 0 && (p.armorProficiency() & KIND_SHIELD) == 0;
    }

    /** Part of the block chance that is left. */
    public static float block(Player p) {
        return applies(p) && p.worn.shield() && untrainedShield(p) ? rules.block : 1f;
    }

    /** A shield keeps a mage, warlock, priest or druid from the magic of the class until it learns War Caster. */
    public static boolean shieldStops(Player p, SpellInfo sp, int family) {
        return applies(p) && p.worn.shield() && CASTERS.getOrDefault(p.clazz, -1) == family
                && (sp.school() & ~PHYSICAL) != 0 && !p.spells.contains(WAR_CASTER);
    }

    // Armor

    /** How many kinds the heaviest worn piece is above the heaviest that the class can use. */
    private static int stepsAbove(Player p) {
        if (!applies(p) || p.armorProficiency() == 0) {
            return 0;
        }
        return Math.max(0, p.worn.armor() - standardArmor(p));
    }

    /** The heaviest kind that the class can use, from cloth (1) to plate (4). */
    private static int standardArmor(Player p) {
        int standard = CLOTH;
        for (int kind = CLOTH; kind <= PLATE; kind++) {
            standard = (p.armorProficiency() & 1 << kind) != 0 ? kind : standard;
        }
        return standard;
    }

    /** Whether the class can use this kind of armor without a penalty. A mask of 0: nobody told what it can use. */
    public static boolean standardArmor(Player p, int kind) {
        return p.armorProficiency() == 0 || kind < CLOTH
                || (kind <= PLATE ? kind <= standardArmor(p) : (p.armorProficiency() & 1 << kind) != 0);
    }

    /** The same for a weapon, whether or not everybody may hold everything. */
    public static boolean standardWeapon(Player p, int kind) {
        return p.weaponProficiency() == 0 || (ALL_WEAPONS & 1 << kind) != 0 && (p.weaponProficiency() & 1 << kind) != 0;
    }

    /** Percent points that every blow, shot and spell loses. {@code holder} may be null. */
    public static float hitPenalty(Player holder) {
        if (!applies(holder)) {
            return 0f;
        }
        boolean castsBehindShield = holder.worn.shield() && CASTERS.containsKey(holder.clazz);
        return rules.hitPenalty * (FACTORS[stepsAbove(holder)] + (castsBehindShield ? FACTORS[1] : 0));
    }

    /** Part of the critical chance that is left in this armor. */
    public static float crit(Player holder) {
        return 1f / Math.max(1, FACTORS[stepsAbove(holder)]);
    }

    /** As {@link #crit(Player)}, and nothing with an untrained weapon. */
    public static float crit(Player holder, int hand) {
        return untrained(holder, hand) ? 0f : crit(holder);
    }

    /** The damage or healing of a spell in armor that is too heavy. */
    public static int spell(Unit caster, SpellInfo sp, int amount) {
        int factor = caster == null || (sp.school() & ~PHYSICAL) == 0 ? 0 : FACTORS[stepsAbove(caster.holder())];
        return factor == 0 || amount <= 0 ? amount
                : Math.max(1, Math.round(amount * Math.max(0f, 1f - rules.spellPenalty * factor / 100f)));
    }

    // Trainers

    /** Whether {@code p} may learn {@code spell} although it is not for its class. */
    public static boolean opens(Player p, int spell) {
        return applies(p) && (spell == SHIELD || spell == WAR_CASTER || WEAPONS.contains(spell));
    }

    /**
     * Every weapon master has every kind of weapon, whatever its own list has: {@link Deviation#WEAPON_MASTERS}. When
     * everyone wears everything, also shields, and from level 1; then a class trainer teaches War Caster.
     */
    public static List<TrainerSpell> offers(Player p, boolean classTrainer, List<TrainerSpell> rows) {
        boolean free = applies(p);
        boolean all = Deviation.WEAPON_MASTERS.on() && !ClasslessCharacterPolicy.isClassless(p);
        if (!free && !all) {
            return rows;
        }
        List<TrainerSpell> out = new ArrayList<>();
        boolean master = false;
        for (TrainerSpell row : rows) {
            boolean weapon = WEAPONS.contains(row.spell());
            master |= weapon;
            out.add(free && weapon ? new TrainerSpell(row.spell(), row.cost(), 0) : row);
        }
        if (free && classTrainer && CASTERS.containsKey(p.clazz)) {
            out.add(new TrainerSpell(WAR_CASTER, rules.warCasterCost, rules.warCasterLevel));
        } else if (!classTrainer && master) {
            for (int extra : all ? WEAPONS : List.of(WANDS)) {
                addMissing(out, free, extra);
            }
            if (free) {
                addMissing(out, true, SHIELD);
            }
        }
        return out;
    }

    private static void addMissing(List<TrainerSpell> out, boolean free, int spell) {
        if (out.stream().noneMatch(row -> row.spell() == spell)) {
            boolean polearms = spell == POLEARMS;
            out.add(new TrainerSpell(spell, polearms ? rules.trainingCost * POLEARM_PRICE : rules.trainingCost,
                    polearms && !free ? POLEARM_LEVEL : 0));
        }
    }
}
