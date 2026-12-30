package org.tbc.world.gm;

import org.tbc.world.combat.ThreatManager;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * {@code .threat}: the threat list of the selected enemy, highest first. Custom, read-only.
 * The 8606 client has no threat API, so the server prints it in chat.
 */
final class ThreatCommand {
    private ThreatCommand() {}

    static String handle(World world, Player p) {
        GameMap map = world.map(p.mapId, p.instanceId);
        Creature enemy = enemy(map, p);
        if (enemy == null) {
            return "Select an enemy first.";
        }
        ThreatManager threat = enemy.threatManager;
        List<Long> guids = threat.guids().stream()
                .sorted(Comparator.comparingDouble((Long guid) -> threat.threatOf(guid)).reversed()
                        .thenComparing(Comparator.naturalOrder()))
                .toList();
        if (!enemy.alive() || guids.isEmpty()) {
            return enemy.name + " has no threat list: it is not in combat.";
        }
        float highest = threat.highestThreat();
        StringBuilder out = new StringBuilder("Threat on ").append(enemy.name).append(':');
        int place = 1;
        for (long guid : guids) {
            float value = threat.threatOf(guid);
            int percent = highest > 0f ? (int) Math.floor(100.0 * value / highest) : 0;
            out.append(String.format(Locale.ROOT, "\n%d. %s %.0f (%d%%)%s", place++, name(world, map, p, guid),
                    value, percent, guid == enemy.victim ? " - has aggro" : ""));
        }
        return out.toString();
    }

    /** The selected creature; the enemy of a selected companion or pet; else the one the player is hitting. */
    private static Creature enemy(GameMap map, Player p) {
        Creature selected = map.creatures.get(p.selection);
        if (selected != null && (selected.pet || selected.playerControlledPet)) {
            long victim = selected.victim != 0 ? selected.victim : selected.getGuid(UpdateFields.UNIT_FIELD_TARGET);
            return map.creatures.get(victim);
        }
        return selected != null ? selected : map.creatures.get(p.foeGuid());
    }

    private static String name(World world, GameMap map, Player p, long guid) {
        if (guid == p.guid) {
            return "You";
        }
        Unit unit = map.creatures.get(guid);
        if (unit == null) {
            unit = world.maps.playerByGuid(guid);
        }
        return unit == null || unit.name == null || unit.name.isEmpty() ? "Unknown" : unit.name;
    }
}
