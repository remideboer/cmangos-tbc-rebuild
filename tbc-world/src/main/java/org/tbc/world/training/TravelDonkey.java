package org.tbc.world.training;

import org.tbc.common.Conf;
import org.tbc.world.entity.Player;

/**
 * Custom: everyone rides from level 1, without training, on a donkey that is slower than any horse. On unless mangosd.conf
 * turns it off. docs/features/travel-donkey.md
 */
public final class TravelDonkey {
    public static final String ENABLE = "TravelDonkey.Enable";
    /** Below 65536, because SMSG_INITIAL_SPELLS has two bytes for a spell. The client patch gives it a name. */
    public static final int SPELL = 60_002;
    /** Percent on top of running; the first horse gives 60. */
    public static final int SPEED = 30;
    public static final int CAST_MS = 3_000;
    /** The gray pack mule without its load, which would hide the rider. Only the client patch knows it: content/models/travel-donkey.yaml. */
    public static final int MODEL = 60_002;
    /** Spell.dbc Attributes of Brown Horse (458): not in combat, not in a form, not indoors. */
    public static final int ATTRIBUTES = 0x1011_8110;

    private static volatile boolean on = true;

    private TravelDonkey() {
    }

    public static void configure(Conf conf) {
        on = conf.getBool(ENABLE, true);
    }

    public static void setEnabled(boolean enabled) {
        on = enabled;
    }

    public static boolean enabled() {
        return on;
    }

    /** At creation and at every load: the spell comes with the setting, and goes with it, also from the bar. */
    public static void grant(Player p) {
        if (on) {
            if (!p.spells.contains(SPELL)) {
                p.spells.add(SPELL);
            }
            return;
        }
        p.spells.removeIf(spell -> spell == SPELL);
        p.auras.removeIf(aura -> aura.spellId() == SPELL);
        for (int i = 0; i < p.actionButtons.length; i++) {
            if (p.actionButtons[i] == SPELL) {
                p.actionButtons[i] = 0;
            }
        }
    }
}
