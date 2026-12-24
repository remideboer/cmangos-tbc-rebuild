package org.tbc.world.entity;

/** The clock of Auto Shot and the wand: CMaNGOS CURRENT_AUTOREPEAT_SPELL and m_AutoRepeatFirstCast. */
public final class RangedRepeat {
    /** Unit::_UpdateAutoRepeatSpell: raising the weapon again takes half a second. */
    public static final int WIND_UP_MS = 500;

    private int spell;
    private boolean lowered;
    private long raisedAtMs;

    /** Shoot 5019 or Auto Shot 75; the last one that was switched on. */
    public int spell() {
        return spell;
    }

    public void begin(int spellId) {
        spell = spellId;
        lower();
    }

    /** Moving and casting take the weapon down. */
    public void lower() {
        lowered = true;
    }

    /** True once the weapon has been up for long enough. */
    public boolean raised(long nowMs) {
        if (lowered) {
            lowered = false;
            raisedAtMs = nowMs + WIND_UP_MS;
        }
        return nowMs >= raisedAtMs;
    }
}
