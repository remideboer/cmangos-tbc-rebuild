package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-359 to 361 (D-38): what a boss summons to its side fights whoever the boss fights. */
class GuardianTest extends NpcScriptFixture {
    private static final int ALLIES = 5200;
    private static final int BLACKGUARD = 636;
    private static final int GUARDIAN = 61;
    private static final int WILD = 64;
    private static final int BYSTANDER = 35;

    @BeforeEach
    void allies() {
        world.objectMgr.creatures.put(BLACKGUARD, new CreatureTemplate(BLACKGUARD, "Defias Blackguard", 1, BYSTANDER,
                500, 18, 0, "", "", 0));
        world.spells.catalog.putTemplate(ALLIES, SpellEngine.EFFECT_SUMMON, 0, 1, 0, 2, 2, 0f, 0, 0, 0, 300_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BLACKGUARD, 0, 0, 0, 0, 0, 0);
        world.spells.rules.summons.put(GUARDIAN, 1, 2);
        world.spells.rules.summons.put(WILD, 0, 0);
        world.spells.rules.summons.bind(ALLIES, BLACKGUARD, GUARDIAN);
        p.level = 70;
    }

    private Creature vanCleef() {
        return npc(MONSTER, 3, row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, act(EventAi.ACTION_CAST, ALLIES)));
    }

    private List<Creature> guards() {
        return map.creatures.values().stream().filter(c -> c.entry == BLACKGUARD).toList();
    }

    /** Swings of {@code c} at the player, as the client hears them. */
    private boolean swings(Creature c) {
        return packets(Opcodes.SMSG_ATTACKSTART).stream().anyMatch(b -> WowClientDouble.u64le(b, 0) == c.guid);
    }

    @Test
    void bothBlackguardsShouldAttackAPlayerFarAboveTheirLevel() {
        hit(vanCleef());
        client.clear();
        run(4_000);
        assertEquals(2, guards().size());
        for (Creature guard : guards()) {
            assertTrue(guard.inCombat && swings(guard), "it attacks");
            assertEquals(p.guid, guard.victim);
            assertEquals(MONSTER, guard.faction, "it takes the side of its summoner");
        }
    }

    @Test
    void whatIsNoGuardianShouldMindItsOwnBusiness() {
        world.spells.rules.summons.bind(ALLIES, BLACKGUARD, WILD);
        hit(vanCleef());
        run(4_000);
        assertEquals(2, guards().size());
        for (Creature guard : guards()) {
            assertFalse(guard.inCombat);
            assertEquals(BYSTANDER, guard.faction);
        }
    }

    @Test
    void guardShouldKnowTheNextEnemyOfItsSummoner() {
        Creature boss = vanCleef();
        hit(boss);
        run(1_000);
        Creature other = npc(35, 5);
        boss.threatManager.add(other, 1_000_000f);
        boss.victim = other.guid;
        run(1_000);
        for (Creature guard : guards()) {
            assertTrue(guard.threatManager.contains(other.guid));
        }
    }
}
