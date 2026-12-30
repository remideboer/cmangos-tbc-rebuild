package org.tbc;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.script.BossScript;
import org.tbc.world.script.ScriptRegistry;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL31-002 P1 — boss_curator Hateful Bolt after Gruul template. */
class Slice31P0Test {
    private static final int GRUUL = 19044;
    private static final int GROWTH = 36300;

    @Test
    void tpSl31CuratorHatefulBolt() {
        World w = World.inMemory();
        ScriptRegistry reg = w.scripts;
        assertTrue(reg.knows("boss_curator"));
        BossScript curator = reg.create("boss_curator");
        assertEquals(532, curator.mapId);
        curator.aggro();
        List<Integer> casts = new ArrayList<>();
        curator.update(new Creature(), new Player(), 15_000, (c, t, id) -> casts.add(id));
        assertTrue(casts.contains(30383), "SPELL_HATEFUL_BOLT 30383 every 15s");
    }

    @Test
    void tpSl31MagtheridonBlastNova() {
        World w = World.inMemory();
        assertTrue(w.scripts.knows("boss_magtheridon"));
        BossScript mag = w.scripts.create("boss_magtheridon");
        assertEquals(544, mag.mapId);
        assertTrue(mag.actions.stream().anyMatch(a -> a.spellId() == 30616),
                "SPELL_BLASTNOVA 30616 from magtheridons_lair.md");
    }

    @Test
    void tpSl31KarathressCataclysmicBolt() {
        World w = World.inMemory();
        assertTrue(w.scripts.knows("boss_fathomlord_karathress"));
        BossScript boss = w.scripts.create("boss_fathomlord_karathress");
        assertEquals(548, boss.mapId);
        assertTrue(boss.actions.stream().anyMatch(a -> a.spellId() == 38441),
                "SPELL_CATACLYSMIC_BOLT 38441");
    }

    @Test
    void tpSl31AlarFlameBuffet() {
        World w = World.inMemory();
        assertTrue(w.scripts.knows("boss_alar"));
        BossScript boss = w.scripts.create("boss_alar");
        assertEquals(550, boss.mapId);
        assertTrue(boss.actions.stream().anyMatch(a -> a.spellId() == 34121),
                "SPELL_FLAME_BUFFET 34121");
    }

    @Test
    void tpSl31AnetheronCarrionSwarm() {
        World w = World.inMemory();
        assertTrue(w.scripts.knows("boss_anetheron"));
        BossScript boss = w.scripts.create("boss_anetheron");
        assertEquals(534, boss.mapId);
        boss.aggro();
        List<Integer> casts = new ArrayList<>();
        boss.update(new Creature(), new Player(), 20_000, (c, t, id) -> casts.add(id));
        assertTrue(casts.contains(31306), "SPELL_CARRION_SWARM 31306 at 20000 ms");
    }

    @Test
    void tpSl31NajentusImpalingSpine() {
        World w = World.inMemory();
        assertTrue(w.scripts.knows("boss_najentus"));
        BossScript boss = w.scripts.create("boss_najentus");
        assertEquals(564, boss.mapId);
        assertTrue(boss.actions.stream().anyMatch(a -> a.spellId() == 39837),
                "SPELL_IMPALING_SPINE 39837 from black_temple.md");
    }

    /** TP-SL31-010, D-85: who strikes first does not matter for the timers of the boss. */
    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void gruulWhenStruckShouldGrowAfterHalfAMinute(boolean companionFirst) {
        World w = World.inMemory();
        w.objectMgr.creatures.put(GRUUL,
                new CreatureTemplate(GRUUL, "Gruul the Dragonkiller", 100, 14, 100, 73, 0, "boss_gruul", "", 0));
        w.objectMgr.spawns.add(new Spawn(9001, GRUUL, 0, -8940f, -132f, 83.5f, 0f));
        w.spells.catalog.putTemplate(GROWTH, SpellEngine.EFFECT_APPLY_AURA, 79, 5, 0, 15, 15, 0f, 0, 0, 0, 30_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        w.spells.rules.auraTargets.put(GROWTH, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_APPLY_AURA, 0, 0}, new int[] {1, 0, 0}, new int[3]));
        w.map(0, 0).spawnsPlaced = false;
        w.ensureMapSpawns(0, 0);
        WowClientDouble client = new WowClientDouble();
        Account account = new Account(1, "RAIDER", new byte[40], 0, 1, "Win", "x86");
        client.connect(account);
        client.login(w, w.characters.create(1, "Raider", 1, 1, 0, 1, 1, 1, 1, 0, w.objectMgr).guid);
        Player p = client.session().player();
        w.characters.create(1, "Helper", 1, 1, 0, 1, 1, 1, 1, 0, w.objectMgr);
        w.companions.summon(w, p, "Helper");
        Creature body = p.companion.worldBody();
        Creature gruul = w.map(0, 0).creatures.values().stream().filter(c -> c.entry == GRUUL).findFirst().orElseThrow();
        for (Unit u : List.<Unit>of(p, body, gruul)) {
            u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000_000);
            u.setHealth(10_000_000);
        }
        if (companionFirst) {
            w.engage(gruul, body);
        } else {
            w.engage(gruul, p);
        }
        for (int ms = 0; ms < 29_000; ms += 50) {
            w.advanceMs(50);
            w.tick(50);
        }
        assertFalse(gruul.hasAura(GROWTH));
        for (int ms = 0; ms < 2_000; ms += 50) {
            w.advanceMs(50);
            w.tick(50);
        }
        assertTrue(gruul.inCombat);
        assertTrue(gruul.hasAura(GROWTH));
    }
}
