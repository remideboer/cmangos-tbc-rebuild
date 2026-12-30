package org.tbc.world.companion;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.combat.SheetChances;
import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.companion.role.StatWeights;
import org.tbc.world.companion.role.StatWeights.Stat;
import org.tbc.world.companion.role.StatWeights.Style;
import org.tbc.world.content.CombatRatings;
import org.tbc.world.content.ItemPower;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LevelStats;
import org.tbc.world.entity.GearPower;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.world.World;

import java.util.List;

/**
 * What gear and buffs are worth to one character, in points: every stat times its weight for how it fights. Strength and
 * agility count for what they give the class, such as attack power, crit and dodge.
 *
 * <p>Changes when: a stat gives a class something else, or what somebody does in a fight is told in another way.
 * <p>Works with: {@link StatWeights} (the weights), {@link ItemPower} (what an item gives),
 * {@link CompanionConsumables} and {@link CompanionUpgrades} (choose by the points).
 */
final class CompanionWorth {
    private static final int STRENGTH = 0;
    private static final int AGILITY = 1;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int SPIRIT = 4;
    private static final int HEALTH_PER_STAMINA = 10;
    private static final int ARMOR_PER_AGILITY = 2;
    private static final float OFF_HAND_DAMAGE = 0.5f;
    /** Enough of a stat to be past what the class gets for free. */
    private static final int PLENTY = 1_000;
    private static final int ALL_MAGIC = 0x7E;

    private final World world;
    final Player who;
    final Style style;
    /** The schools of its attack spell. */
    private final int school;

    private CompanionWorth(World world, Player who, Style style, int school) {
        this.world = world;
        this.who = who;
        this.style = style;
        this.school = school;
    }

    static CompanionWorth of(World world, Companion companion) {
        Player snap = companion.snapshot();
        SpellInfo attack = snap.clazz == Player.CLASS_HUNTER ? null : CompanionSpellChoice.attackSpell(world, companion.pet());
        Style style = switch (companion.role()) {
            case TANK -> Style.TANK;
            case HEALER -> Style.HEALER;
            default -> attack == null ? Style.WEAPONS : Style.CASTER;
        };
        return new CompanionWorth(world, snap, style, attack == null ? ALL_MAGIC : attack.school());
    }

    /** The player fights as it last did as a companion. Without a bar to read, the class or the gear tells a caster. */
    static CompanionWorth ofPlayer(World world, Player p) {
        CompanionRole role = world.companions.savedRole(p.guid);
        boolean magic = switch (p.clazz) {
            case Player.CLASS_MAGE, Player.CLASS_WARLOCK, Player.CLASS_PRIEST -> true;
            case Player.CLASS_WARRIOR, Player.CLASS_ROGUE, Player.CLASS_HUNTER -> false;
            default -> p.gear.spellDamage(ALL_MAGIC) > p.gear.attackPower(0);
        };
        Style style = role == CompanionRole.TANK ? Style.TANK : role == CompanionRole.HEALER ? Style.HEALER
                : magic ? Style.CASTER : Style.WEAPONS;
        return new CompanionWorth(world, p, style, ALL_MAGIC);
    }

    /** What the auras of {@code spell} are worth while they last. */
    double buff(int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        if (sp == null) {
            return 0;
        }
        GearPower gives = new GearPower();
        world.spells.rules.equip.add(world.spells, spell, gives);
        List<SpellInfo> extras = world.spells.catalog.extraEffectsOf(spell);
        int health = health(sp) + (extras == null ? 0 : extras.stream().mapToInt(CompanionWorth::health).sum());
        return points(gives, health, 0);
    }

    private static int health(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA && sp.aura() == AuraEngine.SPELL_AURA_MOD_INCREASE_HEALTH
                ? (sp.minDmg() + sp.maxDmg()) / 2 : 0;
    }

    /** What {@code it} is worth in {@code slot}, with its enchants and gems; 0 for an empty slot. */
    double item(Item it, int slot) {
        ItemTemplate t = it == null ? null : world.objectMgr.item(it.entry);
        if (t == null) {
            return 0;
        }
        ItemPower power = ItemPower.of(world.objectMgr, world.spells, who, it);
        return points(power.gear(), power.health(), damagePerSecond(t, slot));
    }

