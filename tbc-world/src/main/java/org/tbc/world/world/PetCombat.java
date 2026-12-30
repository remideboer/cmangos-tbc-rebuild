package org.tbc.world.world;

import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.Helpless;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * The blows and spells of a pet or demon, and what the clients see of them: the attacker is the pet, not its owner
 * (CMaNGOS WorldObject::SendMessageToSet).
 *
 * <p>Changes when: a pet hits, casts or is shown in the combat log in another way. When it does so is decided in
 * {@link StockPets}.
 * <p>Works with: {@link StockPets} and {@code PetHandler} (give the order), {@link MeleeTable} (rolls the blow),
 * {@link MeleeAbility} (abilities such as Claw), {@link SpellEngine} (casts), {@link Broadcaster} (shows it).
 */
public final class PetCombat {
    private static final int INTIMIDATION = 19577;
    private static final int INTIMIDATION_STUNS = 24394;

    private PetCombat() {
    }

    public static Creature body(World world, Player owner, Pet pet) {
        if (world == null || owner == null || pet == null || pet.guid == 0) {
            return null;
        }
        Creature found = world.map(owner.mapId, owner.instanceId).creatures.get(pet.guid);
        if (found == null || (!found.playerControlledPet && !found.pet)) {
            return null;
        }
        return found;
    }

