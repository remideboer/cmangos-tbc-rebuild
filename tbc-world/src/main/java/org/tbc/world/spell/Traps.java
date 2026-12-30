package org.tbc.world.spell;

import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AreaTargets.Point;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.Broadcaster;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Spell::EffectSummonObject and EffectSummonObjectWild: an object that a spell lays down, and GameObject::Update for
 * the traps of a hunter, which cast their own spell once an enemy comes near.
 *
 * <p>Changes when: a trap is laid or goes off in another way. Traps of the world itself are in {@code WorldTraps}.
 * <p>Works with: {@link SpellRules} (lays it and calls it every step), {@link SpellTransmitted} (puts the object
 * down), {@link SummonedObjects} (takes it away in time), {@link TriggeredSpells} (casts what is in it), {@link Procs}
 * (talents of the hunter).
 */
public final class Traps {
    /** SharedDefines.h GAMEOBJECT_TYPE_TRAP and its data fields. */
    private static final int TYPE_TRAP = 6;
    private static final int LOCK = 0;
    private static final int DIAMETER = 2;
    private static final int SPELL = 3;
    private static final int CHARGES = 4;
    private static final int COOLDOWN = 5;
    private static final int ARMING = 7;
    /** The lock of the traps of a hunter: for those the diameter is the radius. */
    private static final int HUNTER_LOCK = 12;
    private static final int ENTRAPMENT_ROOTS = 19185;
    private static final List<Rank> ENTRAPMENT = List.of(new Rank(19184, 8), new Rank(19387, 16), new Rank(19388, 25));
    /** CMaNGOS leaves what has no duration forever; here the ground is cleared after a while. */
    private static final int NO_DURATION_MS = 600_000;

    private record Rank(int spell, int chance) {
    }

    private static final class Trap {
        final GameObject object;
        final GameMap map;
        final Unit owner;
        final GameObjectTemplate kind;
        final long untilMs;
        long readyAtMs;
        int uses;

        Trap(GameObject object, GameMap map, Unit owner, GameObjectTemplate kind, long untilMs, long readyAtMs) {
            this.object = object;
            this.map = map;
            this.owner = owner;
            this.kind = kind;
            this.untilMs = untilMs;
            this.readyAtMs = readyAtMs;
        }
    }

    /** How the spell of a trap that a companion laid lands on {@code prey}. */
    @FunctionalInterface
    public interface Strike {
        void land(GameMap map, Creature owner, Unit prey, SpellInfo sp, SpellCastTargets at);
    }

    /** The world sets this one: threat and the kill of a companion are its business. */
    public Strike ofCompanion = (map, owner, prey, sp, at) -> { };
    private final List<Trap> traps = new ArrayList<>();

    /** Effects 104 and 105: whoever lays a second one loses the first. False without a world or without a template. */
    public boolean lay(SpellEngine e, Unit caster, SpellInfo sp, int slot, long nowMs) {
        GameObject before = caster.objectSlot(slot);
        if (template(e, sp) == null) {
            return false;
        }
        if (before != null) {
            Trap old = traps.stream().filter(t -> t.object == before).findFirst().orElse(null);
            if (old != null) {
                gone(old);
            } else {
                e.rules.objects.discard(before);
            }
        }
        GameObject go = put(e, caster, sp, nowMs);
        caster.setObjectSlot(slot, go);
        if (caster instanceof Player p) {
            p.setLastTotemCreated(slot, go.guid);
            Broadcaster.toPlayer(p, Opcodes.SMSG_TOTEM_CREATED, SpellMiscPackets.encodeTotemCreated(slot, go.guid, 0, 0));
        }
        return true;
    }

    /** Effect 76. */
    public boolean leave(SpellEngine e, Unit caster, SpellInfo sp, long nowMs) {
        if (template(e, sp) == null) {
            return false;
        }
        caster.setLastWildObject(put(e, caster, sp, nowMs));
        return true;
    }

    private static GameObjectTemplate template(SpellEngine e, SpellInfo sp) {
        return e.effectMap == null || e.objectMgr() == null ? null : e.objectMgr().gameObject(sp.misc());
    }

