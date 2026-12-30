package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-061..063: the client knows when its character fights, and a character that leaves is forgotten. */
class CombatStateWireTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final Account ACC2 = new Account(2, "OTHER", new byte[40], 3, 1, "Win", "x86");

    private World world;
    private WowClientDouble client;
    private Player p;
    private Creature kobold;

    @BeforeEach
    void apartFromTheCrowd() {
        world = World.inMemory();
        client = enter(ACC, "Fighter");
        p = client.session().player();
        kobold = world.objectMgr.spawnCreature(6, p.mapId, p.x + 2, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(kobold);
        client.clear();
    }

    /** TP-SL34-061 */
    @Test
    void anAttackShouldShowThePlayerInCombatToItselfAndOthers() {
        WowClientDouble watcher = enter(ACC2, "Watcher");
        move(watcher.session().player());
        watcher.clear();
        client.clear();
        world.engage(kobold, p);
        world.tick(50);
        assertNotEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        assertNotEquals(0, watcher.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);

        client.clear();
        world.tick(50);
        assertFlagsNotRepeated();
    }

    /** TP-SL34-062: a hit on an enemy that already fights someone else also puts the player in combat. */
    @Test
    void joiningAFightShouldShowThePlayerInCombat() {
        Creature foe = world.objectMgr.spawnCreature(6, p.mapId, p.x + 4, p.y, p.z, p.o, world.scripts);
        world.map(p.mapId, p.instanceId).add(foe);
        world.engage(kobold, foe);
        client.clear();
        world.combat.setInCombatWith(p, kobold);
        kobold.threatManager.add(p, 5);
        world.tick(50);
        assertNotEquals(0, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
    }

    /** TP-SL34-063 */
    @Test
    void leavingTheWorldInAFightShouldEndItForTheEnemy() {
        kobold.threatManager.add(p, 50);
        world.engage(kobold, p);
        world.tick(50);
        long guid = p.guid;
        client.session().logout(world, true);
        assertFalse(kobold.inCombat, "the enemy goes home");
        assertEquals(0f, kobold.threatManager.threatOf(guid));

        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, guid);
        p = client.session().player();
        assertFalse(p.inCombat);
        assertEquals(0, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT);
        client.clear();
        world.tick(50);
        assertFalse(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE));
    }

    private void assertFlagsNotRepeated() {
        boolean again;
        try {
            client.valuesField(p.guid, UpdateFields.UNIT_FIELD_FLAGS);
            again = true;
        } catch (AssertionError none) {
            again = false;
        }
        assertFalse(again, "the flag goes out once");
        assertTrue(p.inCombat);
    }

    private WowClientDouble enter(Account account, String name) {
        WowClientDouble c = new WowClientDouble();
        c.connect(account);
        c.login(world, world.characters.create(account.id(), name, 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        move(c.session().player());
        return c;
    }

    /** Away from the spawns of Northshire. */
    private void move(Player who) {
        float ox = who.x;
        float oy = who.y;
        who.relocate(20_000f, 20_000f, 80f, 0);
        world.map(who.mapId, who.instanceId).reindex(who, ox, oy);
    }
}