    /** Only of the weapon that it fights with: a druid has claws, and a hunter shoots. */
    private double damagePerSecond(ItemTemplate t, int slot) {
        if (t.itemClass != Player.ITEM_CLASS_WEAPON || t.delay <= 0 || who.clazz == Player.CLASS_DRUID) {
            return 0;
        }
        boolean shoots = t.subClass == AutoShot.SUBCLASS_BOW || t.subClass == AutoShot.SUBCLASS_GUN
                || t.subClass == AutoShot.SUBCLASS_CROSSBOW;
        boolean uses = who.clazz == Player.CLASS_HUNTER ? shoots : slot != Player.EQUIPMENT_SLOT_RANGED;
        double damage = 0;
        for (int i = 0; i < t.dmgMin.length; i++) {
            damage += (t.dmgMin[i] + t.dmgMax[i]) / 2;
        }
        return !uses ? 0 : damage * 1000 / t.delay * (slot == Player.EQUIPMENT_SLOT_OFFHAND ? OFF_HAND_DAMAGE : 1);
    }

    private double points(GearPower g, int health, double damagePerSecond) {
        boolean spells = style == Style.HEALER || style == Style.CASTER;
        boolean shoots = who.clazz == Player.CLASS_HUNTER;
        LevelStats stats = world.objectMgr.levelStats;
        int agility = g.stats[AGILITY];
        double crit = g.ratings[spells ? CombatRatings.CR_CRIT_SPELL : shoots ? CombatRatings.CR_CRIT_RANGED
                : CombatRatings.CR_CRIT_MELEE];
        if (!spells) {
            crit += agility * 100 * stats.meleeCritPerAgility(who.clazz, who.level)
                    * CombatRatings.ratio(CombatRatings.CR_CRIT_MELEE, who.level);
        }
        double avoidance = g.ratings[CombatRatings.CR_DEFENSE_SKILL] + g.ratings[CombatRatings.CR_DODGE]
                + g.ratings[CombatRatings.CR_PARRY] + g.ratings[CombatRatings.CR_BLOCK]
                + agility * SheetChances.dodgePerAgility(stats, who.clazz, who.level)
                * CombatRatings.ratio(CombatRatings.CR_DODGE, who.level);
        double hit = spells ? g.ratings[CombatRatings.CR_HIT_SPELL] : shoots ? g.ratings[CombatRatings.CR_HIT_RANGED]
                : g.ratings[CombatRatings.CR_HIT_MELEE] + g.ratings[CombatRatings.CR_EXPERTISE];
        double haste = g.ratings[spells ? CombatRatings.CR_HASTE_SPELL : shoots ? CombatRatings.CR_HASTE_RANGED
                : CombatRatings.CR_HASTE_MELEE];
        return worth(Stat.STAMINA, g.stats[STAMINA] + (double) health / HEALTH_PER_STAMINA)
                + worth(Stat.ARMOR, g.resistances[0] + agility * ARMOR_PER_AGILITY)
                + worth(Stat.AVOIDANCE, avoidance)
                + worth(Stat.ATTACK_POWER, attackPower(g))
                + worth(Stat.HIT, hit)
                + worth(Stat.CRIT, crit)
                + worth(Stat.HASTE, haste)
                + worth(Stat.SPELL_DAMAGE, g.spellDamage(school & ALL_MAGIC))
                + worth(Stat.HEALING, g.healing)
                + worth(Stat.INTELLECT, g.stats[INTELLECT])
                + worth(Stat.SPIRIT, g.stats[SPIRIT])
                + worth(Stat.MP5, g.mp5)
                + worth(Stat.WEAPON_DPS, damagePerSecond);
    }

    private double worth(Stat stat, double amount) {
        return amount == 0 ? 0 : amount * StatWeights.of(style, stat);
    }

    private double attackPower(GearPower g) {
        int form = who.clazz != Player.CLASS_DRUID ? Unit.FORM_NONE : style == Style.TANK ? Unit.FORM_BEAR : Unit.FORM_CAT;
        if (who.clazz == Player.CLASS_HUNTER) {
            return g.rangedAttackPower + SheetAttackPower.ranged(who.clazz, who.level, PLENTY + g.stats[AGILITY], form)
                    - SheetAttackPower.ranged(who.clazz, who.level, PLENTY, form);
        }
        return g.attackPower(form)
                + SheetAttackPower.melee(who.clazz, who.level, PLENTY + g.stats[STRENGTH], PLENTY + g.stats[AGILITY], form)
                - SheetAttackPower.melee(who.clazz, who.level, PLENTY, PLENTY, form);
    }
}
