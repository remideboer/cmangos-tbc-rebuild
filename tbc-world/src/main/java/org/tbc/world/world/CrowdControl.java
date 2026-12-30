package org.tbc.world.world;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.Helpless;
import org.tbc.world.dbscript.UnitCommands;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import java.util.List;
import java.util.Set;

/**
 * What a stun, a confusion or a root does to a creature. CMaNGOS Unit::SetStunned drops the target,
 * SetImmobilizedState stops the run and CanReactInCombat holds back blows and casts. A rooted creature still fights
 * whoever stands next to it; a confused one, a sheep for example, wanders about where it was.
 *
 * <p>Changes when: a stun, fear, root or confusion has to stop a creature, pet or companion in another way.
 * <p>Works with: {@link AuraEngine} (which of these a unit is under), {@link MotionMaster} (stops its run),
 * {@link Fleeing} and {@link Fright} (who runs away), {@link CreatureCasts} and {@link NpcChannel} (casts that end by
 * it).
 */
public final class CrowdControl {
    private static final int HELPLESS = Unit.UNIT_FLAG_STUNNED | Unit.UNIT_FLAG_CONFUSED;
    private static final Set<Integer> AURAS = Set.of(AuraEngine.SPELL_AURA_MOD_STUN, AuraEngine.SPELL_AURA_MOD_CONFUSE,
            AuraEngine.SPELL_AURA_MOD_FEAR, AuraEngine.SPELL_AURA_MOD_ROOT);

    private CrowdControl() {
    }

    /** It may not move, hit or cast. */
    static boolean helpless(Creature c) {
        return !goingHome(c) && c.stunnedOrConfused();
    }

    /** ConfusedMovementGenerator: it strolls around instead of standing still. */
    private static boolean strolls(Creature c) {
        return c.alive() && !goingHome(c) && (flags(c) & Unit.UNIT_FLAG_CONFUSED) != 0;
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
            } else if (c.inCombat && !c.holdsBack && c.alive() && (flags(c) & Unit.UNIT_FLAG_FLEEING) == 0) {
                lookAt(sink, c, c.victim);
            }
        }
        int motion = c.motion.type();
        if (strolls(c) && motion != MotionMaster.CONFUSED && motion != MotionMaster.FLEE) {
            stand(world, m, c);
            c.motion.moveConfused(c);
            Fleeing.dropTarget(world, m, c);
        } else if (!strolls(c) && motion == MotionMaster.CONFUSED && c.alive()) {
            Fleeing.end(world, m, c, world.maps.unitByGuid(m, c.victim));
        }
        if (!c.alive() || !held(c)) {
            return;
        }
        if (shown != 0 && c.getGuid(UpdateFields.UNIT_FIELD_TARGET) != 0L) {
            // The client would keep turning it toward its target.
            lookAt(sink, c, 0L);
        }
        if (!c.motion.frightened()) {
            stand(world, m, c);
        }
    }

    /**
     * A pet or a companion that is stunned, confused or feared fights and casts no more. A stunned one stands still,
     * the others run about. It keeps its target.
     *
     * @return true while it is held
     */
    public static boolean holdsPet(World world, GameMap m, Creature body, int diff) {
        damaged(world, m, body);
        boolean held = body.alive() && Helpless.is(body);
        if (held != (body.shownHold != 0)) {
            body.shownHold = held ? HELPLESS : 0;
            new CreatureCasts(world, m).show(body, UpdateFields.UNIT_FIELD_FLAGS);
        }
        if (!Fright.runs(world, m, body, diff) && held) {
            stand(world, m, body);
        }
        return held;
    }

    /** Unit::StopMoving: it stays here, and keeps what it was doing. */
    static void stand(World world, GameMap m, Creature c) {
        float x = c.x;
        float y = c.y;
        byte[] stop = c.motion.hold(c, world.surfaces());
        m.reindex(c, x, y);
        if (stop != null) {
            Broadcaster.nearby(m, c, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, stop);
        }
    }

    /** CMaNGOS RemoveAllAurasOnEvade, for the auras that would keep it from fighting the next enemy. */
    static void release(World world, GameMap m, Creature c) {
        NpcCastBar.stop(world, m, c);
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
        SpellInfo sp = spells.catalog.info(spell);
        List<SpellInfo> extras = spells.catalog.extraEffectsOf(spell);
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
