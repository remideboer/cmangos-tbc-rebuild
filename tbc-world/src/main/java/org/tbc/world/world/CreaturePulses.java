package org.tbc.world.world;

import org.tbc.world.companion.CompanionChannel;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import java.util.List;

/**
 * Aura::TriggerSpell for the auras of creatures: every tick is a cast of its own that players see. A Whirlwind strikes
 * around the ogre, Arcane Missiles fly at whom the mage channels, and Rapid Shot goes where the archer looks.
 *
 * <p>Changes when: an aura makes a creature cast at other targets.
 * <p>Works with: {@link AuraPulseService} (calls it at a pulse), {@link SpellEngine} (does the cast),
 * {@link AreaTargets} (who is around), {@link KillRewardService} (when it kills).
 */
final class CreaturePulses {
    /** SpellTargetDefines.h, Aura::PickTargetsForSpellTrigger. */
    private static final int CASTER = 1;
    private static final int ENEMY = 6;
    private static final int FRIEND = 21;
    private static final int UNIT = 25;
    private static final int RANDOM_SIDE = 74;
    private static final int CHANNEL_DEST = 76;
    private static final int CHANNEL_TARGET = 77;

    private CreaturePulses() {
    }

    /** False when the tick is not of this kind, so that the aura does its own work. */
    static boolean trigger(World world, GameMap map, Unit caster, Unit holder, SpellInfo aura) {
        if (world == null || aura == null || aura.aura() != AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL
                || !(caster instanceof Creature c)) {
            return false;
        }
        SpellEngine spells = world.spells;
        int second = spells.catalog.triggerSpellId(aura.id());
        if (c.playerControlledPet) {
            boolean channels = c.representedCharacter != null && c.castingSpell() == aura.id();
            if (channels && spells.catalog.info(second) != null) {
                CompanionChannel.strike(world, KillRewardService.responsiblePlayer(world, c), c, aura.id(), spells.catalog.info(second));
            }
            return channels;
        }
        int aim = spells.rules.auraTargets.first(second);
        if (spells.catalog.info(second) == null || aim == 0) {
            return false;
        }
        switch (aim) {
            case CASTER, FRIEND -> CreatureCasts.send(world, map, holder, holder, second);
            case ENEMY, UNIT, RANDOM_SIDE, CHANNEL_TARGET -> {
                Unit at = NpcChannel.target(world, map, c);
                at = at == null && aim != CHANNEL_TARGET ? world.maps.unitByGuid(map, c.victim) : at;
                if (at != null && at.alive()) {
                    CreatureCasts.send(world, map, c, at, second);
                }
            }
            case CHANNEL_DEST -> {
                // Rain of Fire falls on its patch, wherever the target went.
                SpellCastTargets patch = spells.rules.ground.aimedAt(c, aura.id());
                if (patch != null) {
                    CreatureCasts.aimed(world, map, c, null, second, patch);
                }
            }
            default -> {
                if (!spells.rules.auraTargets.harmful(second) || holder != c || c.inCombat) {
                    CreatureCasts.send(world, map, holder, null, second);
                } else if (!c.evading) {
                    passersBy(world, map, c, second);
                }
            }
        }
        return true;
    }

    /**
     * A cloud or a fire shield also hurts players and companions who come too close to a hostile creature that does
     * not fight yet. That starts the fight, unless it is a trigger that nobody can attack, such as a Toxic Tunnel.
     * A patch on the ground, such as a Poison Cloud, is there for all to see before anyone stands on it.
     */
    private static void passersBy(World world, GameMap map, Creature c, int spell) {
        SpellEngine spells = world.spells;
        boolean patch = spells.rules.ground.covers(spell);
        if (!patch && !spells.rules.area.covers(spell) || map.nearbyPlayers(c, GameMap.VISIBILITY).isEmpty()) {
            return;
        }
        List<Unit> reached = patch ? spells.rules.ground.foes(spells, map, c, c, spells.catalog.info(spell))
                : spells.rules.area.of(spells, map, c, c, spells.catalog.info(spell), new SpellCastTargets()).stream()
                        .filter(hit -> !hit.silent()).map(AreaTargets.Hit::unit).toList();
        List<Unit> near = reached.stream()
                .filter(u -> u.playerControlled() && !(u instanceof Player p && p.gmMode)).toList();
        if (near.isEmpty() && !patch) {
            return;
        }
        CreatureCasts.send(world, map, c, null, spell);
        near.stream().filter(u -> c.alive() && u.alive() && Relations.canAttack(u, c, world.factions)).findFirst()
                .ifPresent(u -> {
                    if (u instanceof Player p) {
                        world.engage(c, p);
                    } else {
                        world.engage(c, (Creature) u);
                    }
                });
    }
}
