package org.tbc.world.spell;

import org.tbc.world.combat.AbilityTable;
import org.tbc.world.combat.Armor;
import org.tbc.world.combat.CritRules;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.combat.Versus;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.MeleeHitService;
import org.tbc.world.training.FreeEquipment;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * An instant melee ability or a shot (DmgClass melee and ranged) of a player, companion or hunter pet. Control flow
 * from CMaNGOS: MeleeSpellHitResult rolls once for the whole spell, EffectWeaponDmg adds every weapon effect into one
 * hit, CalculateSpellDamage rolls the crit and takes armor off. Other creatures still use the plain effect handlers.
 *
 * <p>Changes when: an ability is rolled, added up or shown in another way. An ordinary swing is in {@link MeleeTable}.
 * <p>Works with: {@link AbilityTable} (rolls it), {@link CritRules} (critical hits), {@link SpellMods} (talents),
 * {@link ScriptedAmounts} (abilities with a formula of their own), {@link SpellCastPackets} (the packets).
 */
public final class MeleeAbility {
    private static final int ATTR_NO_ACTIVE_DEFENSE = 0x00200000;
    private static final int ATTR_EX_DISCOUNT_POWER_ON_MISS = 0x08000000;
    private static final int ATTR_EX2_CANT_CRIT = 0x20000000;
    private static final int ATTR_EX3_COMPLETELY_BLOCKED = 0x00000008;
    private static final int ATTR_EX3_ALWAYS_HIT = 0x00040000;
    private static final int ATTR_EX3_REQUIRES_OFFHAND_WEAPON = 0x01000000;
    private static final int RANGE_SELF = 1;
    private static final int RANGE_COMBAT = 2;
    private static final int SCHOOL_MASK_MAGIC = 0x7E;
    private static final int FAMILY_WARRIOR = 4;
    private static final int FAMILY_ROGUE = 8;
    private static final long FLAG_BLOODTHIRST = 0x40000000000L;
    private static final long FLAG_AMBUSH = 0x200L;
    private static final int VICTORY_RUSH = 34428;
    private static final float MISS_REFUND = 0.8f;

    /** {@code missInfo} is 0 when the ability landed; {@code damage} is what the target lost. */
    public record Hit(int missInfo, int damage, int absorbed, int blocked, boolean crit, int resisted) {
        public static final Hit IMMUNE = new Hit(SpellEngine.SPELL_MISS_IMMUNE, 0, 0, 0, false);
        public static final Hit RESIST = new Hit(SpellEngine.SPELL_MISS_RESIST, 0, 0, 0, false);

        public static final Hit REFLECT = new Hit(Reflection.MISS_REFLECT, 0, 0, 0, false);
        /** Sent back to a caster who is immune to it. The second byte is the reflectResult. */
        public static final Hit REFLECT_IMMUNE = new Hit(
                Reflection.MISS_REFLECT | SpellEngine.SPELL_MISS_IMMUNE << 8, 0, 0, 0, false);

        public Hit(int missInfo, int damage, int absorbed, int blocked, boolean crit) {
            this(missInfo, damage, absorbed, blocked, crit, 0);
        }

        public boolean landed() {
            return missInfo == 0;
        }

        public boolean reflected() {
            return (missInfo & 0xFF) == Reflection.MISS_REFLECT;
        }
    }

    private MeleeAbility() {
    }

    /** False for a spell that is neither a melee ability nor a shot, or when the spell does no damage of its own. */
    public static boolean covers(SpellEngine e, SpellInfo sp) {
        return sp != null && (e.rules.ability(sp.id()).melee() || e.rules.traits.ranged(sp.id()))
                && effects(e, sp).stream().anyMatch(MeleeAbility::damages);
    }

    /** One of the effects that {@code shot} carries does the damage. */
    static boolean hurts(SpellEngine e, SpellInfo sp, AreaTargets.Shot shot) {
        List<SpellInfo> all = effects(e, sp);
        return java.util.stream.IntStream.range(0, all.size()).anyMatch(i -> shot.has(i) && damages(all.get(i)));
    }

    /** True for a spell that lands a weapon hit, directly or through its script. */
    public static boolean strikes(SpellEngine e, int spellId) {
        return DummySpells.strikes(spellId) || covers(e, e.catalog.info(spellId));
    }

