package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * How much threat the deeds of a unit cause, by school, as far as auras change it.
 *
 * <p>Changes when: an aura can change threat in another way. The threat itself is in {@code ThreatManager}.
 */
public final class ThreatMods {
    /** CMaNGOS Unit::m_threatModifier[MAX_SPELL_SCHOOL]; default 1.0. */
    private final float[] threatModifier = new float[]{1f, 1f, 1f, 1f, 1f, 1f, 1f};
    /** SPELL_AURA_MOD_CRITICAL_THREAT — [schoolMask, amount] threat multiplier. */
    private final java.util.ArrayList<int[]> criticalThreatMods = new java.util.ArrayList<>();

    /** CMaNGOS Unit::m_threatModifier[school]. */
    public float threatModifier(int school) {
        if (school < 0 || school >= threatModifier.length) {
            return 1.0f;
        }
        return threatModifier[school];
    }

    /** CMaNGOS ApplyPercentModFloatVar on m_threatModifier[school]. */
    public void applyThreatPercentMod(int school, float val, boolean apply) {
        if (school < 0 || school >= threatModifier.length) {
            return;
        }
        float v = val == -100.0f ? -99.99f : val;
        threatModifier[school] *= apply ? (100.0f + v) / 100.0f : 100.0f / (100.0f + v);
    }

    /** CMaNGOS SPELL_AURA_MOD_CRITICAL_THREAT apply/unapply. */
    public void applyCriticalThreatMod(int schoolMask, int amount, boolean apply) {
        if (schoolMask == 0 || amount == 0) {
            return;
        }
        if (apply) {
            criticalThreatMods.add(new int[]{schoolMask, amount});
            return;
        }
        for (int i = 0; i < criticalThreatMods.size(); i++) {
            int[] m = criticalThreatMods.get(i);
            if (m[0] == schoolMask && m[1] == amount) {
                criticalThreatMods.remove(i);
                return;
            }
        }
    }

    /**
     * CMaNGOS GetTotalAuraMultiplierByMiscMask(SPELL_AURA_MOD_CRITICAL_THREAT).
     * Product of (100+amount)/100; 1.0 when none.
     */
    public float criticalThreatMultiplier(int schoolMask) {
        if (schoolMask == 0) {
            return 1.0f;
        }
        float mult = 1.0f;
        for (int[] m : criticalThreatMods) {
            if ((m[0] & schoolMask) != 0) {
                mult *= (100.0f + m[1]) / 100.0f;
            }
        }
        return mult;
    }
}
