package org.tbc.world.spell;

import org.tbc.world.entity.AuraStates;
import org.tbc.world.entity.Unit;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;

import java.util.HashMap;
import java.util.Map;

/**
 * The debuff that comes with a strong spell and keeps the next one off: Forbearance, Weakened Soul, Hypothermia and
 * Recently Bandaged. CMaNGOS Spell::AddPrecastSpell and CasterAuraStateNot/TargetAuraStateNot in Spell::CheckCast.
 */
public final class Exhaustion {
    /** SpellAuraDefines.h AuraState. */
    public static final int FORBEARANCE = AuraStates.AURA_STATE_FORBEARANCE;
    public static final int WEAKENED_SOUL = AuraStates.AURA_STATE_WEAKENED_SOUL;
    public static final int HYPOTHERMIA = 19;
    public static final int MECHANIC_BANDAGE = 16;
    private static final int RECENTLY_BANDAGED = 11196;
    private static final int BLOOD_FURY_WOUND = 23230;
    private static final int BLOOD_FURY_ICON = 1662;
    private static final int ATTR_EX_BLOOD_FURY = 0x20;
    private static final Map<Integer, Integer> DEBUFFS = Map.of(FORBEARANCE, 25771, WEAKENED_SOUL, 6788,
            HYPOTHERMIA, 41425);

    private final Map<Integer, Integer> casterNot = new HashMap<>();
    private final Map<Integer, Integer> targetNot = new HashMap<>();
    private final Map<Integer, Integer> brings = new HashMap<>();

    /** The states of spell_template that refuse the cast, 0 for none. */
    public void put(int spell, int casterStateNot, int targetStateNot) {
        note(casterNot, spell, casterStateNot);
        note(targetNot, spell, targetStateNot);
    }

    private void note(Map<Integer, Integer> states, int spell, int state) {
        if (DEBUFFS.containsKey(state)) {
            states.put(spell, state);
            brings.put(spell, DEBUFFS.get(state));
        }
    }

    public void putBandage(int spell) {
        brings.put(spell, RECENTLY_BANDAGED);
    }

    /** What lands on the target just before {@code spell} does; 0 for nothing. */
    int broughtBy(int spell) {
        return brings.getOrDefault(spell, 0);
    }

    /** 0 when neither of the two is still worn out. */
    int castError(Unit caster, Unit target, int spell) {
        if (wornOut(caster, casterNot.get(spell))) {
            return DummySpells.SPELL_FAILED_CASTER_AURASTATE;
        }
        return wornOut(target, targetNot.get(spell)) ? DummySpells.SPELL_FAILED_TARGET_AURASTATE : 0;
    }

    private static boolean wornOut(Unit unit, Integer state) {
        return state != null && unit != null && unit.hasAura(DEBUFFS.get(state));
    }

    void load(SpellTemplates spells) {
        for (SpellTemplate s : spells) {
            int caster = s.demands().notCasterState();
            int target = s.demands().notTargetState();
            boolean bandage = s.mechanic() == MECHANIC_BANDAGE;
            boolean fury = s.icon() == BLOOD_FURY_ICON;
            if (caster == 0 && target == 0 && (s.family().id() != 0
                    || !bandage && (!fury || (s.attributes().ex() & ATTR_EX_BLOOD_FURY) == 0))) {
                continue;
            }
            if (bandage) {
                putBandage(s.id());
            } else if (fury) {
                brings.put(s.id(), BLOOD_FURY_WOUND);
            }
            put(s.id(), caster, target);
        }
    }
}