    public static void melee(World world, Player owner, Pet pet, Creature prey) {
        if (world == null || owner == null || pet == null || prey == null || !prey.alive()) {
            return;
        }
        Creature body = body(world, owner, pet);
        if (body != null && Helpless.cannotStrike(body)) {
            return;
        }
        Unit attacker = body;
        boolean wasAlive = prey.alive();
        MeleeTable.Result hit;
        if (body != null) {
            hit = world.combat.swing(body, prey, world.nowMs(),
                    new CreatureCasts(world, world.map(owner.mapId, owner.instanceId)));
            int swing = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
            body.meleeCooldownMs = swing > 0 ? swing : 2000;
            body.victim = prey.guid;
        } else {
            attacker = new Unit(UpdateFields.UNIT_END, Unit.TYPEID_UNIT);
            attacker.guid = pet.guid;
            int dmg = Math.max(1, (int) attacker.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE));
            prey.setHealth(Math.max(0, prey.health() - dmg));
            hit = new MeleeTable.Result(MeleeTable.Outcome.HIT, dmg, dmg);
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Unit source = body != null ? body : owner;
        Broadcaster.messageToSet(map, source, prey, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKERSTATEUPDATE,
                CombatPackets.encodeAttack(attacker, prey, hit), world.maps::playerByGuid);
        if (prey.alive()) {
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(prey, UpdateFields.UNIT_FIELD_HEALTH));
            Broadcaster.messageToSet(map, source, prey, GameMap.VISIBILITY, hp.opcode(), hp.payload(),
                    world.maps::playerByGuid);
        }
        if (body == null) {
            return;
        }
        if (hit.damage() > 0) {
            PlayerGuardians.struck(world, map, owner, body, hit.damage());
            prey.threatManager.ensurePetOwner(owner, body);
        }
        world.pullOrRetarget(body, prey, owner);
        if (hit.outcome() == MeleeTable.Outcome.CRIT) {
            critical(world, owner, body);
        }
        if (wasAlive && !prey.alive()) {
            world.onCreatureKilled(owner, prey);
            return;
        }
        if (hit.damage() > 0) {
            intimidate(world, owner, body, prey);
        }
        CompanionBlows.defended(world, map, body, prey, hit);
    }

    /** Frenzy and Ferocious Inspiration answer a critical hit of the pet. */
    private static void critical(World world, Player owner, Creature body) {
        if (owner.pet == null || owner.pet.guid != body.guid) {
            return;
        }
        int frenzy = world.spells.rules.petPassives.crit(world.spells, world.map(owner.mapId, owner.instanceId), owner,
                body, world.nowMs());
        if (frenzy != 0) {
            land(world, owner, owner.pet, frenzy, SpellCastTargets.unit(body.guid));
        }
    }

    /** Intimidation waits on the beast for its next blow. */
    private static void intimidate(World world, Player owner, Creature body, Creature prey) {
        if (body.hasAura(INTIMIDATION) && world.spells.catalog.info(INTIMIDATION_STUNS) != null) {
            PetSpells.used(world.spells, owner, body, INTIMIDATION);
            land(world, owner, owner.pet, INTIMIDATION_STUNS, SpellCastTargets.unit(prey.guid));
        }
    }

    public static void cast(World world, Player owner, Pet pet, int spellId, SpellCastTargets targets) {
        if (world == null || owner == null || pet == null || spellId == 0) {
            return;
        }
        SpellInfo sp = world.spells.catalog.info(spellId);
        if (sp == null) {
            return;
        }
        Creature body = body(world, owner, pet);
        Unit caster = body;
        if (caster == null) {
            caster = pet.asUnit();
        }
        Unit hit = resolve(world, owner, targets != null && targets.unitGuid != 0 ? targets.unitGuid : pet.guid);
        if (hit == null) {
            hit = caster;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Unit source = body != null ? body : owner;
        SpellCastTargets used = targets == null ? new SpellCastTargets() : targets;
        Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_START,
                SpellCastPackets.encodeStart(pet.guid, spellId, 0, sp.castTimeMs(), used), world.maps::playerByGuid);
        land(world, owner, pet, spellId, used);
    }

    /** What {@code spellId} does at the end of its cast bar. */
    static void land(World world, Player owner, Pet pet, int spellId, SpellCastTargets used) {
        SpellInfo sp = world.spells.catalog.info(spellId);
        Creature body = body(world, owner, pet);
        Unit caster = body != null ? body : pet.asUnit();
        long hitGuid = used.unitGuid != 0 ? used.unitGuid : pet.guid;
        Unit hit = resolve(world, owner, hitGuid);
        if (hit == null) {
            hit = caster;
            hitGuid = caster.guid;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Unit source = body != null ? body : owner;
        if (body != null && hit instanceof Creature prey && prey != body && MeleeAbility.covers(world.spells, sp)) {
            strike(world, owner, body, prey, sp, used);
            return;
        }
        MeleeAbility.Hit stopped = MeleeAbility.stopped(world.spells, caster, hit, sp);
        if (stopped != null) {
            Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(
                    pet.guid, hitGuid, spellId, world.nowMs(), used, stopped), world.maps::playerByGuid);
            Unit resisting = hit;
            MeleeAbility.publish(pet.guid, hit, sp, stopped, (op, payload) -> Broadcaster.messageToSet(
                    map, source, resisting, GameMap.VISIBILITY, op, payload, world.maps::playerByGuid));
            return;
        }
        world.spells.rules.resists.last(0);
        boolean wasAlive = hit.alive();
        var healsBefore = hit.heals.mark();
        world.spells.rules.traits.takeCrit();
        int applied = world.spells.apply(caster, hit, sp, world.nowMs());
        List<SpellInfo> more = Objects.requireNonNullElse(world.spells.catalog.extraEffectsOf(spellId), List.of());
        for (int i = 0; i < more.size(); i++) {
            Unit unit = world.spells.rules.auraTargets.unitFor(spellId, i + 1, caster, hit, null);
            if (unit.alive()) {
                world.spells.apply(caster, unit, more.get(i), world.nowMs());
            }
        }
        world.combat.threat.hit(caster, hit, sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE ? applied : 0, sp, true);
        world.combat.threat.landed(caster, hit, sp);
        Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, Opcodes.SMSG_SPELL_GO,
                SpellCastPackets.encodeGo(pet.guid, hitGuid, spellId, world.nowMs(), used), world.maps::playerByGuid);
        if (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE && applied > 0) {
            boolean crit = world.spells.rules.traits.takeCrit();
            Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                    MeleeAbility.encodeDamageLog(hitGuid, pet.guid, sp, applied,
                            world.spells.rules.resists.last(), crit), world.maps::playerByGuid);
            if (crit && body != null) {
                critical(world, owner, body);
            }
        } else {
            int healed = hit.heals.since(healsBefore);
            if (healed > 0) {
                Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, Opcodes.SMSG_SPELLHEALLOG,
                        SpellCastPackets.encodeHealLog(hitGuid, pet.guid, spellId, healed, hit.heals.critSince(healsBefore)),
                        world.maps::playerByGuid);
            }
        }
        if (hit.alive()) {
            var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(hit, UpdateFields.UNIT_FIELD_HEALTH));
            Broadcaster.messageToSet(map, source, hit, GameMap.VISIBILITY, hp.opcode(), hp.payload(),
                    world.maps::playerByGuid);
        }
        if (wasAlive && !hit.alive() && body != null && hit instanceof Creature prey) {
            world.onCreatureKilledBySpell(owner, prey);
        }
        if (hit.hasAura(spellId)) {
            int dur = sp.durationMs() > 0 ? sp.durationMs() : 0;
            Unit finalHit = hit;
            AuraSlots.sendApply(finalHit, caster, spellId, dur, dur, (op, payload) ->
                    Broadcaster.messageToSet(map, source, finalHit, GameMap.VISIBILITY, op, payload,
                            world.maps::playerByGuid));
        }
    }

    /** Kill Command: the pet hits whatever it is fighting; nothing happens when it fights nothing. */
    public static void strikeVictim(World world, Player owner, int spellId) {
        Creature body = body(world, owner, owner.pet);
        SpellInfo sp = world.spells.catalog.info(spellId);
        if (body == null || sp == null) {
            return;
        }
        Creature prey = world.map(owner.mapId, owner.instanceId).creatures
                .get(owner.pet.victim != 0 ? owner.pet.victim : body.victim);
        if (prey == null || !prey.alive()) {
            return;
        }
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = prey.guid;
        strike(world, owner, body, prey, sp, targets);
    }

    /** A weapon ability of the pet, with its own hit roll. The pet gets the threat, the owner the kill. */
    static void strike(World world, Player owner, Creature body, Creature prey, SpellInfo sp,
            SpellCastTargets targets) {
        GameMap map = world.map(owner.mapId, owner.instanceId);
        BiConsumer<Integer, byte[]> toSet = (op, payload) ->
                Broadcaster.messageToSet(map, body, prey, GameMap.VISIBILITY, op, payload, world.maps::playerByGuid);
        boolean wasAlive = prey.alive();
        MeleeAbility.Hit hit = MeleeAbility.strike(world.spells, body, prey, sp, world.nowMs());
        toSet.accept(Opcodes.SMSG_SPELL_GO,
                MeleeAbility.encodeGo(body.guid, prey.guid, sp.id(), world.nowMs(), targets, hit));
        MeleeAbility.publish(body.guid, prey, sp, hit, toSet);
        if (hit.crit()) {
            critical(world, owner, body);
        }
        prey.threatManager.add(body, world.combat.threat.ability(body, hit, sp), owner);
        world.pullOrRetarget(body, prey, owner);
        if (wasAlive && !prey.alive()) {
            world.onCreatureKilledBySpell(owner, prey);
        }
    }

    /** Stock controlled pet (not a custom companion body): CMaNGOS PetAI melee on the map pulse. */
    public static void tickControlled(World world, GameMap map, Creature body, int diff) {
        if (world == null || body == null) {
            return;
        }
        Player owner = world.maps.playerByGuid(body.masterGuid());
        if (owner == null) {
            return;
        }
        if (owner.companions != null) {
            for (int i = 0; i < owner.companions.length; i++) {
                if (owner.companions[i] != null && owner.companions[i].worldBody() == body) {
                    return;
                }
            }
        }
        if (owner.companion != null && owner.companion.worldBody() == body) {
            return;
        }
        if (CrowdControl.holdsPet(world, map, body, diff)) {
            return;
        }
        Pet pet = PlayerGuardians.of(owner, body);
        if (pet != null) {
            StockPets.tick(world, map, owner, pet, body, diff);
        }
    }

    private static Unit resolve(World world, Player owner, long guid) {
        if (guid == owner.guid) {
            return owner;
        }
        Player pl = world.maps.playerByGuid(guid);
        if (pl != null) {
            return pl;
        }
        return world.map(owner.mapId, owner.instanceId).creatures.get(guid);
    }
}
