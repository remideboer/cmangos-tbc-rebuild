package org.tbc.world.companion;

import org.tbc.world.companion.role.CompanionRole;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;

import java.util.ArrayList;
import java.util.List;

/**
 * Finds out who keeps the enemies busy: the player, somebody of the group, or a companion with the role Tank.
 *
 * <p>Changes when: another sign tells who the tank is.
 * <p>Works with: {@link HealerUnderAttack} (goes to the tank), {@link Companion} (remembers the last one of this fight).
 */
final class GroupTank {
    private static final float NEAR_BY = 60f;

    private GroupTank() {
    }

    /**
     * Whoever holds most enemies, of equals the companion; then the last one who did in this fight; then a companion
     * with the role. null = there is no tank.
     */
    static Unit of(Player owner, Companion healer, Creature body, List<Creature> foes) {
        List<Unit> able = able(owner, body);
        Unit best = null;
        int most = 0;
        for (Unit unit : able) {
            int held = (int) foes.stream().filter(c -> c.victim == unit.guid).count();
            if (held > 0 && (held > most || held == most && best instanceof Player)) {
                best = unit;
                most = held;
            }
        }
        if (best == null) {
            best = able.stream().filter(u -> u.guid == healer.tankGuid).findFirst()
                    .orElse(able.stream().filter(Creature.class::isInstance).findFirst().orElse(null));
        }
        healer.tankGuid = best == null ? 0 : best.guid;
        return best;
    }

    static List<Creature> enemies(GameMap map, Unit around) {
        return map.nearbyCreatures(around, NEAR_BY).stream()
                .filter(c -> c.alive() && c.victim != 0 && !c.evading && !c.playsDead && !c.pet && !c.playerControlledPet).toList();
    }

    private static List<Unit> able(Player owner, Creature body) {
        List<Unit> out = new ArrayList<>(owner.group == null ? List.of(owner) : owner.group.members);
        for (Companion c : owner.companions) {
            if (c != null && c.role() == CompanionRole.TANK && c.worldBody() != null) {
                out.add(c.worldBody());
            }
        }
        out.removeIf(u -> u == null || !u.alive() || u.mapId != body.mapId || body.distance2d(u) > NEAR_BY);
        return out;
    }
}
