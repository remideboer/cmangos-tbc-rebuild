package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-037..042: buttons that light up after a dodge, block, crit or kill, and the sheet chances that make those
 * happen. Assertions read UNIT_FIELD_AURASTATE, SMSG_UPDATE_COMBO_POINTS and cast results as the client gets them.
 */
class ReactiveButtonsTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int REVENGE = 6572;
    private static final int OVERPOWER = 7384;
    private static final int KILL_COMMAND = 34026;
    private static final int KILL_COMMAND_HIT = 34027;
    private static final int VICTORY_RUSH = 34428;
    private static final int FINISHER = 0x100000;
    private static final int STATE_DEFENSE = 1;
    private static final int STATE_10 = 1 << 9;
    private static final int STATE_CRIT = 1 << 10;
    private static final int NO_AURASTATE = 0x14;
    private static final int NO_PET = 0x4F;
    private static final int NO_COMBO = 0x49;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void warrior() {
        login(Player.CLASS_WARRIOR);
    }

    private void login(int clazz) {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Reactor", 1, clazz, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.level = 10;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        p.setHealth(5_000);
        p.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 40f);
        p.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 40f);
        ability(REVENGE, SpellEngine.EFFECT_SCHOOL_DAMAGE, STATE_DEFENSE, 0);
        ability(OVERPOWER, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, FINISHER);
        ability(VICTORY_RUSH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 10, 0);
        ability(KILL_COMMAND_HIT, SpellEngine.EFFECT_WEAPON_DAMAGE, 0, 0);
        ability(KILL_COMMAND, SpellEngine.EFFECT_SCRIPT, 10, 0);
    }

    /** TP-SL34-037 */
    @Test
    void revengeLightsUpWhenThePlayerDodgesAndGoesOutAfterFourSeconds() {
        Creature c = target(10);
        assertEquals(NO_AURASTATE, failure(REVENGE, c));
        p.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE, 200f);
        client.clear();
        world.creatureMeleeHit(c, p);
        assertEquals(STATE_DEFENSE, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE) & STATE_DEFENSE);
        client.clear();
        client.castSpell(world, REVENGE, 1, c.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));

        client.clear();
        p.reactives.update(world.nowMs() + 3_999);
        assertFalse(client.saw(Opcodes.SMSG_UPDATE_OBJECT));
        p.reactives.update(world.nowMs() + 4_000);
        assertEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE) & STATE_DEFENSE);
    }

    /** TP-SL34-038 */
    @Test
    void overpowerNeedsADodgeOfTheTargetAndLosesItAfterFourSeconds() {
        Creature c = target(10);
        assertEquals(NO_COMBO, failure(OVERPOWER, c));
        p.chances.applyEnemyDodgeMod(200, true);
        client.clear();
        world.meleeHit(p, c);
        assertCombo(c, 1);
        p.chances.applyEnemyDodgeMod(200, false);
        client.clear();
        client.castSpell(world, OVERPOWER, 1, c.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertCombo(c, 0);

        p.chances.applyEnemyDodgeMod(200, true);
        world.meleeHit(p, c);
        client.clear();
        p.reactives.update(world.nowMs() + 4_000);
        assertCombo(c, 0);
    }

    /** TP-SL34-039 */
    @Test
    void victoryRushLightsUpAfterAWorthwhileKillAndGoesOutOnUse() {
        Creature gray = target(1);
        p.level = 70;
        gray.setHealth(1);
        world.meleeHit(p, gray);
        Creature next = target(70);
        assertEquals(NO_AURASTATE, failure(VICTORY_RUSH, next));

        Creature worthy = target(70);
        worthy.setHealth(1);
        client.clear();
        world.meleeHit(p, worthy);
        assertFalse(worthy.alive());
        assertTrue(p.states.hasAuraState(10));
        p.reactives.update(world.nowMs() + 19_999);
        assertTrue(p.states.hasAuraState(10));
        client.clear();
        client.castSpell(world, VICTORY_RUSH, 1, next.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG));
        assertFalse(p.states.hasAuraState(10));
        assertEquals(NO_AURASTATE, failure(VICTORY_RUSH, next));
    }

    /** TP-SL34-040 */
    @Test
    void killCommandLightsUpOnACritAndMakesThePetStrike() {
        login(Player.CLASS_HUNTER);
        Creature c = target(10);
        assertEquals(NO_AURASTATE, failure(KILL_COMMAND, c));
        p.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 300f);
        client.clear();
        world.meleeHit(p, c);
        assertEquals(STATE_10 | STATE_CRIT,
                client.valuesField(p.guid, UpdateFields.UNIT_FIELD_AURASTATE) & (STATE_10 | STATE_CRIT));
        assertEquals(NO_PET, failure(KILL_COMMAND, c));
        assertTrue(p.states.hasAuraState(10));

        WowBuffer summon = new WowBuffer(20);
        summon.putU64(0);
        summon.putU32(PetHandler.COMMAND_ATTACK | (PetHandler.ACT_COMMAND << 24));
        summon.putU64(0);
        client.handle(world, Opcodes.CMSG_PET_ACTION, summon.array());
        Creature body = world.map(p.mapId, p.instanceId).creatures.get(p.pet.guid);
        body.victim = c.guid;
        int before = c.health();
        client.clear();
        client.castSpell(world, KILL_COMMAND, 1, c.guid);
        byte[] log = client.payload(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG);
        int off = WowClientDouble.skipPackedGuid(log, WowClientDouble.skipPackedGuid(log, 0));
        assertEquals(KILL_COMMAND_HIT, WowClientDouble.u32le(log, off));
        assertTrue(c.health() < before);
        assertFalse(p.states.hasAuraState(10));
        assertTrue(p.states.hasAuraState(11));
    }

    /** TP-SL34-041 */
    @Test
    void theSheetShowsCritDodgeParryAndBlockOfClassAgilityAndShield() {
        world.objectMgr.levelStats.putMeleeCrit(1, 10, 0.03f, 0.001f);
        p.setInt(UpdateFields.UNIT_FIELD_STAT1, 20);
        p.spells.add(3127);
        p.spells.add(107);
        // An aura of 2% crit that was there first stays on top.
        p.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE) + 2f);
        p.items.values().removeIf(i -> i.slot == Player.EQUIPMENT_SLOT_OFFHAND);
        client.clear();
        world.tick(50);
        assertEquals(7f, sheet(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
        assertEquals(0.75f + 2.2f, sheet(UpdateFields.PLAYER_DODGE_PERCENTAGE), 0.001f);
        assertEquals(5f, p.getFloat(UpdateFields.PLAYER_PARRY_PERCENTAGE), 0.001f);
        assertEquals(0f, p.getFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE), 0.001f);

        Item shield = new Item(world.nextItemGuid(), 2362);
        shield.slot = Player.EQUIPMENT_SLOT_OFFHAND;
        shield.inventoryType = 14;
        p.items.put((int) shield.guid, shield);
        client.clear();
        world.tick(50);
        assertEquals(5f, sheet(UpdateFields.PLAYER_BLOCK_PERCENTAGE), 0.001f);
        assertEquals(7f, p.getFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE), 0.001f);
    }

    /** TP-SL34-042 */
    @Test
    void deathPutsEveryButtonOut() {
        Creature c = target(10);
        p.setFloat(UpdateFields.PLAYER_CRIT_PERCENTAGE, 300f);
        world.meleeHit(p, c);
        assertTrue(p.states.hasAuraState(11));
        p.setHealth(0);
        world.tick(50);
        assertFalse(p.states.hasAuraState(11));
    }

    private float sheet(int field) {
        return Float.intBitsToFloat(client.valuesField(p.guid, field));
    }

    private void assertCombo(Creature on, int points) {
        WowBuffer pkt = new WowBuffer(client.payload(Opcodes.SMSG_UPDATE_COMBO_POINTS));
        assertEquals(on.guid, pkt.getPackedGuid());
        assertEquals(points, pkt.getU8());
    }

    private int failure(int spellId, Creature on) {
        client.clear();
        client.castSpell(world, spellId, 1, on.guid);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
        return client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF;
    }

    private void ability(int id, int effect, int casterState, int attributesEx) {
        world.spells.catalog.putTemplate(id, effect, 0, 1, 0, 50, 50, 5f, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.putAbility(id, new SpellRules.Ability(true, 0, attributesEx, 0, 0, 2, casterState, true));
        p.spells.add(id);
    }

    private Creature target(int level) {
        Creature c = world.objectMgr.spawnCreature(6, p.mapId, p.x, p.y, p.z, p.o, world.scripts);
        c.level = level;
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 5_000);
        c.setHealth(5_000);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }
}
