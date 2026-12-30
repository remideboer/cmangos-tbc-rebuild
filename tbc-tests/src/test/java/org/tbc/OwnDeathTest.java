package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-764 and 879: a player who dies by a spell of its own lies down like any other dead player. */
class OwnDeathTest extends NpcScriptFixture {
    private static final int SACRIFICE = 99_764;
    private static final int HOSTILE = 14;

    @BeforeEach
    void learn() {
        spell(SACRIFICE, SpellEngine.EFFECT_INSTAKILL, 0, 0);
        world.addSession(client.session());
        run(100);
        client.clear();
    }

    /** TP-SL34-764 */
    @Test
    void aSacrificeShouldEndTheFightAndStartTheReleaseTimer() {
        Creature wolf = npc(HOSTILE, 3);
        hit(wolf);
        run(500);
        assertTrue(p.inCombat);
        world.spells.apply(p, p, world.spells.catalog.info(SACRIFICE), world.nowMs());
        assertFalse(p.alive());
        client.clear();
        run(1_500);
        assertTrue(p.deathTimerEndsAtMs > 0);
        assertEquals(1, packets(Opcodes.SMSG_FORCE_MOVE_ROOT).size());
        assertFalse(wolf.inCombat, "nobody left to fight");
        assertFalse(p.inCombat);
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), "the dead do not strike");
    }

    /** TP-SL34-764 */
    @Test
    void whoLogsInDeadShouldNotDieAgain() {
        p.setHealth(0);
        p.breathed = false;
        run(100);
        assertEquals(0, p.deathTimerEndsAtMs);
    }

    /** TP-SL34-879: the fight of a companion holds a player who lives, not one who is dead. */
    @Test
    void theDeadLeaveTheFightThatTheirCompanionGoesOnWith() {
        world.characters.save(world.characters.create(ACC.id(), "Helper", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, p, "Helper");
        Companion helper = p.companions[0];
        helper.worldBody().setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 500_000);
        helper.worldBody().setHealth(500_000);
        Creature wolf = npc(HOSTILE, 3);
        hit(wolf);
        attack(helper, wolf);
        run(3_000);
        assertTrue(p.inCombat);

        world.spells.apply(p, p, world.spells.catalog.info(SACRIFICE), world.nowMs());
        run(500);
        assertFalse(p.alive());
        assertFalse(p.inCombat);
        assertFalse(shownInCombat(), "the client shows it");
        assertTrue(helper.worldBody().inCombat && wolf.inCombat, "the companion goes on");
        assertEquals(wolf.guid, helper.worldBody().victim);
        run(3_000);
        assertFalse(p.inCombat, "and does not pull the dead back in");
        assertTrue(helper.worldBody().inCombat);

        p.setHealth(100);
        run(3_000);
        assertTrue(p.inCombat, "back to life, back in the fight");
        assertTrue(shownInCombat());
    }

    private boolean shownInCombat() {
        return (client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
    }

    private void attack(Companion who, Creature foe) {
        WowBuffer out = new WowBuffer(20);
        out.putU64(who.pet().guid);
        out.putU32(PetHandler.COMMAND_ATTACK | PetHandler.ACT_COMMAND << 24);
        out.putU64(foe.guid);
        client.handle(world, Opcodes.CMSG_PET_ACTION, out.array());
    }
}
