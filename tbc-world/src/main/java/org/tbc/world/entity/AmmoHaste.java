package org.tbc.world.entity;

import java.util.ArrayList;

/**
 * What a quiver adds to the speed of a character's shots: of several, only the best one counts.
 *
 * <p>Changes when: a quiver or an aura can speed up shots in another way.
 */
public final class AmmoHaste {
    /** SPELL_AURA_MOD_RANGED_AMMO_HASTE — Player::m_highestAmmoMod. */
    private int highestAmmoMod;
    private final ArrayList<Integer> rangedAmmoHasteMods = new ArrayList<>();

    /** CMaNGOS Player::GetHighestAmmoMod. */
    public int highestAmmoMod() {
        return highestAmmoMod;
    }

    public void setHighestAmmoMod(int amount) {
        highestAmmoMod = Math.max(0, amount);
    }

    public void addRangedAmmoHasteMod(int amount) {
        if (amount > 0) {
            rangedAmmoHasteMods.add(amount);
        }
    }

    public void removeRangedAmmoHasteMod(int amount) {
        rangedAmmoHasteMods.remove((Integer) amount);
    }

    /** Max positive remaining ammo-haste amount (0 if none). */
    public int maxRangedAmmoHasteMod() {
        int max = 0;
        for (int amount : rangedAmmoHasteMods) {
            if (amount > max) {
                max = amount;
            }
        }
        return max;
    }
}
