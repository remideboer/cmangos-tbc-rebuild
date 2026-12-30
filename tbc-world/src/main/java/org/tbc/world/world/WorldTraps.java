package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.ArmedTrap;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.spell.SummonedObjects;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Traps that belong to the world or to a creature (GameObject::Update and Use for GAMEOBJECT_TYPE_TRAP): the flames of
 * a campfire, eggs that hatch, a rune that takes you somewhere, the snake in a flower. Those of a hunter are in
 * {@link org.tbc.world.spell.Traps}.
 *
 * <p>Changes when: a trap of the world springs in another way, or by somebody else.
 * <p>Works with: {@link CreatureTickService} (calls it every tick), {@link ArmedTrap} (a trap that waits),
 * {@link AreaTargets} (who steps on it), {@link GameObjectUse} (traps that go off by use), {@link SpellEngine} (casts
 * what is in it).
 */
public final class WorldTraps {
    private static final int DIAMETER = 2;
    private static final int SPELL = 3;
    private static final int CHARGES = 4;
    private static final int COOLDOWN = 5;
    /** Without a diameter only a cooldown of three seconds makes a trap wait for somebody: the buffs of a battleground. */
    private static final int WAITS = 3;
    private static final int DEFAULT_COOLDOWN = 4;
    /** Hostile to every player: for a trap without a faction. */
    private static final int MONSTER = 14;
    private static final int DREAMING_GLORY = 28698;
    private static final int DREAMING_GLORY_POLLEN = 28694;
    private static final int NETHERBLOOM = 28702;
    private static final int NETHERBLOOM_POLLEN = 28703;
    private static final int NETHERBLOOM_KINDS = 5;
    private static final int NIGHTMARE_VINE = 28720;
    private static final int NIGHTMARE_POLLEN = 28721;
    private static final int POLLEN_CHANCE = 25;
    /** The object is the caster of what hurts and of what appears; the rest somebody casts who steps on it. */
    private static final Set<Integer> BY_THE_TRAP = Set.of(SpellEngine.EFFECT_SCHOOL_DAMAGE,
            SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE, SpellEngine.EFFECT_SUMMON, SpellEngine.EFFECT_SUMMON_OBJECT_WILD);

    private WorldTraps() {
    }

    /** Once per world step for every map. */
    static void update(World world, GameMap map) {
        for (GameObject go = map.newObjects.poll(); go != null; go = map.newObjects.poll()) {
            arm(world, map, go);
        }
        for (ArmedTrap trap : List.copyOf(map.traps)) {
            if (map.gameObjects.get(trap.host.guid) != trap.host) {
                map.traps.remove(trap);
            } else if (!trap.host.spawned) {
                trap.uses = 0;
                trap.host.touchedBy = 0;
            } else {
                watch(world, map, trap);
            }
        }
    }

    private static void arm(World world, GameMap map, GameObject go) {
        GameObjectTemplate kind = world.objectMgr.gameObject(go.entry);
        if (kind == null || go.ownTrap) {
            return;
        }
        boolean linked = kind.type != GameObjectUse.TYPE_TRAP;
        int entry = linked ? linkedTrap(kind) : go.entry;
        GameObjectTemplate trap = world.objectMgr.gameObject(entry);
        if (trap != null && trap.type == GameObjectUse.TYPE_TRAP && trap.data[SPELL] != 0
                && (linked || reach(trap) > 0)) {
            map.traps.add(new ArmedTrap(go, entry, linked));
        }
    }

    /** GameObjectInfo::GetLinkedGameObjectEntry. */
    private static int linkedTrap(GameObjectTemplate t) {
        return switch (t.type) {
            case GameObjectUse.TYPE_BUTTON -> t.data[3];
            case GameObjectUse.TYPE_CHEST -> t.data[7];
            case GameObjectUse.TYPE_SPELL_FOCUS -> t.data[2];
            case GameObjectUse.TYPE_GOOBER -> t.data[12];
            default -> 0;
        };
    }

    /** GameObject::Use of a trap: somebody disturbs it on purpose. It has to be ready again. */
    public static void use(World world, GameMap map, GameObject go, Unit user) {
        GameObjectTemplate kind = world.objectMgr.gameObject(go.entry);
        if (kind == null || kind.type != GameObjectUse.TYPE_TRAP) {
            return;
        }
        ArmedTrap trap = map.traps.stream().filter(t -> t.host == go && !t.linked).findFirst().orElse(null);
        if (trap == null) {
            trap = new ArmedTrap(go, go.entry, false);
            map.traps.add(trap);
        }
        if (world.nowMs() >= trap.readyAtMs) {
            spring(world, map, trap, kind, user);
        }
    }

    private static float reach(GameObjectTemplate trap) {
        return trap.data[DIAMETER] > 0 ? trap.data[DIAMETER] / 2f : trap.data[COOLDOWN] == WAITS ? WAITS : 0f;
    }

    private static void watch(World world, GameMap map, ArmedTrap trap) {
        GameObjectTemplate kind = world.objectMgr.gameObject(trap.entry);
        Unit user = trap.linked && trap.host.touchedBy != 0 ? map.players.get(trap.host.touchedBy) : null;
        trap.host.touchedBy = 0;
        if (kind.data[CHARGES] > 0 && trap.uses >= kind.data[CHARGES]) {
            return;
        }
        float reach = reach(kind);
        if (user == null && reach > 0 && world.nowMs() >= trap.readyAtMs
                && (trap.linked || trap.host.state == GameObjectUse.STATE_READY) && inSight(map, trap.host)) {
            Creature body = body(trap, kind, 1);
            user = map.players.values().stream().flatMap(p -> Stream.of(p, PetSpells.bodyOf(p))).filter(Objects::nonNull)
                    .filter(u -> near(world, map, body, u, reach) && triggers(world, body, u, kind.trigger))
                    .min(Comparator.comparingDouble(body::distance3d)).orElse(null);
        }
        if (user != null) {
            spring(world, map, trap, kind, user);
        }
    }

