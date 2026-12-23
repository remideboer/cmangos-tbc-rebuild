package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;

import java.util.List;
import java.util.Set;

/**
 * What a stun, a confusion or a root does to a creature. CMaNGOS Unit::SetStunned drops the target,
 * SetImmobilizedState stops the run and CanReactInCombat holds back blows and casts. A rooted creature still fights
 * whoever stands next to it.
 */
final class CrowdControl {
    private static final int HELPLESS = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_CONFUSED;
    private static final Set<Integer> AURAS = Set.of(AuraEngine.SPELL_AURA_MOD_STUN, AuraEngine.SPELL_AURA_MOD_CONFUSE,
            AuraEngine.SPELL_AURA_MOD_FEAR, AuraEngine.SPELL_AURA_MOD_ROOT);

    private CrowdControl() {
    }

    /** It may not move, hit or cast. */
    static boolean helpless(Creature c) {
        return !goingHome(c) && c.stunnedOrConfused();
    }

    /** It stays where it is. A creature on its way home is out of the fight and walks on. */
    static boolean held(Creature c) {
        return helpless(c) || c.rooted() && !goingHome(c);
    }

    /** Damage first, because that can end the hold; then the client sees what is left of it. */
    static void tick(World world, GameMap m, Creature c) {
        damaged(world, m, c);
        CreatureCasts sink = new CreatureCasts(world, m);
        int shown = flags(c) & HELPLESS;
        if (shown != c.shownHold) {
            c.shownHold = shown;
            sink.show(c, UpdateFields.UNIT_FIELD_FLAGS);
            if (shown != 0) {
                NpcChannel.stop(world, m, c);
            } else if (c.inCombat && c.alive() && (flags(c) & Unit.UNIT_FLAG_FLEEING) == 0) {
                lookAt(sink, c, c.victim);
            }
        }
        if (!c.alive() || !held(c)) {
            return;
        }
        if (shown != 0 && c.getGuid(UpdateFields.UNIT_FIELD_TARGET) != 0L) {
            // The client would keep turning it toward its target.
            lookAt(sink, c, 0L);
        }
        if (c.motion.type() != MotionMaster.FLEE) {
            float x = c.x;
            float y = c.y;
            byte[] stop = c.motion.hold(c, world.surfaces());
            m.reindex(c, x, y);
            if (stop != null) {
                Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
            }
        }
    }

    /** CMaNGOS RemoveAllAurasOnEvade, for the auras that would keep it from fighting the next enemy. */
    static void release(World world, GameMap m, Creature c) {
        for (Unit.Aura aura : List.copyOf(c.auras)) {
            if (holds(world.spells, aura.spellId())) {
                UnitCommands.removeAura(world, m, c, aura.spellId());
            }
        }
    }

    private static void damaged(World world, GameMap m, Creature c) {
        long since = c.damageCheckedMs;
        c.damageCheckedMs = world.nowMs();
        int damage = c.takeDamageSinceTick();
        if (damage > 0 && c.alive() && !c.auras.isEmpty()) {
            world.spells.rules.breaks.brokenBy(c, damage, since, world.spells.missRoll)
                    .forEach(spell -> UnitCommands.removeAura(world, m, c, spell));
        }
    }

    private static boolean holds(SpellEngine spells, int spell) {
        SpellEngine.SpellInfo sp = spells.info(spell);
        List<SpellEngine.SpellInfo> extras = spells.extraEffectsOf(spell);
        return sp != null && AURAS.contains(sp.aura())
                || extras != null && extras.stream().anyMatch(x -> AURAS.contains(x.aura()));
    }

    private static void lookAt(CreatureCasts sink, Creature c, long target) {
        c.setGuid(UpdateFields.UNIT_FIELD_TARGET, target);
        sink.show(c, UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1);
    }

    private static boolean goingHome(Creature c) {
        return c.evading || c.motion.type() == MotionMaster.HOME;
    }

    private static int flags(Creature c) {
        return c.getInt(UpdateFields.UNIT_FIELD_FLAGS);
    }
}
