package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * How much more or less reputation a character earns, with everyone or with one faction.
 *
 * <p>Changes when: an aura can change the reputation that is earned in another way. The standings are in
 * {@link ReputationMgr}.
 */
public final class ReputationGains {
    /** SPELL_AURA_MOD_REPUTATION_GAIN — GetTotalAuraModifier in CalculateReputationGain. */
    private int reputationGainBonus;
    /** SPELL_AURA_MOD_FACTION_REPUTATION_GAIN — [factionId, amount]. */
    private final java.util.ArrayList<int[]> factionReputationGainMods = new java.util.ArrayList<>();

    public void applyReputationGainMod(int amount, boolean apply) {
        if (amount == 0) {
            return;
        }
        reputationGainBonus += apply ? amount : -amount;
    }

    public int reputationGainBonus() {
        return reputationGainBonus;
    }

    /** CMaNGOS SPELL_AURA_MOD_FACTION_REPUTATION_GAIN apply/unapply. */
    public void applyFactionReputationGainMod(int factionId, int amount, boolean apply) {
        if (factionId == 0 || amount == 0) {
            return;
        }
        if (apply) {
            factionReputationGainMods.add(new int[]{factionId, amount});
            return;
        }
        for (int i = 0; i < factionReputationGainMods.size(); i++) {
            int[] m = factionReputationGainMods.get(i);
            if (m[0] == factionId && m[1] == amount) {
                factionReputationGainMods.remove(i);
                return;
            }
        }
    }

    /** CMaNGOS GetTotalAuraModifierByMiscValue(SPELL_AURA_MOD_FACTION_REPUTATION_GAIN, faction). */
    public int factionReputationGainBonus(int factionId) {
        if (factionId == 0) {
            return 0;
        }
        int sum = 0;
        for (int[] m : factionReputationGainMods) {
            if (m[0] == factionId) {
                sum += m[1];
            }
        }
        return sum;
    }
}
