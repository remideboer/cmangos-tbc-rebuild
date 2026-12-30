package org.tbc.world.companion;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.map.LineOfSight;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.world.World;

/**
 * Finds the enemy that a companion fights: the one its owner fights, or one that attacks the party. Also says whether
 * the companion may go after it.
 *
 * <p>Changes when: the rule for who becomes an enemy of a companion changes. An order of the owner goes first, see
 * {@link CompanionOrders}.
 */
public final class CompanionTargets {
    /**
     * Default prey is whoever the played character is attacking. A victim that was not copied from
     * that character is an attack or spell order and stays until Follow, Stay, or Passive.
     * Stay does not chase the owner victim. Defensive and aggressive answer a nearby creature
     * that is hitting the owner, a party member, or a companion body (PetAI AttackedBy).
     */
    static long assistTarget(World world, Player owner) {
        Pet pet = owner.pet;
        if (pet.reactState == PetHandlerBar.REACT_PASSIVE) {
            return 0;
        }
        if (pet.holdAssistGuid != 0) {
            if (owner.foeGuid() == pet.holdAssistGuid) {
                return 0;
            }
            pet.holdAssistGuid = 0;
        }
        if (pet.victim != 0 && pet.victim != pet.assistVictim) {
            return pet.victim;
        }
        if (pet.commandState != PetHandlerBar.COMMAND_STAY && owner.foeGuid() != 0) {
            return owner.foeGuid();
        }
        return attackerOfParty(world, owner);
    }

    /** First nearby hostile whose current swing target is the owner, a group member, or a companion. */
    private static long attackerOfParty(World world, Player owner) {
        if (world == null || owner == null) {
            return 0;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        long hit = attackerNear(map, owner, owner);
        if (hit != 0) {
            return hit;
        }
        if (owner.companions == null) {
            return 0;
        }
        for (Companion companion : owner.companions) {
            if (companion == null || companion.worldBody() == null || !companion.worldBody().alive()) {
                continue;
            }
            hit = attackerNear(map, companion.worldBody(), owner);
            if (hit != 0) {
                return hit;
            }
        }
        Creature pet = PetSpells.bodyOf(owner);
        return pet == null || !pet.alive() ? 0 : attackerNear(map, pet, owner);
    }

    private static long attackerNear(GameMap map, Unit around, Player owner) {
        for (Creature creature : map.nearbyCreatures(around, CompanionHealPolicy.HOSTILE_SCAN_YARDS)) {
            if (creature == null || creature.evading || creature.playsDead || creature.pet
                    || creature.playerControlledPet) {
                continue;
            }
            if (creature.victim != 0 && defends(owner, creature.victim)) {
                return creature.guid;
            }
        }
        return 0;
    }

    static boolean defends(Player owner, long victimGuid) {
        if (victimGuid == owner.guid || owner.controlledPet() != null && owner.controlledPet().guid == victimGuid) {
            return true;
        }
        if (owner.companions != null) {
            for (Companion companion : owner.companions) {
                if (companion != null && companion.worldBody() != null
                        && companion.worldBody().guid == victimGuid) {
                    return true;
                }
            }
        }
        if (owner.group == null) {
            return false;
        }
        for (Player member : owner.group.members) {
            if (member != null && member.guid == victimGuid) {
                return true;
            }
        }
        return false;
    }

    static boolean alivePrey(World world, Player owner, long guid) {
        if (guid == 0) {
            return false;
        }
        Creature c = world.map(owner.mapId, owner.instanceId).creatures.get(guid);
        return c != null && c.alive();
    }

    /** A floor or a same-storey wall is not a chase target. No vmap tree stays open. */
    static boolean mayChase(LineOfSight los, Creature body, Creature prey) {
        if (body == null || prey == null) {
            return false;
        }
        if (los == null) {
            return true;
        }
        return los.canEngage(body, prey);
    }

    static boolean isFriendlyCompanionTarget(Player owner, Creature body, Creature prey) {
        if (owner == null || prey == null) {
            return true;
        }
        if (body != null && prey.guid == body.guid) {
            return true;
        }
        if (owner.pet != null && prey.guid == owner.pet.guid
                || owner.controlledPet() != null && prey.guid == owner.controlledPet().guid) {
            return true;
        }
        return prey.guid == owner.guid;
    }

    static Unit resolveCastUnit(World world, Player owner, Creature body, long guid) {
        if (guid == 0) {
            return null;
        }
        if (body != null && body.guid == guid) {
            return body;
        }
        if (owner != null && owner.guid == guid) {
            return owner;
        }
        Player pl = world.maps.playerByGuid(guid);
        if (pl != null) {
            return pl;
        }
        return world.map(owner.mapId, owner.instanceId).creatures.get(guid);
    }

    private CompanionTargets() {
    }
}
