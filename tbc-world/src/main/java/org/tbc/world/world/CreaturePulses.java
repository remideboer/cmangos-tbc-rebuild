package org.tbc.world.world;

import org.tbc.world.companion.CompanionChannel;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

/**
 * Aura::TriggerSpell for the auras of creatures: every tick is a cast of its own that players see. A Whirlwind strikes
 * around the ogre, Arcane Missiles fly at whom the mage channels, and Rapid Shot goes where the archer looks.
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
    static boolean trigger(World world, GameMap map, Unit caster, Unit holder, SpellEngine.SpellInfo aura) {
        if (world == null || aura == null || aura.aura() != AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL
                || !(caster instanceof Creature c)) {
            return false;
        }
        SpellEngine spells = world.spells;
        int second = spells.triggerSpellId(aura.id());
        if (c.playerControlledPet) {
            boolean channels = c.representedCharacter != null && c.castingSpell() == aura.id();
            if (channels && spells.info(second) != null) {
                CompanionChannel.strike(world, KillRewardService.responsiblePlayer(world, c), c, aura.id(), spells.info(second));
            }
            return channels;
        }
        int aim = spells.rules.auraTargets.first(second);
        if (spells.info(second) == null || aim == 0) {
            return false;
        }
        switch (aim) {
            case CASTER, FRIEND -> CreatureCasts.send(world, map, holder, holder, second);
            case ENEMY, UNIT, RANDOM_SIDE, CHANNEL_TARGET -> {
                Unit at = NpcChannel.target(world, map, c);
                at = at == null && aim != CHANNEL_TARGET ? world.unitByGuid(map, c.victim) : at;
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
                // A fire shield leaves passers-by alone until its owner fights.
                if (!spells.rules.auraTargets.harmful(second) || holder != c || c.inCombat) {
                    CreatureCasts.send(world, map, holder, null, second);
                }
            }
        }
        return true;
    }
}
