package org.tbc.world.spell;

import java.util.ArrayList;
import java.util.List;

import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * Who belongs to the party of a unit. The companions of a player stand in for GetPet, also without a group.
 *
 * <p>Changes when: it changes who counts as a member, such as another kind of companion.
 * <p>Works with: {@link AreaTargets}, {@code ChargeProcs} and {@link PartyAreaAuraUpdate} (ask it),
 * {@link CompanionService} (the companions of a player), {@link Group} (the players).
 */
public final class PartyMembers {
    private PartyMembers() {
    }

    /** Spell::FillRaidOrPartyTargets, before the range. A unit without a player is alone, or has its totem. */
    static List<Unit> of(Unit unit, boolean raid, GameMap map) {
        Player player = unit instanceof Player p ? p : ownerOf((Creature) unit, map);
        if (player == null) {
            return unit instanceof Creature c && c.totemOf != null ? List.of(c.totemOf, unit) : List.of(unit);
        }
        List<Unit> party = raid ? raid(player) : ownParty(player, unit);
        for (Unit member : List.copyOf(party)) {
            if (member instanceof Player p && p.controlledPet() != null) {
                addPartyUnit(party, map.creatures.get(p.controlledPet().guid));
            }
        }
        return party;
    }

    /** Everyone in the group or raid of {@code unit} with their companions, without pets. */
    public static List<Unit> raid(Unit unit, GameMap map) {
        Player player = unit instanceof Player p ? p : ownerOf((Creature) unit, map);
        return player == null ? List.of(unit) : raid(player);
    }

    private static List<Unit> raid(Player player) {
        List<Unit> party = new ArrayList<>();
        addPartyUnit(party, player);
        addCompanionBodies(party, player);
        if (player.group != null) {
            for (Player member : List.copyOf(player.group.members)) {
                addPartyUnit(party, member);
                addCompanionBodies(party, member);
            }
        }
        return party;
    }

    /** In a raid with companions the fifth and later ones are a party of their own, with their totems. */
    private static List<Unit> ownParty(Player owner, Unit unit) {
        Unit member = unit instanceof Creature c && c.totemOf != null ? c.totemOf : unit;
        if (!CompanionService.inSecondParty(owner, member)) {
            return withCompanions(owner);
        }
        List<Unit> party = new ArrayList<>();
        for (int slot = CompanionService.PARTY_SLOTS; slot < owner.companions.length; slot++) {
            if (owner.companions[slot] != null) {
                addPartyUnit(party, owner.companions[slot].worldBody());
            }
        }
        return party;
    }

    /** The player's own subgroup. */
    static List<Unit> withCompanions(Player owner) {
        ArrayList<Unit> party = new ArrayList<>();
        addPartyUnit(party, owner);
        for (int slot = 0; slot < CompanionService.PARTY_SLOTS; slot++) {
            if (owner.companions[slot] != null) {
                addPartyUnit(party, owner.companions[slot].worldBody());
            }
        }
        Group group = owner.group;
        if (group == null) {
            return party;
        }
        int subgroup = group.subgroups.getOrDefault(owner.guid, 0);
        for (Player member : group.members) {
            if (member == null || member == owner) {
                continue;
            }
            if (group.subgroups.getOrDefault(member.guid, 0) != subgroup) {
                continue;
            }
            addPartyUnit(party, member);
            addCompanionBodies(party, member);
        }
        return party;
    }

    private static void addCompanionBodies(List<Unit> party, Player player) {
        for (Companion c : player.companions) {
            if (c == null) {
                continue;
            }
            addPartyUnit(party, c.worldBody());
        }
    }

    private static void addPartyUnit(List<Unit> party, Unit unit) {
        if (unit != null && !party.contains(unit)) {
            party.add(unit);
        }
    }

    static Player ownerOf(Creature body, GameMap map) {
        long ownerGuid = body.masterGuid();
        if (ownerGuid == 0) {
            return null;
        }
        for (Player player : map.players()) {
            if (player.guid == ownerGuid) {
                return player;
            }
        }
        return null;
    }
}
