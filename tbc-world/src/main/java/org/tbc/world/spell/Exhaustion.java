package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.AuraStates;
import org.tbc.world.entity.Unit;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * The debuff that comes with a strong spell and keeps the next one off: Forbearance, Weakened Soul, Hypothermia and
 * Recently Bandaged. CMaNGOS Spell::AddPrecastSpell and CasterAuraStateNot/TargetAuraStateNot in Spell::CheckCast.
 */
public final class Exhaustion {
    private static final Logger log = LoggerFactory.getLogger(Exhaustion.class);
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

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, CasterAuraStateNot, TargetAuraStateNot, Mechanic, SpellIconID "
                     + "FROM spell_template WHERE CasterAuraStateNot > 0 OR TargetAuraStateNot > 0 "
                     + "OR SpellFamilyName = 0 AND (Mechanic = " + MECHANIC_BANDAGE + " OR SpellIconID = "
                     + BLOOD_FURY_ICON + " AND AttributesEx & " + ATTR_EX_BLOOD_FURY + ")")) {
            while (rs.next()) {
                int id = rs.getInt("Id");
                if (rs.getInt("Mechanic") == MECHANIC_BANDAGE) {
                    putBandage(id);
                } else if (rs.getInt("SpellIconID") == BLOOD_FURY_ICON) {
                    brings.put(id, BLOOD_FURY_WOUND);
                }
                put(id, rs.getInt("CasterAuraStateNot"), rs.getInt("TargetAuraStateNot"));
            }
        } catch (Exception e) {
            log.warn("Forbearance and its like not loaded, shields can follow each other: {}", e.getMessage());
        }
    }
}