    /**
     * What keeps the whole of {@code sp} from {@code target}: immunity, resistance, or for a melee ability or shot
     * without damage of its own (Sunder Armor, Rend, Kidney Shot, Stormstrike) a miss, dodge or parry. Null when it
     * lands, and for an ability with damage, which rolls in {@link #strike}.
     */
    public static Hit stopped(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        if (e.rules.immunity.whole(e, caster, target, sp)) {
            return Hit.IMMUNE;
        }
        if (e.rules.resists.whole(e, caster, target, sp)) {
            return Hit.RESIST;
        }
        if (!avoidable(e, caster, target, sp)) {
            return null;
        }
        int miss = roll(e, caster, target, sp);
        if (miss == 0) {
            return null;
        }
        e.rules.resists.refuse(target, sp.id());
        return new Hit(miss, 0, 0, 0, false);
    }

    private static boolean avoidable(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        return sp != null && caster != null && caster != target && target.alive()
                && (e.rules.ability(sp.id()).melee() || e.rules.traits.ranged(sp.id()))
                && e.rules.auraTargets.harmful(sp.id()) && !e.rules.resists.unavoidable(sp.id())
                && !strikes(e, sp.id());
    }

    /** One roll for the whole ability; 0 when it lands. The weapon skill can grow by it. */
    private static int roll(SpellEngine e, Unit caster, Unit target, SpellInfo sp) {
        boolean offhand = offhand(e, sp);
        boolean shoots = e.rules.traits.ranged(sp.id());
        AbilityTable.Defenses defenses = defenses(e, target, sp);
        int miss = shoots ? AbilityTable.rollShot(e.missRoll.getAsDouble(), caster, target, defenses.canMiss(), defenses.resist())
                : AbilityTable.roll(e.missRoll.getAsDouble(), caster, target, offhand, defenses);
        Player learned = e.rules.practice.ability(caster, target,
                shoots ? Unit.RANGED_ATTACK : offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK);
        if (learned != null) {
            MeleeHitService.sendDirtySkillValues(learned);
        }
        return miss;
    }

    /** Hit roll, side effects when it lands, then the damage. */
    public static Hit strike(SpellEngine e, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        return strike(e, caster, new AreaTargets.Shot(target, AreaTargets.ALL, false), sp, nowMs);
    }

    static Hit strike(SpellEngine e, Unit caster, AreaTargets.Shot shot, SpellInfo sp, long nowMs) {
        Unit target = shot.target();
        if (e.rules.immunity.whole(e, caster, target, sp)) {
            return Hit.IMMUNE;
        }
        SpellRules.Ability rules = e.rules.ability(sp.id());
        boolean offhand = offhand(e, sp);
        boolean shoots = e.rules.traits.ranged(sp.id());
        int miss = roll(e, caster, target, sp);
        if (miss != 0) {
            return new Hit(miss, 0, 0, 0, false);
        }
        List<SpellInfo> effects = effects(e, sp);
        int amount = e.rules.watchers.damage(e, caster, target, sp, SpellMods.apply(caster, sp.id(),
                SpellModifiers.SPELLMOD_DAMAGE, damage(e, caster, shot, effects, offhand, shoots)));
        amount = ScriptedAmounts.onVictim(e, target, sp, amount);
        for (int i = 0; i < effects.size(); i++) {
            if (shot.has(i) && !damages(effects.get(i))) {
                e.apply(caster, shot.unit(e, sp.id(), i, caster), effects.get(i), nowMs);
            }
        }
        boolean crit = (rules.attributesEx2() & ATTR_EX2_CANT_CRIT) == 0 && !enemy(caster)
                && (shoots ? shotCrits(e, caster, target, SpellMods.crit(caster, sp.id()))
                : e.missRoll.getAsDouble() < AbilityTable.critChance(caster, target, offhand)
                        + SpellMods.crit(caster, sp.id()) / 100
                        * FreeEquipment.crit(caster.holder(), offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK));
        int hit = Armor.reduce(caster, target, crit
                ? CritRules.damage(caster, target, amount, SpellMods.critMultiplier(caster, sp.id(), 2f),
                        shoots ? CritRules.Blow.RANGED : CritRules.Blow.MELEE, sp.school()) : amount, sp.school());
        int blocked = 0;
        if ((rules.attributes() & ATTR_NO_ACTIVE_DEFENSE) == 0
                && e.missRoll.getAsDouble() < AbilityTable.partialBlockChance(caster, target)) {
            blocked = Math.min(hit, target.holder().getInt(UpdateFields.PLAYER_SHIELD_BLOCK));
        }
        int[] absorbed = {0};
        int dealt = DamageRage.taken(caster, target, SchoolAbsorbs.deal(caster, target, sp.school(), hit - blocked,
                e.rules.resists.part(e, caster, target, sp, false), a -> absorbed[0] = a));
        Pushback.hit(e, caster, target, dealt, sp.id());
        return new Hit(0, dealt, absorbed[0], blocked, crit, e.rules.resists.last());
    }

