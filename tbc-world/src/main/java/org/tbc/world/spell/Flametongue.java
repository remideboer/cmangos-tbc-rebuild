package org.tbc.world.spell;

import org.tbc.world.entity.Item;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/** Spell::EffectDummy of the Flametongue Totem enchant: a slow weapon burns more, and spell power does not count. */
final class Flametongue {
    private static final int FAMILY_SHAMAN = 11;
    private static final long TOTEM_PROC = 0x400000000L;
    private static final int ATTACK = 16368;

    private Flametongue() {
    }

    /** {@code sp} itself when it is something else. */
    static SpellInfo blow(SpellEngine e, Item weapon, SpellInfo sp) {
        SpellRules.Row row = e.rules.of(sp.id());
        SpellInfo fire = row.family() == FAMILY_SHAMAN && (row.familyFlags() & TOTEM_PROC) != 0 ? e.info(ATTACK) : null;
        if (fire == null) {
            return sp;
        }
        int damage = (int) ((sp.minDmg() + sp.maxDmg()) / 2 * 0.01f * weapon.delay / 1000f);
        return new SpellInfo(ATTACK, fire.effect(), 0, fire.school(), 0, damage, damage, fire.maxRange());
    }
}
