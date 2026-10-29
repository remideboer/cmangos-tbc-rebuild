package org.tbc.world.content;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.ArenaTeam;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization for arena team get/put/remove/containsKey (ObjectMgr runtime registry). */
class ArenaTeamRegistryTest {
    @Test
    void putGetRemoveWhenTeamPresentShouldRoundTrip() {
        ArenaTeamRegistry reg = new ArenaTeamRegistry();
        ArenaTeam team = new ArenaTeam();
        team.id = 7;
        team.name = "Test";
        reg.put(7, team);
        assertTrue(reg.containsKey(7));
        assertEquals(team, reg.get(7));
        assertEquals(1, reg.size());
        assertEquals(team, reg.remove(7));
        assertFalse(reg.containsKey(7));
        assertNull(reg.get(7));
        assertTrue(reg.isEmpty());
    }
}
