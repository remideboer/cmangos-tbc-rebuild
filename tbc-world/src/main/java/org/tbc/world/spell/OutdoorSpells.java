package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.Outdoors;

import java.util.List;

/**
 * Spells that only work in the open air, such as mounts, Travel Form, Ghost Wolf and Entangling Roots: indoors a player
 * cannot cast them, and who comes in loses them. CMaNGOS Spell::CheckCast and Player::CheckAreaExploreAndOutdoor.
 *
 * <p>Changes when: spells bear a roof in another way.
 * <p>Works with: {@link Outdoors} (whether there is a roof), {@link SpellTraits} (which spells), {@link AuraRemoval}
 * (ends them), {@code MovementHandler} (says that a player moved), {@link SpellRules} (asks before a cast).
 */
public final class OutdoorSpells {
    static final int SPELL_FAILED_ONLY_OUTDOORS = 0x58;
    /** Spell.dbc Attributes. */
    private static final int ATTR_ONLY_OUTDOORS = 0x8000;
    private static final int ATTR_PASSIVE = 0x40;

    private Outdoors outdoors = Outdoors.EVERYWHERE;

    public void places(Outdoors places) {
        outdoors = places;
    }

    /** 0: go ahead. */
    int castError(SpellTraits traits, Player caster, SpellInfo sp) {
        return (traits.attributes(sp.id()) & ATTR_ONLY_OUTDOORS) != 0 && !caster.gmMode && !outdoors.at(caster)
                ? SPELL_FAILED_ONLY_OUTDOORS : 0;
    }

    /** The player is somewhere else now. The place is only looked up for who has such a spell. */
    public void moved(SpellEngine e, Player p) {
        if (p.gmMode || !p.alive() || p.auras.stream().noneMatch(a -> endsIndoors(e, a.spellId())) || outdoors.at(p)) {
            return;
        }
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (endsIndoors(e, a.spellId())) {
                AuraRemoval.drop(e, p, a.spellId(), p.session == null ? null : p.session::send);
            }
        }
    }

    /** A passive talent such as Feline Swiftness stays: nothing here would give it back outdoors. */
    private static boolean endsIndoors(SpellEngine e, int spell) {
        return (e.rules.traits.attributes(spell) & (ATTR_ONLY_OUTDOORS | ATTR_PASSIVE)) == ATTR_ONLY_OUTDOORS;
    }
}