    private GameObject put(SpellEngine e, Unit caster, SpellInfo sp, long nowMs) {
        GameObjectTemplate kind = template(e, sp);
        Point at = e.rules.ground.aimed();
        GameObject go = SpellTransmitted.place(e, caster, sp.misc(), at == null ? caster.x : at.x(),
                at == null ? caster.y : at.y(), at == null ? caster.z : at.z());
        long until = nowMs + (sp.durationMs() > 0 ? sp.durationMs() : NO_DURATION_MS);
        if (kind.type == TYPE_TRAP && Procs.character(caster) != null) {
            long arming = caster.inCombat ? kind.data[ARMING] * 1000L : 0;
            go.ownTrap = true;
            traps.add(new Trap(go, e.effectMap, caster, kind, until, nowMs + arming));
        } else {
            e.rules.objects.keep(go, e.effectMap, until);
        }
        return go;
    }

    void update(SpellEngine e, long nowMs) {
        for (Trap trap : List.copyOf(traps)) {
            if (nowMs >= trap.untilMs || !present(trap)) {
                gone(trap);
            } else if (nowMs >= trap.readyAtMs && trap.owner.alive()) {
                spring(e, trap, nowMs);
            }
        }
    }

    private static boolean present(Trap trap) {
        return trap.owner instanceof Player p ? trap.map.players.get(p.guid) == p
                : trap.map.creatures.get(trap.owner.guid) == trap.owner;
    }

    private void spring(SpellEngine e, Trap trap, long nowMs) {
        SpellInfo sp = e.info(trap.kind.data[SPELL]);
        if (sp == null) {
            return;
        }
        float radius = trap.kind.data[DIAMETER] / (trap.kind.data[LOCK] == HUNTER_LOCK ? 1f : 2f);
        Point at = new Point(trap.object.x, trap.object.y, trap.object.z);
        Optional<Unit> prey = e.rules.area.foes(e, trap.map, trap.owner, sp, at, radius).stream()
                .min(Comparator.comparingDouble(u -> u.distance2d(trap.object)));
        if (prey.isEmpty()) {
            return;
        }
        trap.readyAtMs = nowMs + trap.kind.data[COOLDOWN] * 1000L;
        GameObjectUse.sendCustomAnim((op, payload) -> Broadcaster.nearbyAndSelf(trap.map, trap.owner, GameMap.VISIBILITY,
                op, payload), trap.object.guid, 0);
        GameMap before = e.effectMap;
        e.effectMap = trap.map;
        try {
            e.rules.area.from(at, () -> strike(e, trap, prey.get(), sp, aimed(at), nowMs));
            entrap(e, trap, prey.get(), nowMs);
        } finally {
            e.effectMap = before;
        }
        trap.uses++;
        if (trap.kind.data[CHARGES] > 0 && trap.uses >= trap.kind.data[CHARGES]) {
            gone(trap);
        }
    }

    private void strike(SpellEngine e, Trap trap, Unit prey, SpellInfo sp, SpellCastTargets at, long nowMs) {
        if (trap.owner instanceof Player hunter) {
            TriggeredSpells.around(e, hunter, trap.map, prey, sp, at, nowMs);
        } else {
            ofCompanion.land(trap.map, (Creature) trap.owner, prey, sp, at);
        }
    }

    /** PROC_FLAG_ON_TRAP_ACTIVATION: the talent roots whoever set off a trap of the hunter. */
    private void entrap(SpellEngine e, Trap trap, Unit prey, long nowMs) {
        if (trap.kind.data[LOCK] != HUNTER_LOCK || !prey.alive() || e.info(ENTRAPMENT_ROOTS) == null) {
            return;
        }
        int chance = ENTRAPMENT.stream().filter(rank -> Procs.character(trap.owner).spells.contains(rank.spell()))
                .mapToInt(Rank::chance).max().orElse(0);
        if (e.missRoll.getAsDouble() * 100 < chance) {
            strike(e, trap, prey, e.info(ENTRAPMENT_ROOTS), aimed(new Point(prey.x, prey.y, prey.z)), nowMs);
        }
    }

    private static SpellCastTargets aimed(Point at) {
        SpellCastTargets targets = new SpellCastTargets();
        targets.dest(at.x(), at.y(), at.z());
        return targets;
    }

    private void gone(Trap trap) {
        traps.remove(trap);
        for (int slot = 0; slot < Unit.MAX_OBJECT_SLOT; slot++) {
            if (trap.owner.objectSlot(slot) == trap.object) {
                trap.owner.setObjectSlot(slot, null);
            }
        }
        SummonedObjects.vanish(trap.map, trap.object);
    }
}
