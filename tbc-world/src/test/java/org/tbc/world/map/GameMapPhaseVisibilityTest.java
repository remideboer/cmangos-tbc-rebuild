package org.tbc.world.map;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-335 — InSamePhase visibility filter.
 * CMaNGOS Object.h InSamePhase: (phaseMask & other) != 0; map visit skips out-of-phase.
 */
class GameMapPhaseVisibilityTest {
    private GameMap map;
    private Player observer;

    @BeforeEach
    void setUp() {
        map = new GameMap(0, 0);
        observer = new Player();
        observer.guid = 1;
        observer.relocate(0, 0, 0, 0);
        map.add(observer);
    }

    @Test
    void tpSl26PhaseMasksHideOutOfPhasePlayers() {
        Player same = player(2, 5, 0);
        same.setPhaseMask(1);
        Player phased = player(3, 5, 0);
        phased.setPhaseMask(18);

        List<Player> near = map.nearbyPlayers(observer, GameMap.VISIBILITY);
        assertTrue(near.contains(same));
        assertFalse(near.contains(phased));
    }

    @Test
    void tpSl26PhaseMasksHideOutOfPhaseCreatures() {
        Creature same = creature(10, 5, 0);
        same.setPhaseMask(1);
        Creature phased = creature(11, 5, 0);
        phased.setPhaseMask(18);

        List<Creature> near = map.nearbyCreatures(observer, GameMap.VISIBILITY);
        assertTrue(near.contains(same));
        assertFalse(near.contains(phased));
    }

    @Test
    void tpSl26PhaseMasksShowWhenMasksOverlap() {
        observer.setPhaseMask(0x12); // bits 1 and 4
        Player other = player(4, 5, 0);
        other.setPhaseMask(0x10); // bit 4 only — overlap

        assertTrue(observer.inSamePhase(other));
        assertTrue(map.nearbyPlayers(observer, GameMap.VISIBILITY).contains(other));
    }

    @Test
    void inSamePhaseWhenNoOverlapShouldBeFalse() {
        Player a = new Player();
        a.setPhaseMask(1);
        Player b = new Player();
        b.setPhaseMask(18);
        assertFalse(a.inSamePhase(b));
        assertTrue(a.inSamePhase(a));
        assertEquals(false, a.inSamePhase(null));
    }

    private Player player(long guid, float x, float y) {
        Player p = new Player();
        p.guid = guid;
        p.relocate(x, y, 0, 0);
        map.add(p);
        return p;
    }

    private Creature creature(long guid, float x, float y) {
        Creature c = new Creature();
        c.guid = guid;
        c.relocate(x, y, 0, 0);
        c.setHealth(100);
        map.add(c);
        return c;
    }
}
