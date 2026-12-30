package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellDestinations;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-164..166: teleports, portals and the objects that spells put in the world. */
class TeleportSpellTest extends NpcScriptFixture {
    private static final int TELEPORT = 990_301;
    private static final int PORTAL = 990_302;
    private static final int PORTAL_EFFECT = 990_303;
    private static final int PORTAL_OBJECT = 990_304;
    private static final int CASTER = 1;
    private static final int HOME = 9;
    private static final int DATABASE = 17;
    private static final int BACK = 65;
    private static final int OTHER_MAP = 530;
    private static final int MINUTE = 60_000;

    @BeforeEach
    void portal() {
        world.objectMgr.gameObjects.put(PORTAL_OBJECT, new GameObjectTemplate(PORTAL_OBJECT,
                GameObjectUse.TYPE_SPELLCASTER, 100, "Portal", "", "", "", new int[] {PORTAL_EFFECT, 0, 1}, 1f));
        teleport(PORTAL_EFFECT, DATABASE);
        world.spells.rules.destinations.put(PORTAL_EFFECT, new SpellDestinations.Place(OTHER_MAP, 10, 20, 30, 1));
        world.spells.catalog.putTemplate(PORTAL, SpellEngine.EFFECT_TRANS_DOOR, 0, 1, 0, 0, 0, 100f, 0, 0, 0, MINUTE,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, PORTAL_OBJECT, 0, 0);
        p.spells.addAll(List.of(TELEPORT, PORTAL));
    }

    @Test
    void aTeleportBringsTheMageToAnotherMap() {
        teleport(TELEPORT, DATABASE);
        world.spells.rules.destinations.put(TELEPORT, new SpellDestinations.Place(OTHER_MAP, 1, 2, 3, 1));

        client.castSpell(world, TELEPORT, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
        assertFalse(client.saw(Opcodes.SMSG_NEW_WORLD), "first the end of the spell, then the journey");
        run(100);

        WowBuffer to = new WowBuffer(client.payload(Opcodes.SMSG_NEW_WORLD));
        assertEquals(OTHER_MAP, to.getU32());
        assertEquals(1f, to.getFloat());
        assertEquals(OTHER_MAP, p.mapId);
    }

    /** Astral Recall. */
    @Test
    void aRecallGoesToTheInn() {
        teleport(TELEPORT, HOME);
        p.bindMap = p.mapId;
        p.bindX = p.x + 200;
        p.bindY = p.y;
        p.bindZ = p.z;

        client.castSpell(world, TELEPORT, 1, p.guid);
        run(100);

        assertTrue(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));
        assertEquals(p.bindX, p.x);
    }

    /** Shadowstep: the enemy looks at the rogue, who comes out behind it with the same facing. */
    @Test
    void aShadowstepEndsBehindTheSelectedEnemy() {
        Creature foe = npc(MONSTER, 10f);
        teleport(TELEPORT, BACK);
        p.selection = foe.guid;

        client.castSpell(world, TELEPORT, 1, p.guid);
        run(100);

        assertEquals(foe.x + 1.5f, p.x, 0.1f);
        assertEquals((float) Math.PI, p.o, 0.01f, "the way the enemy looked");
    }

    @Test
    void aSpellWithoutAPlaceLeavesTheCasterWhereItIs() {
        teleport(TELEPORT, DATABASE);
        float x = p.x;

        client.castSpell(world, TELEPORT, 1, p.guid);
        run(100);

        assertFalse(client.saw(Opcodes.MSG_MOVE_TELEPORT_ACK));
        assertEquals(x, p.x);
    }

    @Test
    void aPortalOfTheMageBringsWhoClicksItAway() {
        GameObject portal = open();

        click(portal);
        assertFalse(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        run(100);

        assertEquals(OTHER_MAP, p.mapId);
    }

    @Test
    void thePortalOfAStrangerDoesNothing() {
        GameObject portal = open();
        portal.setGuid(UpdateFields.OBJECT_FIELD_CREATED_BY, 4_711);
        int map = p.mapId;

        click(portal);
        run(100);

        assertEquals(map, p.mapId);
    }

    @Test
    void aPortalClosesAfterItsTime() {
        GameObject portal = open();
        client.clear();

        run(MINUTE - 1_000);
        assertFalse(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        run(2_000);

        assertEquals(portal.guid, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
        assertFalse(map.gameObjects.containsKey(portal.guid));
    }

    /** A second portal does not take the place of the first one. */
    @Test
    void twoPortalsStandNextToEachOther() {
        GameObject first = open();
        GameObject second = open();

        assertTrue(first.guid != second.guid);
        assertEquals(Guid.HIGH_GAMEOBJECT, first.guid & ~0xFFFFFFFFL);
        assertTrue(map.gameObjects.containsKey(first.guid) && map.gameObjects.containsKey(second.guid));
    }

    private GameObject open() {
        client.castSpell(world, PORTAL, 1, p.guid);
        GameObject portal = p.lastTransmittedObject();
        assertTrue(client.sawCreateObject(portal.guid));
        return portal;
    }

    private void click(GameObject object) {
        WowBuffer use = new WowBuffer(8);
        use.putU64(object.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, use.array());
    }

    private void teleport(int spell, int where) {
        spell(spell, SpellEngine.EFFECT_TELEPORT_UNITS, 0, 0);
        world.spells.rules.auraTargets.put(spell, new AuraTargets.Row(0, 0, 0,
                new int[] {SpellEngine.EFFECT_TELEPORT_UNITS, 0, 0}, new int[] {CASTER, 0, 0},
                new int[] {where, 0, 0}));
    }
}
