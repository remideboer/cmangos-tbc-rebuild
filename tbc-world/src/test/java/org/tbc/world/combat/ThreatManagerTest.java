package org.tbc.world.combat;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThreatManagerTest {
    @Test
    void addWhenWhiteMeleeShouldKeepThreatPerAttackerAndReset() {
        ThreatManager tm = new ThreatManager();
        Player a = new Player();
        a.guid = 1;
        Player b = new Player();
        b.guid = 2;
        tm.add(a, 3);
        tm.add(b, 1);
        tm.add(a, 2);
        assertEquals(5f, tm.threatOf(a));
        assertEquals(1f, tm.threatOf(b));
        tm.reset();
        assertEquals(0f, tm.threatOf(a));
        assertEquals(0f, tm.threatOf(b));
    }

    @Test
    void addWhenNullOrCreatureShouldNotRequirePlayerRegister() {
        ThreatManager tm = new ThreatManager();
        tm.add(null, 5f);
        assertEquals(0f, tm.threatOf(1L));
        Creature c = new Creature();
        c.guid = 9L;
        tm.add(c, 4f);
        assertEquals(4f, tm.threatOf(c));
    }

    @Test
    void threatTemporaryFadeWhenApplyShouldClampAndRestore() {
        ThreatManager tm = new ThreatManager();
        Player p = new Player();
        p.guid = 1L;
        tm.add(p, 20f);
        tm.threatTemporaryFade(p, -30f, true);
        assertEquals(0f, tm.threatOf(p));
        tm.threatTemporaryFade(p, -30f, false);
        assertEquals(20f, tm.threatOf(p));
        tm.threatTemporaryFade(null, -10f, true);
        tm.threatTemporaryFade(p, -10f, true);
        assertEquals(10f, tm.threatOf(p));
    }

    @Test
    void highestGuidWhenTwoAttackersShouldReturnTheGreaterThreat() {
        ThreatManager tm = new ThreatManager();
        Player a = new Player();
        a.guid = 1;
        Player b = new Player();
        b.guid = 2;
        tm.add(a, 1);
        tm.add(b, 5);
        assertEquals(2L, tm.highestGuid());
        tm.add(a, 10);
        assertEquals(1L, tm.highestGuid());
        tm.reset();
        assertEquals(0L, tm.highestGuid());
    }

    @Test
    void highestGuidWhenTauntPriorityShouldBeatHigherThreat() {
        ThreatManager tm = new ThreatManager();
        Player tank = new Player();
        tank.guid = 1L;
        Player warrior = new Player();
        warrior.guid = 2L;
        tm.add(tank, 50f);
        tm.add(warrior, 10f);
        tm.tauntUpdate(java.util.List.of(warrior.guid));
        assertEquals(warrior.guid, tm.highestGuid());
        tm.tauntUpdate(java.util.List.of());
        assertEquals(tank.guid, tm.highestGuid());
        tm.tauntUpdate(null);
        assertEquals(tank.guid, tm.highestGuid());
    }
}
