package org.tbc.world.spell;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;

/** Unit::InterruptOrDelaySpell: a blow delays the cast bar of a player or a companion and shortens a channel. */
final class Pushback {
    private Pushback() {
    }

    /** Talents such as Burning Soul, and auras such as Concentration Aura. */
    static boolean resisted(SpellEngine e, Unit caster, int spell) {
        int chance = SpellMods.apply(caster, spell, SpellModifiers.SPELLMOD_NOT_LOSE_CASTING_TIME, 100) - 100
                + caster.resistance.resistPushbackBonus()
                + (caster.holder() == caster ? 0 : caster.holder().resistance.resistPushbackBonus());
        return chance >= 100 || chance > 0 && e.missRoll.getAsDouble() * 100 < chance;
    }

    /** {@code damage} of a direct hit of {@code spell} (0: a weapon) reached {@code victim}. Damage over time does not count. */
    static void hit(SpellEngine e, Unit from, Unit victim, int damage, int spell) {
        if (damage <= 0 || victim == from) {
            return;
        }
        e.rules.wear.blow(from, victim);
        e.rules.endings.hurt(e, victim, damage, spell);
        if (victim instanceof Player p && p.alive()) {
            e.castBar.struck(e, p);
            e.rules.channels.struck(e, p);
        } else if (victim instanceof Creature c && c.representedCharacter != null) {
            e.castBar.struck(e, c);
            e.rules.channels.struck(e, c);
        }
    }
}