    /** Unit::CanCrit: an enemy never does a critical hit with an ability, only with a swing. */
    private static boolean enemy(Unit caster) {
        return caster instanceof Creature c && !c.playerControlledPet && !c.playerControlled();
    }

    private static AbilityTable.Defenses defenses(SpellEngine e, Unit target, SpellInfo sp) {
        SpellRules.Ability rules = e.rules.ability(sp.id());
        boolean active = (rules.attributes() & ATTR_NO_ACTIVE_DEFENSE) == 0;
        boolean closeRange = rules.rangeIndex() == RANGE_SELF || rules.rangeIndex() == RANGE_COMBAT;
        return new AbilityTable.Defenses((rules.attributesEx3() & ATTR_EX3_ALWAYS_HIT) == 0, active,
                active && closeRange && (sp.school() & SCHOOL_MASK_MAGIC) == 0,
                active && (rules.attributesEx3() & ATTR_EX3_COMPLETELY_BLOCKED) != 0,
                e.rules.resists.ability(target, sp));
    }

    /** Spell::EffectWeaponDmg and EffectSchoolDMG, before crit and armor. */
    private static int damage(SpellEngine e, Unit caster, AreaTargets.Shot shot, List<SpellInfo> effects,
            boolean offhand, boolean shoots) {
        SpellRules.Row row = e.rules.of(effects.getFirst().id());
        boolean ambush = row.family() == FAMILY_ROGUE && (row.familyFlags() & FLAG_AMBUSH) != 0;
        int fixed = 0;
        int direct = 0;
        float percent = 1f;
        boolean weapon = false;
        boolean normalized = false;
        for (int i = 0; i < effects.size(); i++) {
            SpellInfo sp = effects.get(i);
            if (!shot.has(i)) {
                continue;
            }
            int amount = ScriptedAmounts.ofStrike(e, caster, shot.target(), sp, i,
                    SpellMods.value(e, caster, sp, i, SpellMods.rolled(e, sp)));
            switch (sp.effect()) {
                case SpellEngine.EFFECT_WEAPON_DAMAGE, SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL,
                        SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG -> {
                    fixed += amount;
                    weapon = true;
                    normalized |= sp.effect() == SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG;
                }
                case SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE -> {
                    percent *= amount / 100f;
                    fixed = (int) (fixed * (ambush ? 2.5f : percent));
                    weapon = true;
                }
                case SpellEngine.EFFECT_SCHOOL_DAMAGE -> direct += ofAttackPower(row, sp.id())
                        ? ownPercent(caster, sp, amount * caster.totalAttackPowerValue() / 100f)
                        : ownPercent(caster, sp, e.rules.shots.scaled(e, caster, sp, amount
                                + SpellBonusScaling.damageBonus(e, caster, shot.target(), sp)
                                + e.combo.script(e, caster, shot.target(), sp, amount)
                                + e.rules.shots.steady(e, caster, shot.target(), sp)));
                default -> {
                }
            }
        }
        float blow = !weapon ? 0 : shoots ? shotRoll(e, caster, normalized) : weaponRoll(e, caster, offhand)
                + (normalized && caster.holder() != null ? caster.holder().weaponPower.normalizedDamage(offhand) : 0);
        int swing = (int) (blow * percent);
        float seconds = !weapon ? 0f : seconds(caster, shoots ? Unit.RANGED_ATTACK : offhand ? Unit.OFF_ATTACK
                : Unit.BASE_ATTACK, normalized);
        int hand = shoots ? Unit.RANGED_ATTACK : offhand ? Unit.OFF_ATTACK : Unit.BASE_ATTACK;
        int extra = caster.holder() == null ? fixed : (int) (fixed * caster.holder().weaponPower.weaponDamagePercent(hand));
        return Math.max(1, Versus.blow(caster, shot.target(), shoots, seconds, direct + extra + swing));
    }

    /** Of a player or the character of a companion; {@link Versus#blow} adds the auras of a creature to all that it does. */
    private static int ownPercent(Unit caster, SpellInfo sp, float damage) {
        return (int) (caster.holder() == null ? damage : damage * caster.holder().damageDone.damageDonePctMultiplier(sp.school()));
    }

