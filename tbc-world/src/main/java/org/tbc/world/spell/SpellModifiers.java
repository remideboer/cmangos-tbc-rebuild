package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;

/**
 * CMaNGOS Player spellmod list + ApplySpellMod math (PlayerDefines / Player.h).
 * Affect-mask family filtering is deferred until spell_affect loads; non-zero mask
 * applies to all spells (rebuild assumption for catalog auras without DBC mask).
 */
public final class SpellModifiers {
    public static final int SPELLMOD_DURATION = 1;
    public static final int SPELLMOD_CASTING_TIME = 10;
    public static final int SPELLMOD_COST = 14;
    public static final int MAX_SPELLMOD = 32;
    /** SPELL_AURA_ADD_FLAT_MODIFIER. */
    public static final int SPELLMOD_FLAT = 107;
    /** SPELL_AURA_ADD_PCT_MODIFIER. */
    public static final int SPELLMOD_PCT = 108;
    /** Until spell_affect is loaded — treat as all family flag bits. */
    public static final long AFFECT_ALL = -1L;

    public record SpellModifier(int op, int type, int value, int spellId, long mask) {}

    @SuppressWarnings("unchecked")
    private final List<SpellModifier>[] byOp = new List[MAX_SPELLMOD];

    public SpellModifiers() {
        for (int i = 0; i < MAX_SPELLMOD; i++) {
            byOp[i] = new ArrayList<>();
        }
    }

    public void add(SpellModifier mod, boolean apply) {
        if (mod == null || mod.op() < 0 || mod.op() >= MAX_SPELLMOD) {
            return;
        }
        if (apply) {
            byOp[mod.op()].add(mod);
        } else {
            byOp[mod.op()].removeIf(m -> m.spellId() == mod.spellId() && m.op() == mod.op()
                    && m.type() == mod.type());
        }
    }

    public boolean has(int op, int spellId) {
        if (op < 0 || op >= MAX_SPELLMOD) {
            return false;
        }
        for (SpellModifier m : byOp[op]) {
            if (m.spellId() == spellId) {
                return true;
            }
        }
        return false;
    }

    /**
     * CMaNGOS Player::ApplySpellMod — {@code (base + flat) * pct / 100}.
     */
    public int apply(int spellId, int op, int baseValue) {
        if (op < 0 || op >= MAX_SPELLMOD) {
            return baseValue;
        }
        int totalPct = 100;
        int totalFlat = 0;
        for (SpellModifier mod : byOp[op]) {
            if (mod.mask() == 0) {
                continue;
            }
            if (mod.type() == SPELLMOD_FLAT) {
                totalFlat += mod.value();
            } else if (mod.type() == SPELLMOD_PCT) {
                if (mod.op() == SPELLMOD_CASTING_TIME && baseValue >= 10_000 && mod.value() <= -100) {
                    continue;
                }
                totalPct += mod.value();
            }
        }
        if (totalPct < 0) {
            totalPct = 0;
        }
        if (totalFlat == 0 && totalPct == 100) {
            return baseValue;
        }
        return (baseValue + totalFlat) * Math.max(0, totalPct) / 100;
    }
}