    /** Thousands of fires burn where nobody is: only one with a player around gets any further. */
    private static boolean inSight(GameMap map, GameObject go) {
        for (Player p : map.players.values()) {
            float dx = p.x - go.x;
            float dy = p.y - go.y;
            if (dx * dx + dy * dy < GameMap.VISIBILITY * GameMap.VISIBILITY) {
                return true;
            }
        }
        return false;
    }

    private static boolean near(World world, GameMap map, Creature body, Unit u, float reach) {
        return u.alive() && u.mapId == map.mapId
                && body.distance3d(u) < reach + u.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH)
                && !(u instanceof Player p && (p.gmMode || p.ghost || p.taxiPath != 0))
                && world.spells.rules.area.sight.clear(body.x, body.y, body.z, u);
    }

    private static boolean triggers(World world, Creature body, Unit u, int by) {
        return by == GameObjectTemplate.TRIGGER_ALL
                || world.factions.isFriend(body, u) == (by == GameObjectTemplate.TRIGGER_FRIENDS);
    }

    /** Somebody to cast the spell in the name of the object. It is on no map, so nobody can hate it. */
    private static Creature body(ArmedTrap trap, GameObjectTemplate kind, int level) {
        GameObject host = trap.host;
        Creature body = new Creature();
        body.guid = host.guid;
        body.applyTemplate(0, kind.name, 0, host.faction != 0 ? host.faction : kind.faction != 0 ? kind.faction : MONSTER,
                1, level);
        body.mapId = host.mapId;
        body.relocate(host.x, host.y, host.z, host.o);
        return body;
    }

    private static void spring(World world, GameMap map, ArmedTrap trap, GameObjectTemplate kind, Unit user) {
        SpellInfo sp = world.spells.info(surprise(user, kind.data[SPELL]));
        trap.readyAtMs = world.nowMs() + (kind.data[COOLDOWN] > 0 ? kind.data[COOLDOWN] : DEFAULT_COOLDOWN) * 1000L;
        trap.uses++;
        if (sp != null) {
            cast(world, map, trap, kind, user, sp);
        }
        if (kind.animates && !trap.linked) {
            GameObjectUse.sendCustomAnim((op, payload) -> map.nearbyPlayers(body(trap, kind, 1), GameMap.VISIBILITY)
                    .forEach(p -> Broadcaster.toPlayer(p, op, payload)), trap.host.guid, 0);
        }
        if (!trap.linked && kind.data[CHARGES] > 0 && trap.uses >= kind.data[CHARGES]) {
            spent(world, map, trap.host);
        }
    }

    /** Spell::EffectScriptEffect: the pollen of three flowers of Outland. The spell that is cast then, 0 for none. */
    private static int surprise(Unit user, int spell) {
        return switch (spell) {
            case DREAMING_GLORY -> DREAMING_GLORY_POLLEN;
            case NETHERBLOOM -> IntStream.range(0, NETHERBLOOM_KINDS).anyMatch(i -> user.hasAura(NETHERBLOOM_POLLEN + i))
                    || !lucky() ? 0 : NETHERBLOOM_POLLEN + ThreadLocalRandom.current().nextInt(NETHERBLOOM_KINDS);
            case NIGHTMARE_VINE -> lucky() ? NIGHTMARE_POLLEN : 0;
            default -> spell;
        };
    }

    private static boolean lucky() {
        return ThreadLocalRandom.current().nextInt(100) < POLLEN_CHANCE;
    }

    private static void cast(World world, GameMap map, ArmedTrap trap, GameObjectTemplate kind, Unit user, SpellInfo sp) {
        Unit caster = BY_THE_TRAP.contains(sp.effect()) || world.spells.rules.area.covers(sp.id())
                ? body(trap, kind, user.level) : user;
        // Fire hurts players only, and by itself: the spell is for the eye.
        List<AreaTargets.Hit> burnt = sp.effect() != SpellEngine.EFFECT_ENVIRONMENTAL_DAMAGE ? List.of()
                : world.spells.rules.area.of(world.spells, map, caster, user, sp, SpellCastTargets.unit(user.guid));
        CreatureCasts.triggered(world, map, caster, user, sp);
        burnt.stream().filter(hit -> !hit.silent()).map(AreaTargets.Hit::unit).filter(Player.class::isInstance)
                .forEach(p -> EnvironmentalDamage.burn(world, (Player) p, trap.host.guid, sp));
    }

    /** One of the database comes back; what a spell laid down does not. */
    private static void spent(World world, GameMap map, GameObject go) {
        if (go.getGuid(UpdateFields.OBJECT_FIELD_CREATED_BY) != 0) {
            world.spells.rules.objects.discard(go);
            return;
        }
        go.spawned = false;
        go.respawnAtMs = world.nowMs() + Math.max(1, go.respawnDelayMs);
        WowBuffer guid = new WowBuffer(8);
        guid.putU64(go.guid);
        for (Player p : map.players.values()) {
            if (p.session != null) {
                p.session.destroyObject(go.guid, guid.array());
            }
        }
    }
}
