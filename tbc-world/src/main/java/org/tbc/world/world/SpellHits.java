package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine;

/** What a creature's EventAI does when a spell lands on it (UnitAI::SpellHit), and how it dies by its own script. */
public final class SpellHits {
    private SpellHits() {
    }

    public static void landed(World world, GameMap map, Unit caster, Unit target, int spellId) {
        if (!(target instanceof Creature c) || c.eventAi == null || !c.alive()) {
            return;
        }
        SpellEngine.SpellInfo sp = world.spells.info(spellId);
        if (world.spells.rules.immunity.whole(world.spells, caster, target, sp)) {
            return;
        }
        c.eventAi.whenKilled(dead -> diedByScript(world, map, dead, null));
        c.eventAi.onSpellHit(c, caster, spellId, sp == null ? 0 : sp.school(), new CreatureCasts(world, map));
    }

    /** UnitAI::OnSpellCast and SpellHitTarget: what the caster's own script does with its spell. */
    static void sent(World world, GameMap map, Unit caster, Unit target, int spellId) {
        if (caster instanceof Creature c && c.eventAi != null && c.alive()) {
            SpellEngine.SpellInfo sp = world.spells.info(spellId);
            CreatureCasts sink = new CreatureCasts(world, map);
            c.eventAi.onSpellCast(c, target, spellId, sink);
            if (!world.spells.rules.immunity.whole(world.spells, caster, target, sp)) {
                c.eventAi.onSpellHitTarget(c, target, spellId, sp == null ? 0 : sp.school(), sink);
            }
        }
    }

    /**
     * Unit::Suicide. Whoever hit the creature first gets the kill, as with a killing blow; {@code last} only closes the
     * fight of a creature nobody claimed.
     */
    static void diedByScript(World world, GameMap map, Creature c, Unit last) {
        Player tapper = c.taggedBy == 0 ? null : map.players.get(c.taggedBy);
        if (tapper != null && !c.playerControlledPet) {
            KillRewardService.onCreatureKilledBySpell(world, tapper, c);
        } else {
            KillRewardService.finishEffectDeath(world, map, c, last);
        }
    }
}
