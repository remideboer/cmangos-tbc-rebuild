package org.tbc.world.world;

import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization: duel opponent blocks leave; empty map is a no-op. */
class CombatLeaveServiceTest {
    @Test
    void dropWithoutHostilesWhenDuelOpponentShouldKeepCombatFlag() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        GameMap map = world.map(0, 0);
        Player a = new Player();
        Player b = new Player();
        a.duelOpponent = b;
        a.inCombat = true;
        a.setInt(UpdateFields.UNIT_FIELD_FLAGS, 0);
        map.add(a);
        CombatLeaveService.dropWithoutHostiles(world, List.of(map), combat);
        assertTrue(a.inCombat);
    }

    @Test
    void dropWithoutHostilesWhenNoPlayersShouldNoOp() {
        World world = World.inMemory();
        Combat combat = new Combat(MeleeTable.alwaysHit(), () -> 0.0);
        CombatLeaveService.dropWithoutHostiles(world, List.of(), combat);
    }
}
