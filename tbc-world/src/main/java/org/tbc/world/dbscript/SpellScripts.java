package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LeapPath;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.spell.CastSight;
import org.tbc.world.spell.SpellDestinations;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.CombatLeaveService;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.PetCombat;
import org.tbc.world.world.CompanionBlows;
import org.tbc.world.world.SharedDamage;
import org.tbc.world.world.SpellHits;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

/**
 * Spell::EffectDummy / EffectScriptEffect without a script of its own, and Spell::EffectSendEvent.
 *
 * <p>Changes when: a spell needs another script from the database, or one from the server itself.
 * <p>Works with: {@link SpellRules} (calls it when a spell has a dummy or script effect), {@link DbScriptStore}
 * (scripts by spell and event), {@link LeapPath} (where a Blink ends), {@link SpellHits} and {@link CreatureCasts}
 * (creatures that answer the spell).
 */
public final class SpellScripts implements SpellRules.ScriptStart {
    private final World world;

    public SpellScripts(World world) {
        this.world = world;
        world.spells.rules.area.sight = (x, y, z, unit) ->
                world.surfaces().lineOfSight().clear(unit.mapId, x, y, z, unit.x, unit.y, unit.z);
        world.spells.rules.sight.eyes = new Eyes(world);
        world.objectMgr.questBook.conditions = (p, id) -> DbScripts.met(world, world.map(p.mapId, p.instanceId), id, p, p);
        world.objectMgr.questBook.activeEvent = world.events::isActive;
        world.spells.rules.fishing.waters = new FishingWaters(world);
    }

    @Override
    public void spell(Unit caster, Unit target, int spellId) {
        start(DbScriptStore.SPELL, caster, target, spellId);
    }

    @Override
    public void event(Unit caster, Unit target, int eventId) {
        start(DbScriptStore.EVENT, caster, target, eventId);
    }

    @Override
    public void petStrike(Player owner, int spellId) {
        PetCombat.strikeVictim(world, owner, spellId);
    }

    @Override
    public void leaveFight(Player unit) {
        CombatLeaveService.forget(world, unit);
    }

    @Override
    public void struck(Unit caster, Creature target, int before, int spellId) {
        if (caster instanceof Player p) {
            SpellHits.struck(world, mapOf(p), p, target, before, spellId);
        } else if (caster instanceof Creature body) {
            CompanionBlows.alsoStruck(world, body, target, before);
        }
    }

    @Override
    public boolean shared(Unit victim, Unit bearer, int spellId, int damage, int schoolMask) {
        return SharedDamage.land(world, mapOf(victim), victim, bearer, spellId, damage, schoolMask);
    }

    @Override
    public void questCast(Player caster, GameMap map, Entity target, int spellId) {
        for (Player p : PlayerCommands.credited(map, caster, target, true)) {
            world.content.spellCastCredit(p, map, target, spellId, p == caster, Broadcaster.sink(p));
        }
    }

    @Override
    public void questKill(Player who, int creature) {
        PlayerCommands.killCredit(world, mapOf(who), who, creature, null, true);
    }

    @Override
    public void despawn(GameMap map, Creature c, int delayMs) {
        SpawnCommands.forcedDespawn(world, map, c, delayMs);
    }

    @Override
    public void activate(GameMap map, Unit caster, GameObject go, int action) {
        ObjectActions.run(world, map, caster, go, action);
    }

    @Override
    public boolean worksHere(Player caster, int spellId) {
        return AreaSpells.allowed(world, caster, spellId);
    }

    @Override
    public void questEvent(Player who, int quest, boolean ok) {
        world.content.scriptedQuests.decide(who, mapOf(who), quest, ok, Broadcaster.sink(who));
    }

    @Override
    public void answer(GameMap map, Creature owner, Unit target, int spellId) {
        CreatureCasts.answer(world, map, owner, target, spellId);
    }

    @Override
    public void felled(GameMap map, Creature killer, Unit victim) {
        CreatureCasts.felled(world, map, killer, victim);
    }

    @Override
    public void teleport(Unit who, SpellDestinations.Place to) {
        if (who instanceof Player p) {
            Teleports.teleport(world, p, to.map(), to.x(), to.y(), to.z(), to.o());
        } else if (who instanceof Creature c && !c.playerControlledPet && c.mapId == to.map()) {
            MoveCommands.teleport(world, mapOf(c), c, to.x(), to.y(), to.z(), to.o());
        }
    }

    @Override
    public SpellDestinations.Place leapEnd(Unit who, float angle, float yards) {
        LeapPath.Spot end = LeapPath.end(new Surroundings(world, who.mapId), new LeapPath.Spot(who.x, who.y, who.z),
                angle, yards);
        return new SpellDestinations.Place(who.mapId, end.x(), end.y(), end.z(), who.o);
    }

    private record Eyes(World world) implements CastSight.Eyes {
        /** Spell::CheckRange looks at one yard above the spot. */
        private static final float LOWER = LineOfSight.DEFAULT_COLLISION_HEIGHT - 1f;

        @Override
        public boolean unit(Unit from, Unit to) {
            return world.surfaces().lineOfSight().clear(from, to);
        }

        @Override
        public boolean ground(Unit from, float x, float y, float z) {
            return world.surfaces().lineOfSight().clearMove(from.mapId, from.x, from.y, from.z, x, y, z - LOWER);
        }
    }

    private record Surroundings(World world, int mapId) implements LeapPath.Ground {
        /** Map::GetHitPosition looks 1.5 yards above the feet, {@link LineOfSight#clearMove} at the height of the head. */
        private static final float LOWER = LineOfSight.DEFAULT_COLLISION_HEIGHT - 1.5f;

        @Override
        public float floor(float x, float y, float z, float range) {
            return world.surfaces().floorInRange(mapId, x, y, z, range);
        }

        @Override
        public float water(float x, float y) {
            return world.terrain.water(mapId, x, y);
        }

        @Override
        public boolean clear(LeapPath.Spot from, LeapPath.Spot to) {
            return world.surfaces().lineOfSight().clearMove(mapId, from.x(), from.y(), from.z() - LOWER,
                    to.x(), to.y(), to.z() - LOWER);
        }
    }

    private void start(int type, Unit caster, Unit target, int id) {
        if (caster != null && !world.objectMgr.dbScriptStore.scriptsFor(type, id).isEmpty()) {
            DbScripts.start(world, mapOf(caster), type, id, caster, target);
        }
    }

    @Override
    public GameMap mapOf(Unit u) {
        if (u instanceof Player p) {
            return world.map(p.mapId, p.instanceId);
        }
        for (GameMap m : world.maps.all()) {
            if (m.creatures.get(u.guid) == u) {
                return m;
            }
        }
        return null;
    }
}
