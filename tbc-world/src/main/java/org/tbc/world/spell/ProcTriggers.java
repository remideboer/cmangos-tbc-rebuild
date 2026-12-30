package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Map;

/**
 * The spells for which Unit::HandleProcTriggerSpellAuraProc does not simply cast EffectTriggerSpell: another spell, a
 * value that follows the blow, or one more condition.
 *
 * <p>Changes when: such a spell is added or corrected.
 * <p>Works with: {@link Procs} (asks what to cast), {@link ProcRules} (whether it answers at all), {@link DummyProcs}
 * and {@link ItemProcs} (give their answer in the same form).
 */
final class ProcTriggers {
    /** What to cast; {@code value} 0 leaves the spell its own, and {@code self} null leaves the target to the spell.
     * {@code at} is somebody else than the two of the blow. */
    record Cast(int spell, int value, Boolean self, Unit at) {
        Cast(int spell, int value, Boolean self) {
            this(spell, value, self, null);
        }
    }

    private static final int DUMMY = 18350;
    private static final Map<Integer, Float> PYROCLASM = Map.of(18096, 13f, 18073, 26f);
    private static final int PYROCLASM_STUNS = 18093;
    /** The chance of the talent is for the whole of Rain of Fire and Hellfire, not for each of their ticks. */
    private static final long RAIN_OF_FIRE = 0x20L;
    private static final long HELLFIRE = 0x40L;
    private static final int RAIN_OF_FIRE_TICKS = 4;
    private static final int HELLFIRE_TICKS = 15;
    private static final List<Integer> NATURES_GUARDIAN = List.of(30881, 30883, 30884, 30885, 30886);
    private static final int GUARDIAN_HEALS = 31616;
    private static final int GUARDIAN_BELOW = 30;
    private static final int GUARDIAN_THREAT = -10;
    private static final int LEADER_OF_THE_PACK = 24932;
    private static final int LEADER_HEALS = 34299;
    private static final int DEEP_WOUND = 12721;
    private static final int DEEP_WOUND_TICKS = 6;
    private static final int ILLUMINATION = 20272;
    private static final int MANA_BACK = 29471;
    private static final int MANA_DRAIN = 27526;
    private static final int EVASIVE_MANEUVERS = 45057;
    private static final int CRYSTAL_SPIRE = 40971;
    private static final int SCARAB_BROOCH = 26467;
    private static final int SCARAB_SHIELD = 26470;
    private static final int DRUID_TRINKET = 37336;
    private static final int SHAMANISTIC_RAGE = 30823;
    private static final int SHAMANISTIC_MANA = 30824;
    private static final int LIGHTNING_CAPACITOR = 37657;
    private static final int ELECTRICAL_CHARGE = 37658;
    private static final int CAPACITOR_BOLT = 37661;
    /** The Earthfury and The Ten Storms: raid sets of the shaman. */
    private static final int EARTHFURY = 23572;
    private static final int EARTHFURY_MANA = 23571;
    private static final int EARTHFURY_PERCENT = 35;
    private static final int TEN_STORMS = 23551;
    private static final int TEN_STORMS_SHIELD = 23552;
    private static final int TEN_STORMS_DAMAGE = 27635;
    /** Plagueheart, a raid set of the warlock. */
    private static final int CHEAT_DEATH = 28845;
    private static final int CHEAT_DEATH_BELOW = 20;
    private static final int ENLIGHTENMENT = 35095;
    /** Avatar Raiment of the priest: mana back when Greater Heal leaves nobody hurt. */
    private static final int HEAL_REFUND = 37594;
    private static final int HEAL_REFUND_MANA = 37595;
    /** Eye of Gruul: the next heal is cheaper. Each class has its own spell for that. */
    private static final int EYE_OF_GRUUL = 37705;
    private static final Map<Integer, Integer> HEALING_TRANCE = Map.of(Player.CLASS_PALADIN, 37723,
            Player.CLASS_PRIEST, 37706, Player.CLASS_SHAMAN, 37722, Player.CLASS_DRUID, 37721);

