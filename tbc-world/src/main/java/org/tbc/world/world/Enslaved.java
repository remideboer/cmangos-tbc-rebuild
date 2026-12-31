package org.tbc.world.world;

import org.tbc.world.combat.AttackEnd;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.Enslaving;

/**
 * Unit::TakeCharmOf, Unit::TakePossessOf and Unit::Uncharm for a creature of the world under a player, such as a demon
 * under Enslave Demon. It has the bar of a pet and the PetAI of {@link StockPets} until the spell ends; then it is an
 * enemy again. Under Mind Control the player also moves it, and it does nothing by itself.
 *
 * <p>Changes when: a creature under control does something else than a pet, or is let go in another way.
 * <p>Works with: {@link StockPets} (its AI meanwhile), {@link Enslaving} (whether the spell may take it),
 * {@link PetHandler} (the bar), {@link CrowdControl} (takes off what held it), {@link EvadeService} (sends it home
 * afterwards).
 */
final class Enslaved {
    private static final int[] SIDE = {UpdateFields.UNIT_FIELD_CHARMEDBY, UpdateFields.UNIT_FIELD_CHARMEDBY + 1,
            UpdateFields.UNIT_FIELD_TARGET, UpdateFields.UNIT_FIELD_TARGET + 1, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE,
            UpdateFields.UNIT_FIELD_FLAGS};

    private Enslaved() {
    }

    /** Once per step: a spell that took hold, and one that is over. */
    static void attend(World world, Player owner) {
        GameMap map = world.map(owner.mapId, owner.instanceId);
        if (owner.pet != null && owner.pet.enslaved) {
            Creature body = (Creature) owner.pet.asUnit();
            boolean near = !owner.teleportPending && map.creatures.get(body.guid) == body
                    && body.distance2d(owner) <= GameMap.VISIBILITY;
            if (!near || !owner.alive() || !body.alive() || Enslaving.spellOn(world.spells, owner, body) == 0) {
                free(world, owner);
            }
        }
        Creature next = map.creatures.get(owner.charms.charmGuid());
        if (next != null && (owner.pet == null || !owner.pet.enslaved) && !next.playerControlledPet && next.alive()
                && owner.alive() && owner.companion == null && Enslaving.spellOn(world.spells, owner, next) != 0) {
            take(world, map, owner, next);
        }
    }

    private static void take(World world, GameMap map, Player owner, Creature body) {
        StockPets.stepAside(world, owner);
        CrowdControl.release(world, map, body);
        long fought = body.victim;
        if (owner.victim == body.guid) {
            AttackEnd.force(owner, Broadcaster.nearbyAndSelfSink(map, owner, GameMap.VISIBILITY));
            world.combat.stopAttack(owner);
        }
        NpcCastBar.stop(world, map, body);
        body.motion.moveIdle();
        body.threatManager.reset();
        body.threat = 0;
        body.victim = 0;
        body.inCombat = false;
        body.evading = false;
        body.setGuid(UpdateFields.UNIT_FIELD_TARGET, 0L);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_IN_COMBAT);
        body.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, owner.guid);
        body.setFaction(owner.faction);
        body.playerControlledPet = true;
        map.controls(body);

        Pet pet = owner.charms.steers(body.guid) ? world.spells.rules.petSpells.possessed(world.spells, body)
                : world.spells.rules.petSpells.charmed(world.spells, body);
        pet.bindBody(body);
        owner.pet = pet;
        owner.setGuid(UpdateFields.UNIT_FIELD_CHARM, body.guid);
        if (fought != 0) {
            Broadcaster.nearby(map, body, GameMap.VISIBILITY, Opcodes.SMSG_ATTACKSTOP,
                    CombatPackets.encodeAttackStop(body.guid, fought, false));
        }
        Broadcaster.fields(map, body, SIDE);
        Broadcaster.ownValues(owner, UpdateFields.UNIT_FIELD_CHARM, UpdateFields.UNIT_FIELD_CHARM + 1);
        Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_SPELLS, PetHandler.encodeBarPublic(pet));
    }

    /** The control is over, for whatever reason. A living creature goes for the one who held it, or else home. */
    static void free(World world, Player owner) {
        Pet pet = owner.pet;
        Creature body = (Creature) pet.asUnit();
        GameMap map = world.maps.all().stream().filter(m -> m.creatures.get(body.guid) == body).findFirst().orElse(null);
        Enslaving.letGo(world.spells, owner, pet);
        owner.pet = owner.waitingPet;
        owner.waitingPet = null;
        owner.setGuid(UpdateFields.UNIT_FIELD_CHARM, 0L);
        Broadcaster.ownValues(owner, UpdateFields.UNIT_FIELD_CHARM, UpdateFields.UNIT_FIELD_CHARM + 1);
        // The client hides the bar of a creature that it already forgot only when it is told so.
        Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_SPELLS, new byte[8]);
        world.spells.rules.petPassives.takeOff(world.spells, pet, body);

        body.playerControlledPet = false;
        body.setGuid(UpdateFields.UNIT_FIELD_CHARMEDBY, 0L);
        body.restoreOriginalFaction();
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & ~Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        if (map == null) {
            return;
        }
        map.controls(body);
        if (body.alive()) {
            NpcCastBar.stop(world, map, body);
            body.victim = 0;
            body.inCombat = false;
            body.motion.moveIdle();
        }
        Broadcaster.fields(map, body, SIDE);
        if (!body.alive()) {
            return;
        }
        if (owner.alive() && !owner.teleportPending && map == world.map(owner.mapId, owner.instanceId)
                && body.distance2d(owner) <= GameMap.VISIBILITY) {
            EngageService.creatureStarts(world, body, owner);
            body.threatManager.add(owner, body.maxHealth());
        } else {
            EvadeService.enterEvadeMode(world, map, body, new CreatureCasts(world, map));
        }
    }
}
