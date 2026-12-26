package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.util.List;
import java.util.Map;

/**
 * The spells for which Unit::HandleProcTriggerSpellAuraProc does not simply cast EffectTriggerSpell: another spell, a
 * value that follows the blow, or one more condition.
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

    private static final Map<Integer, Integer> OTHER_SPELL = Map.ofEntries(Map.entry(31641, 31643),
            Map.entry(31642, 31643), Map.entry(324, 26364), Map.entry(325, 26365), Map.entry(905, 26366),
            Map.entry(945, 26367), Map.entry(8134, 26369), Map.entry(10431, 26370), Map.entry(10432, 26363),
            Map.entry(25469, 26371), Map.entry(25472, 26372));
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

    static List<Cast> of(SpellEngine e, ProcRules.Rule rule, ProcRules.Effect effect, Player owner, Unit other,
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
        return switch (id) {
            case EVASIVE_MANEUVERS -> below(owner, effect.amount()) ? plain(effect) : List.of();
            case CRYSTAL_SPIRE -> below(other, effect.amount()) ? plain(effect) : List.of();
            case SCARAB_BROOCH -> List.of(new Cast(SCARAB_SHIELD, blow.amount() * 15 / 100, false));
            case DRUID_TRINKET -> DRUID_FORMS.containsKey(owner.shapeshiftForm())
                    ? List.of(new Cast(DRUID_FORMS.get(owner.shapeshiftForm()), 0, true)) : List.of();
            default -> plain(effect);
        };
    }

    private static List<Cast> plain(ProcRules.Effect effect) {
        return effect.spell() == 0 || effect.spell() == DUMMY ? List.of() : List.of(new Cast(effect.spell(),
                effect.aura() == AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL_WITH_VALUE ? effect.amount() : 0, null));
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