    private static float seconds(Unit caster, int hand, boolean normalized) {
        return caster.holder() != null ? caster.holder().weaponPower.weaponSeconds(hand, normalized)
                : caster.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand) / 1000f;
    }

    /** Bloodthirst and Victory Rush: the amount is a percentage of attack power. */
    private static boolean ofAttackPower(SpellRules.Row row, int spellId) {
        return spellId == VICTORY_RUSH
                || row.family() == FAMILY_WARRIOR && (row.familyFlags() & FLAG_BLOODTHIRST) != 0;
    }

    private static float weaponRoll(SpellEngine e, Unit caster, boolean offhand) {
        float min = caster.getFloat(offhand ? UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE
                : UpdateFields.UNIT_FIELD_MINDAMAGE);
        float max = caster.getFloat(offhand ? UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE
                : UpdateFields.UNIT_FIELD_MAXDAMAGE);
        if (offhand && max <= 0f && enemy(caster)) {
            return weaponRoll(e, caster, false) / 2;
        }
        return min + (float) (Math.max(0f, max - min) * e.missRoll.getAsDouble());
    }

    /** Unit::CalculateDamage(RANGED_ATTACK). The body of a companion or pet has only the range on its sheet. */
    private static float shotRoll(SpellEngine e, Unit caster, boolean normalized) {
        double roll = e.missRoll.getAsDouble();
        if (caster instanceof Player player) {
            return player.ranged.damage(normalized, roll);
        }
        if (enemy(caster)) {
            Shots.Bow bow = e.rules.shots.bowOf(((Creature) caster).entry);
            return bow == null ? weaponRoll(e, caster, false) : bow.min() + (float) ((bow.max() - bow.min()) * roll);
        }
        float min = caster.getFloat(UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE);
        return min + (float) ((caster.getFloat(UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE) - min) * roll);
    }

    /** Auto Shot of {@code gear}, standing where {@code from} is: the hit roll, the weapon, the crit, armor and shields. */
    public static Hit autoShot(SpellEngine e, Player gear, Unit from, Unit target) {
        int miss = AbilityTable.rollShot(e.missRoll.getAsDouble(), gear, target, true, 0);
        if (miss != 0) {
            return new Hit(miss, 0, 0, 0, false);
        }
        int amount = Math.max(1, Versus.blow(gear, target, true, gear.weaponPower.weaponSeconds(Unit.RANGED_ATTACK, false),
                (int) gear.ranged.damage(false, e.missRoll.getAsDouble())));
        boolean crit = rangedCrit(e, gear, target, from == gear ? 0 : from.chances.critChanceBonus());
        amount = crit ? CritRules.damage(from, target, amount, 2f, CritRules.Blow.RANGED, 1) : amount;
        int[] absorbed = {0};
        int dealt = DamageRage.taken(from, target, SchoolAbsorbs.deal(from, target, 1, Armor.reduce(from, target, amount), d -> 0, a -> absorbed[0] = a));
        Pushback.hit(e, from, target, dealt, 0);
        return new Hit(0, dealt, absorbed[0], 0, crit);
    }

    private static List<SpellInfo> effects(SpellEngine e, SpellInfo sp) {
        List<SpellInfo> all = new ArrayList<>(3);
        all.add(sp);
        List<SpellInfo> extra = e.catalog.extraEffectsOf(sp.id());
        if (extra != null) {
            all.addAll(extra);
        }
        return all;
    }

    private static boolean damages(SpellInfo sp) {
        return switch (sp.effect()) {
            case SpellEngine.EFFECT_SCHOOL_DAMAGE, SpellEngine.EFFECT_WEAPON_DAMAGE,
                    SpellEngine.EFFECT_WEAPON_DAMAGE_NOSCHOOL, SpellEngine.EFFECT_NORMALIZED_WEAPON_DMG,
                    SpellEngine.EFFECT_WEAPON_PERCENT_DAMAGE -> true;
            default -> false;
        };
    }

    /** SMSG_SPELL_GO: the target is on the hit list, or on the miss list with the reason. */
    public static byte[] encodeGo(long caster, long target, int spellId, long nowMs, SpellCastTargets targets, Hit hit) {
        return SpellCastPackets.encodeGo(caster, target, spellId, nowMs, targets, hit.missInfo());
    }

    public static byte[] encodeDamageLog(long target, long attacker, SpellInfo sp, int damage, int resisted,
            boolean crit) {
        return encodeDamageLog(target, attacker, sp, damage, 0, resisted, crit);
    }

    /** SMSG_SPELLLOGMISS: the client shows "Immune". */
    public static byte[] encodeImmune(int spell, long caster, long target) {
        return SpellCastPackets.encodeSpellLogMiss(spell, caster, target, SpellEngine.SPELL_MISS_IMMUNE);
    }

    public static byte[] encodeDamageLog(long target, long attacker, SpellInfo sp, int damage, int absorbed,
            int resisted, boolean crit) {
        return SpellCastPackets.encodeDamageLog(target, attacker, sp, damage, absorbed, resisted, 0, crit);
    }

    /**
     * What follows SPELL_GO: the damage and the target's health. A miss is on the list of SPELL_GO; SMSG_SPELLLOGMISS
     * would add a missed damage shield to the combat log.
     */
    public static void publish(long caster, Unit target, SpellInfo sp, Hit hit, BiConsumer<Integer, byte[]> toSet) {
        if (!hit.landed()) {
            return;
        }
        toSet.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG, SpellCastPackets.encodeDamageLog(target.guid, caster, sp,
                hit.damage(), hit.absorbed(), hit.resisted(), hit.blocked(), hit.crit()));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        toSet.accept(hp.opcode(), hp.payload());
    }

    static boolean offhand(SpellEngine e, SpellInfo sp) {
        return (e.rules.ability(sp.id()).attributesEx3() & ATTR_EX3_REQUIRES_OFFHAND_WEAPON) != 0;
    }

    /** Poison on the hand that struck, when the ability allows it. */
    static void weaponProcs(SpellEngine e, Player caster, GameMap map, Unit target, SpellInfo sp, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        SpellRules.Ability rules = e.rules.ability(sp.id());
        if (rules.weaponProcs()) {
            e.rules.enchants.hit(e, caster, map, target, offhand(e, sp), nowMs, send);
        }
    }

    /** What the player who was the target of an enemy's ability can answer with, such as Revenge. */
    public static void defended(Player target, Hit hit, long nowMs) {
        target.reactives.defended(hit.missInfo() == AbilityTable.DODGE ? MeleeTable.Outcome.DODGE
                : hit.missInfo() == AbilityTable.PARRY ? MeleeTable.Outcome.PARRY
                : hit.missInfo() == AbilityTable.BLOCK || hit.blocked() > 0 ? MeleeTable.Outcome.BLOCK
                : MeleeTable.Outcome.HIT, nowMs);
    }

    /** Lights the player's reactive buttons: a dodge for Overpower, a crit for Kill Command and Rampage. */
    public static void react(Player caster, Unit target, Hit hit, long nowMs) {
        if (hit.missInfo() == AbilityTable.DODGE) {
            caster.reactives.targetDodged(target, nowMs);
        } else if (hit.crit()) {
            caster.reactives.landedCrit(nowMs);
        }
    }

    private static boolean shotCrits(SpellEngine e, Unit caster, Unit target, double extra) {
        Player gear = caster.holder();
        return gear != null ? rangedCrit(e, gear, target, extra + (caster == gear ? 0 : caster.chances.critChanceBonus()))
                : crits(e, SpellTraits.CREATURE_CRIT + extra, caster, target);
    }

    /** One roll of a shot against the ranged crit chance of the sheet. */
    private static boolean rangedCrit(SpellEngine e, Player gear, Unit target, double extra) {
        return crits(e, gear.getFloat(UpdateFields.PLAYER_RANGED_CRIT_PERCENTAGE)
                + extra * FreeEquipment.crit(gear, Unit.RANGED_ATTACK), gear, target);
    }

    private static boolean crits(SpellEngine e, double sheet, Unit shooter, Unit target) {
        double chance = sheet + (shooter.level - target.level)
                + CritRules.chance(target, CritRules.Blow.RANGED, 1);
        return !FreeEquipment.untrained(shooter.holder(), Unit.RANGED_ATTACK)
                && e.missRoll.getAsDouble() * 100 < chance;
    }

    /** Spell::finish: 80% of the cost comes back when the target avoided the ability. */
    static void refund(SpellEngine e, Player caster, SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        int cost = SpellPowerCost.powerCost(caster, sp);
        if (cost > 0 && (e.rules.ability(sp.id()).attributesEx() & ATTR_EX_DISCOUNT_POWER_ON_MISS) != 0) {
            SpellPowerCost.givePower(caster, sp.powerType(), (int) (cost * MISS_REFUND), send);
        }
    }
}
