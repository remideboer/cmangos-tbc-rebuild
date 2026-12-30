package org.tbc.world.world;

import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.NpcCast;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.Totems;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The AI of a totem (CMaNGOS TotemAI), and what a totem does every few seconds. Whom it kills, its shaman killed.
 *
 * <p>Changes when: a totem chooses its target or its moment in another way. Putting one down is in {@link Totems}.
 * <p>Works with: {@link Totems} (what is special about some totems), {@link AreaTargets} (who is in range),
 * {@link CreatureCasts} and {@link NpcCastBar} (cast), {@link Relations} (whom it may hurt).
 */
final class TotemCombat {
    private static final int MANA_TIDE = 39610;
    private static final int PAUSE_MS = 2_000;

    private TotemCombat() {
    }

    /** A totem with a spell of its own, such as Searing Totem, keeps casting at the nearest enemy. */
    static void tick(World world, GameMap map, Creature totem, int diff) {
        var first = totem.afterSpawn;
        totem.afterSpawn = List.of();
        first.forEach(todo -> todo.accept(new CreatureCasts(world, map)));
        SpellInfo sp = totem.totemSpell == 0 || !totem.alive() ? null : world.spells.catalog.info(totem.totemSpell);
        if (sp == null) {
            return;
        }
        NpcCastBar.tick(world, map, totem);
        totem.meleeCooldownMs = Math.max(0, totem.meleeCooldownMs - diff);
        if (totem.casting != null || totem.meleeCooldownMs > 0) {
            return;
        }
        Unit prey = around(map, totem).filter(c -> !(c instanceof Creature other && other.totem) && c.alive()
                        && Relations.canAttackOnSight(totem, c, world.factions)
                        && NpcCastCheck.reaches(world, totem, c, sp.id())
                        && world.surfaces().lineOfSight().canEngage(totem, c))
                .min(Comparator.comparingDouble(totem::distance2d)).orElse(null);
        if (prey == null) {
            return;
        }
        if (sp.castTimeMs() > 0) {
            NpcCastBar.start(world, map, totem, prey, sp.id(), world.spells.rules.traits.castMs(totem, sp));
        } else {
            totem.meleeCooldownMs = PAUSE_MS;
            world.sendEventAiCast(map, totem, prey, sp.id());
        }
    }

    /** The totem of a player does not look for players: that would be a fight nobody asked for. */
    private static Stream<Unit> around(GameMap map, Creature totem) {
        Stream<Unit> creatures = map.nearbyCreatures(totem, GameMap.VISIBILITY).stream().map(c -> c);
        return totem.playerControlled() ? creatures
                : Stream.concat(creatures, map.nearbyPlayers(totem, GameMap.VISIBILITY).stream());
    }

    /** Stoneclaw Totem stuns now and then whoever strikes it. */
    static void struck(World world, GameMap map, Creature totem, Creature by) {
        if (totem.totemOf != null && totem.alive() && by.alive()) {
            world.spells.rules.totems.answers(world.spells, totem)
                    .forEach(spell -> CreatureCasts.finish(world, map, totem, by, spell));
        }
    }

    /** One tick of the aura that a totem wears. False when that aura does its own work, as Healing Stream does. */
    static boolean trigger(World world, GameMap map, Creature totem, SpellInfo aura) {
        if (totem.totemOf == null || aura == null || aura.aura() != AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL) {
            return false;
        }
        SpellEngine spells = world.spells;
        int spell = spells.catalog.triggerSpellId(aura.id());
        SpellInfo sp = spells.catalog.info(spell);
        if (sp == null) {
            return true;
        }
        CreatureCasts.finish(world, map, totem, totem, spell);
        if (spell == MANA_TIDE) {
            spells.bindEffectMap(map);
            for (AreaTargets.Hit hit : spells.rules.area.of(spells, map, totem, totem, sp, new SpellCastTargets())) {
                if (!hit.silent()) {
                    Totems.manaTide(spells, totem, hit.unit(), spell, (aura.minDmg() + aura.maxDmg()) / 2);
                }
            }
        }
        return true;
    }

    /** Whoever a spell of the totem hurt, slowed or taunted fights it, and its shaman too. */
    static void hated(World world, Creature totem, SpellInfo sp, Map<Unit, NpcCast.Landed> reached) {
        Player owner = KillRewardService.responsiblePlayer(world, totem);
        reached.forEach((unit, landed) -> {
            if (!(unit instanceof Creature prey) || !prey.alive() || prey == totem || prey.evading
                    || !Relations.canAttack(totem, prey, world.factions)) {
                return;
            }
            if (landed.damage() > 0) {
                world.combat.threat.hit(totem, prey, landed.damage(), sp, true);
            } else if (world.spells.rules.startsFight(sp.id(), !landed.missed())) {
                prey.threatManager.add(totem, 0f, owner);
                world.pullOrRetarget(totem, prey, owner);
            }
        });
    }
}
