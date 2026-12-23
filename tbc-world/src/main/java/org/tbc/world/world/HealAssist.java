package org.tbc.world.world;

import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.Arrays;
import java.util.List;

/**
 * CMaNGOS HostileRefManager::threatAssist: the enemies that hate the healed unit share the threat of the heal.
 * Only players and what they control raise it: enemies that heal each other have no list to appear on.
 */
final class HealAssist {
    /** 0 = healing companions stay unnoticed, as they were before heals raised threat. */
    static final String COMPANIONS = "Companion.HealThreat";
    private static final int CROWD_CONTROLLED = Unit.UNIT_FLAG_CONFUSED | Unit.UNIT_FLAG_FLEEING | Unit.UNIT_FLAG_STUNNED;

    private HealAssist() {
    }

    static void assist(World world, Unit healer, Unit healed, float threat) {
        boolean playerSide = healer instanceof Player p ? !p.gmMode
                : healer instanceof Creature c && (c.pet || c.playerControlledPet);
        GameMap m = playerSide && healer.alive() ? world.mapOf(healed) : null;
        if (m == null) {
            return;
        }
        Player owner = healer instanceof Creature body ? ownerOf(m, body) : null;
        if (owner != null && world.conf != null && !world.conf.getBool(COMPANIONS, true) && companion(owner, healer)) {
            return;
        }
        List<Creature> foes = m.nearbyCreatures(healed, GameMap.VISIBILITY).stream()
                .filter(c -> c != healer && c.inCombat && !c.evading && hates(c, healed))
                .filter(c -> (c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & CROWD_CONTROLLED) == 0)
                .filter(c -> Relations.canAttack(c, healer, world.factions))
                .toList();
        for (Creature c : foes) {
            hate(world, c, healer, healed, owner, threat / foes.size());
        }
    }

    /** An enemy that walked up to its victim and has not been hurt yet has a victim, but no threat list. */
    private static boolean hates(Creature c, Unit healed) {
        return c.victim == healed.guid || c.threatManager.contains(healed.guid);
    }

    private static void hate(World world, Creature c, Unit healer, Unit healed, Player owner, float threat) {
        if (!c.threatManager.contains(healed.guid)) {
            c.threatManager.add(healed, 0f);
        }
        c.threatManager.add(healer, threat, owner);
        if (threat <= 0f) {
            return;
        }
        Player fighter = healer instanceof Player p ? p : owner;
        world.combat.setInCombatWith(fighter, c);
        long next = c.threatManager.nextVictim(c, healer);
        if (next != 0L && !c.stunnedOrConfused()) {
            // VictimFollow turns it around and tells the clients.
            c.victim = next;
        }
    }

    private static boolean companion(Player owner, Unit body) {
        return Arrays.stream(owner.companions).anyMatch(c -> c != null && c.worldBody() == body);
    }

    private static Player ownerOf(GameMap m, Creature body) {
        long guid = body.getGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY);
        return m.players.get(guid);
    }
}