    private static final Map<Integer, Integer> OTHER_SPELL = Map.ofEntries(Map.entry(31641, 31643),
            Map.entry(31642, 31643), Map.entry(324, 26364), Map.entry(325, 26365), Map.entry(905, 26366),
            Map.entry(945, 26367), Map.entry(8134, 26369), Map.entry(10431, 26370), Map.entry(10432, 26363),
            Map.entry(25469, 26371), Map.entry(25472, 26372),
            Map.entry(29801, 30029), Map.entry(30030, 30031), Map.entry(30033, 30032),
            // Touch of Weakness.
            Map.entry(2652, 2943), Map.entry(19261, 19249), Map.entry(19262, 19251), Map.entry(19264, 19252),
            Map.entry(19265, 19253), Map.entry(19266, 19254), Map.entry(25461, 25460),
            // Shadowguard.
            Map.entry(18137, 28377), Map.entry(19308, 28378), Map.entry(19309, 28379), Map.entry(19310, 28380),
            Map.entry(19311, 28381), Map.entry(19312, 28382), Map.entry(25477, 28385));
    private static final Map<Integer, Float> DEEP_WOUNDS = Map.of(12834, 0.2f, 12849, 0.4f, 12867, 0.6f);
    private static final Map<Integer, Integer> BLESSED_RECOVERY = Map.of(27811, 27813, 27815, 27817, 27816, 27818);
    private static final List<Integer> ILLUMINATIONS = List.of(20210, 20212, 20213, 20214, 20215);
    /** The healing half of Holy Shock costs nothing; the spell that was cast does. */
    private static final Map<Integer, Integer> HOLY_SHOCK = Map.of(25914, 20473, 25913, 20929, 25903, 20930,
            27175, 27174, 33074, 33072);
    private static final List<Integer> MANA_THIEVES = List.of(27522, 40336, 46939);
    private static final int FORM_TREE = 0x02;
    private static final int FORM_MOONKIN = 0x1F;
    private static final Map<Integer, Integer> DRUID_FORMS = Map.of(Unit.FORM_NONE, 37344, Unit.FORM_CAT, 37341,
            Unit.FORM_BEAR, 37340, Unit.FORM_DIREBEAR, 37340, FORM_TREE, 37342, FORM_MOONKIN, 37343);

    private ProcTriggers() {
    }

