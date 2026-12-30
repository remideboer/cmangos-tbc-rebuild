package org.tbc.world.world;

import org.tbc.world.ai.NpcEvents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.escort.Escorts;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

/** What a creature's EventAI does when a spell lands on it (UnitAI::SpellHit), and how it dies by its own script. */
public final class SpellHits {
    private SpellHits() {
    }

    /** A spell of a player landed on {@code target}: the kill, or the fight and its threat, then the target's script. */
    public static void struck(World world, GameMap map, Player caster, Creature target, int before, int spellId) {
        // A script may have taken the creature away, which is no kill.
        if (before <= 0 || target.corpseRemoved) {
            return;
        }
        if (!caster.alive() && world.spells.rules.resists.refused(target, spellId)) {
            // Its own spell came back.
            MeleeHitService.playerDied(world, map, target, caster);
        }
        if (!target.alive()) {
            world.onCreatureKilledBySpell(caster, target);
        }
        int dealt = Math.max(0, before - target.health());
        world.onCreatureAttackedBySpell(caster, target, dealt, spellId);
        if (dealt == 0) {
            ThreatPullService.onHostileSpell(world, caster, target, spellId);
            if (MeleeAbility.strikes(world.spells, spellId) || world.spells.rules.resists.refused(target, spellId)) {
                avoided(world, caster, target, spellId);
                return;
            }
            SpellInfo sp = world.spells.catalog.info(spellId);
            if (sp != null && sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE) {
                return;
            }
        }
        landed(world, map, caster, target, spellId);
    }

    /** Unit::AttackedBy: an ability that misses still starts the fight. */
    private static void avoided(World world, Player player, Creature target, int spellId) {
        if (target.alive() && !target.inCombat && !target.evading) {
            EngageService.abilityStarts(world, target, player, spellId);
        }
    }

    public static void landed(World world, GameMap map, Unit caster, Unit target, int spellId) {
        world.spells.rules.endings.hitBy(world.spells, target, spellId,
                Broadcaster.nearbyAndSelfSink(map, target, GameMap.VISIBILITY));
        if (target instanceof Creature npc && npc.alive()) {
            Escorts.hit(map, npc, spellId);
        }
        if (!(target instanceof Creature c) || !c.alive() || !NpcEvents.heard(c)) {
            return;
        }
        SpellInfo sp = world.spells.catalog.info(spellId);
        if (world.spells.rules.immunity.always(world.spells, caster, target, sp)) {
            return;
        }
        NpcEvents.spellHit(c, caster, spellId, sp == null ? 0 : sp.school(), new CreatureCasts(world, map),
                dead -> diedByScript(world, map, dead, null));
    }

    /** UnitAI::OnSpellCast and SpellHitTarget: what the caster's own script does with its spell. */
    static void sent(World world, GameMap map, Unit caster, Unit target, int spellId) {
        if (caster instanceof Creature c && c.alive() && NpcEvents.heard(c)) {
            SpellInfo sp = world.spells.catalog.info(spellId);
            CreatureCasts sink = new CreatureCasts(world, map);
            NpcEvents.spellCast(c, target, spellId, sink);
            if (!world.spells.rules.immunity.always(world.spells, caster, target, sp)
                    && !world.spells.rules.resists.refused(target, spellId)) {
                NpcEvents.spellHitTarget(c, target, spellId, sp == null ? 0 : sp.school(), sink);
            }
        }
    }

    /**
     * Unit::Suicide, and the last tick of a spell. Whoever hit the creature first gets the kill, as with a killing blow;
     * {@code last} only closes the fight of a creature nobody claimed.
     */
    static void diedByScript(World world, GameMap map, Creature c, Unit last) {
        Player tapper = c.taggedBy != 0 ? map.players.get(c.taggedBy) : last instanceof Player p ? p : null;
        if (tapper != null && !c.playerControlledPet) {
            KillRewardService.onCreatureKilledBySpell(world, tapper, c);
        } else {
            KillRewardService.finishEffectDeath(world, map, c, last);
        }
    }
}
