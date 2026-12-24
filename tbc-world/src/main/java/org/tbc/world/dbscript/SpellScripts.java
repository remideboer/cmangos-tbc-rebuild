package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellDestinations;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.CombatLeaveService;
import org.tbc.world.world.PetCombat;
import org.tbc.world.world.SpellHits;
import org.tbc.world.world.World;

/** Spell::EffectDummy / EffectScriptEffect without a script of its own, and Spell::EffectSendEvent. */
public final class SpellScripts implements SpellRules.ScriptStart {
    private final World world;

    public SpellScripts(World world) {
        this.world = world;
        world.spells.rules.area.sight = (x, y, z, unit) ->
                world.surfaces().lineOfSight().clear(unit.mapId, x, y, z, unit.x, unit.y, unit.z);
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
    public void struck(Player caster, Creature target, int before, int spellId) {
        SpellHits.struck(world, mapOf(caster), caster, target, before, spellId);
    }

    @Override
    public void teleport(Player who, SpellDestinations.Place to) {
        world.teleport(who, to.map(), to.x(), to.y(), to.z(), to.o());
    }

    private void start(int type, Unit caster, Unit target, int id) {
        if (caster != null && !world.objectMgr.dbScriptStore.scriptsFor(type, id).isEmpty()) {
            DbScripts.start(world, mapOf(caster), type, id, caster, target);
        }
    }

    private GameMap mapOf(Unit u) {
        if (u instanceof Player p) {
            return world.map(p.mapId, p.instanceId);
        }
        for (GameMap m : world.maps()) {
            if (m.creatures.get(u.guid) == u) {
                return m;
            }
        }
        return null;
    }
}