    static List<Cast> of(SpellEngine e, ProcRules.Rule rule, ProcRules.Effect effect, Unit owner, Unit other,
            Procs.Blow blow) {
        int id = rule.id();
        if (OTHER_SPELL.containsKey(id)) {
            return List.of(new Cast(OTHER_SPELL.get(id), 0, null));
        }
        if (DEEP_WOUNDS.containsKey(id)) {
            float average = (owner.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE)
                    + owner.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE)) / 2;
            return List.of(new Cast(DEEP_WOUND, (int) (average * DEEP_WOUNDS.get(id)) / DEEP_WOUND_TICKS, false));
        }
        if (BLESSED_RECOVERY.containsKey(id)) {
            return List.of(new Cast(BLESSED_RECOVERY.get(id), blow.amount() * effect.amount() / 100 / 3, true));
        }
        if (ILLUMINATIONS.contains(id)) {
            return illumination(e, rule, blow);
        }
        if (MANA_THIEVES.contains(id)) {
            return List.of(new Cast(MANA_BACK, 0, true), new Cast(MANA_DRAIN, 0, false));
        }
        if (PYROCLASM.containsKey(id)) {
            return pyroclasm(e, PYROCLASM.get(id), other, blow);
        }
        if (NATURES_GUARDIAN.contains(id)) {
            return guardian(owner, other, effect.amount());
        }
        return switch (id) {
            case LEADER_OF_THE_PACK -> leader(owner);
            case EVASIVE_MANEUVERS -> below(owner, effect.amount()) ? plain(effect) : List.of();
            case CRYSTAL_SPIRE -> below(other, effect.amount()) ? plain(effect) : List.of();
            case SCARAB_BROOCH -> List.of(new Cast(SCARAB_SHIELD, blow.amount() * 15 / 100, false));
            case DRUID_TRINKET -> DRUID_FORMS.containsKey(owner.shapeshiftForm())
                    ? List.of(new Cast(DRUID_FORMS.get(owner.shapeshiftForm()), 0, true)) : List.of();
            case SHAMANISTIC_RAGE -> mana(SHAMANISTIC_MANA, (int) (owner.totalAttackPowerValue() * effect.amount() / 100));
            case LIGHTNING_CAPACITOR -> capacitor(e, owner, effect.amount());
            case EARTHFURY -> blow.spell() == null ? List.of()
                    : mana(EARTHFURY_MANA, blow.spell().mana() * EARTHFURY_PERCENT / 100);
            case TEN_STORMS -> List.of(new Cast(TEN_STORMS_SHIELD, 0, false));
            case TEN_STORMS_SHIELD -> List.of(new Cast(TEN_STORMS_DAMAGE, 0, false));
            case HEAL_REFUND -> other != null && other.health() == other.maxHealth()
                    ? List.of(new Cast(HEAL_REFUND_MANA, 0, true)) : List.of();
            case EYE_OF_GRUUL -> healingTrance(owner);
            case CHEAT_DEATH -> below(owner, CHEAT_DEATH_BELOW)
                    && (owner.health() + blow.amount()) * 100L >= (long) owner.maxHealth() * CHEAT_DEATH_BELOW
                    ? plain(effect) : List.of();
            default -> effect.spell() == ENLIGHTENMENT && !costsMana(blow.spell()) ? List.of() : plain(effect);
        };
    }

    private static List<Cast> plain(ProcRules.Effect effect) {
        return effect.spell() == 0 || effect.spell() == DUMMY ? List.of() : List.of(new Cast(effect.spell(),
                effect.aura() == AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE ? effect.amount() : 0, null));
    }

    private static List<Cast> mana(int spell, int amount) {
        return amount <= 0 ? List.of() : List.of(new Cast(spell, amount, true));
    }

    private static List<Cast> healingTrance(Unit owner) {
        Player p = Procs.character(owner);
        Integer trance = p == null ? null : HEALING_TRANCE.get(p.clazz);
        return trance == null ? List.of() : List.of(new Cast(trance, 0, true));
    }

    private static boolean costsMana(SpellInfo sp) {
        return sp != null && sp.powerType() == Player.POWER_MANA && (sp.mana() > 0 || sp.costPercent() > 0);
    }

    /** Every critical spell stores a charge; the last of them goes off as a bolt. */
    private static List<Cast> capacitor(SpellEngine e, Unit owner, int full) {
        int stored = owner.auras.stream().filter(a -> a.spellId() == ELECTRICAL_CHARGE)
                .mapToInt(a -> Math.max(1, a.stacks())).sum();
        if (stored + 1 < full) {
            return List.of(new Cast(ELECTRICAL_CHARGE, 0, true));
        }
        if (stored > 0) {
            AuraRemoval.drop(e, owner, ELECTRICAL_CHARGE, Procs.wire(owner));
        }
        return List.of(new Cast(CAPACITOR_BOLT, 0, false));
    }

    private static List<Cast> pyroclasm(SpellEngine e, float chance, Unit other, Procs.Blow blow) {
        long by = blow.spell() == null ? 0 : e.rules.of(blow.spell().id()).familyFlags();
        int ticks = (by & HELLFIRE) != 0 ? HELLFIRE_TICKS : (by & RAIN_OF_FIRE) != 0 ? RAIN_OF_FIRE_TICKS : 1;
        return other == null || !other.alive() || e.missRoll.getAsDouble() * 100 >= chance / ticks ? List.of()
                : List.of(new Cast(PYROCLASM_STUNS, 0, false));
    }

    /** The blow has landed: health back for who is left with less than 30 percent, and a little less threat. */
    private static List<Cast> guardian(Unit owner, Unit other, int percent) {
        if (!below(owner, GUARDIAN_BELOW)) {
            return List.of();
        }
        if (other instanceof Creature foe && foe.alive()) {
            foe.threatManager.modifyThreatPercent(owner, GUARDIAN_THREAT);
        }
        return List.of(new Cast(GUARDIAN_HEALS, owner.maxHealth() * percent / 100, true));
    }

    /** Improved Leader of the Pack of the druid whose aura it is. */
    private static List<Cast> leader(Unit owner) {
        long from = owner.auras.stream().filter(a -> a.spellId() == LEADER_OF_THE_PACK).mapToLong(Unit.Aura::casterGuid)
                .findFirst().orElse(0L);
        Unit druid = from == 0 || !(owner instanceof Player p) || p.group == null ? owner : p.group.members.stream()
                .filter(m -> m.guid == from).map(Unit.class::cast).findFirst().orElse(owner);
        int percent = SpellMods.value(druid, LEADER_OF_THE_PACK, 1, 0);
        return percent <= 0 ? List.of() : List.of(new Cast(LEADER_HEALS, owner.maxHealth() * percent / 100, true));
    }

    /** Mana back for a part of what the heal costs by the book. */
    private static List<Cast> illumination(SpellEngine e, ProcRules.Rule rule, Procs.Blow blow) {
        SpellInfo cast = blow.spell() == null ? null
                : e.info(HOLY_SHOCK.getOrDefault(blow.spell().id(), blow.spell().id()));
        int back = cast == null ? 0 : cast.mana() * rule.effects().get(1).amount() / 100;
        return back <= 0 ? List.of() : List.of(new Cast(ILLUMINATION, back, true));
    }

    private static boolean below(Unit unit, int percent) {
        return unit.health() * 100L < (long) unit.maxHealth() * percent;
    }
}
