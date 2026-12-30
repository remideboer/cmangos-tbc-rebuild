package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.Spawn;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

/** TP-SL34-743 to 746: what a spell does with an object that it looks for near the caster. */
class ObjectActionTest extends NpcScriptFixture {
    private static final int SPELL = 26_304;
    private static final int OBJECT = 180_772;
    private static final int TRAP_SPELL = 19_395;
    private static final int OBJECT_NEAR_CASTER = 40;
    private static final int BUTTON_CLOSES = 2;
    /** Known to need a cooking fire and this meat. */
    private static final int DRINK = 2538;
    private static final int MEAT = 2672;
    private static final int FOE_FACTION = 14;
    private static final int CASTER_SRC = 22;
    private static final int FOES_AROUND = 15;

    private GameObject object(int type, float away, int... data) {
        int[] all = new int[24];
        System.arraycopy(data, 0, all, 0, data.length);
        GameObjectTemplate t = new GameObjectTemplate(OBJECT, type, 1, "Object", "", "", "", all, 1f);
        world.objectMgr.gameObjects.put(OBJECT, t);
        GameObject go = world.objectMgr.spawnGameObject(
                new Spawn(OBJECT + (int) away, OBJECT, p.mapId, p.x + away, p.y, p.z, 0f));
        map.add(go);
        client.session().revealNearby(world);
        client.clear();
        return go;
    }

    /** One effect that looks for {@link #OBJECT} and does {@code action} with it. */
    private void spell(int action) {
        world.spells.catalog.putTemplate(SPELL, SpellEngine.EFFECT_ACTIVATE_OBJECT, 0, 0, 0, 0, 0, 20f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, action, 0, 0);
        world.spells.rules.scriptTargets.noteTarget(SPELL, OBJECT_NEAR_CASTER);
        world.spells.rules.scriptTargets.add(SPELL, 0, OBJECT, 0);
        p.spells.add(SPELL);
    }

    private void cast() {
        client.clear();
        client.castSpell(world, SPELL, 1, p.guid);
        assertTrue(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    private boolean vanished(GameObject go) {
        return packets(Opcodes.SMSG_DESTROY_OBJECT).stream().anyMatch(b -> new WowBuffer(b).getU64() == go.guid);
    }

    /** TP-SL34-743 */
    @Test
    void aLauncherShouldFireAndOnlyTheNearestOne() {
        GameObject near = object(GameObjectUse.TYPE_GOOBER, 3);
        object(GameObjectUse.TYPE_GOOBER, 8);
        spell(3);
        cast();
        List<byte[]> seen = packets(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM);
        assertEquals(1, seen.size());
        WowBuffer b = new WowBuffer(seen.get(0));
        assertEquals(near.guid, b.getU64());
        assertEquals(2, b.getU32());
    }

    /** TP-SL34-743 */
    @Test
    void aRiftShouldDisappearAndComeBack() {
        GameObject rift = object(GameObjectUse.TYPE_SPELL_FOCUS, 3);
        rift.respawnDelayMs = 5_000;
        spell(15);
        cast();
        assertTrue(vanished(rift));
        assertFalse(rift.spawned);
        run(6_000);
        assertTrue(rift.spawned);
    }

    /** TP-SL34-744 */
    @Test
    void aDoorThatIsBlownUpShouldStayOpenForEveryone() {
        GameObject door = object(GameObjectUse.TYPE_DOOR, 3);
        spell(12);
        cast();
        assertEquals(GameObjectUse.STATE_ACTIVE_ALTERNATIVE, door.state);
        assertEquals(GameObjectUse.GO_FLAG_IN_USE, door.flags & GameObjectUse.GO_FLAG_IN_USE);
        assertTrue(client.saw(Opcodes.SMSG_UPDATE_OBJECT) || client.saw(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));
        spell(13);
        cast();
        assertEquals(GameObjectUse.STATE_READY, door.state);
    }

    /** TP-SL34-744 */
    @Test
    void aPortalShouldOpenForAWhile() {
        int[] data = new int[3];
        data[BUTTON_CLOSES] = 10 << 16;
        GameObject portal = object(GameObjectUse.TYPE_BUTTON, 3, data);
        spell(8);
        cast();
        assertEquals(GameObjectUse.STATE_ACTIVE, portal.state);
        run(11_000);
        assertEquals(GameObjectUse.STATE_READY, portal.state);
    }

    /** TP-SL34-744 */
    @Test
    void locksAndInertObjectsShouldFollowTheSpell() {
        GameObject cage = object(GameObjectUse.TYPE_DOOR, 3);
        spell(7);
        cast();
        assertEquals(GameObjectUse.GO_FLAG_LOCKED, cage.flags);
        spell(9);
        cast();
        assertEquals(0, cage.flags & GameObjectUse.GO_FLAG_LOCKED);
        assertEquals(GameObjectUse.STATE_ACTIVE, cage.state);
        spell(18);
        cast();
        assertEquals(GameObjectUse.GO_FLAG_LOCKED, cage.flags);
        assertEquals(GameObjectUse.STATE_READY, cage.state);
        spell(6);
        cast();
        assertEquals(0, cage.flags);
        spell(16);
        cast();
        assertEquals(GameObjectUse.GO_FLAG_NO_INTERACT, cage.flags);
        spell(17);
        cast();
        assertEquals(0, cage.flags);
        spell(14);
        cast();
        assertEquals(0, cage.flags, "nothing is known about this one");
    }

    /** TP-SL34-744 */
    @Test
    void aShrineShouldAnswerTheThirdEffectOfADrinkWhenNothingIsNamed() {
        GameObject shrine = object(GameObjectUse.TYPE_SPELL_FOCUS, 3, CoinFromOre.SPELL_FOCUS_COOKING, 20);
        world.spells.catalog.putTemplate(DRINK, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0, 0, 0, 0, 20f, 0,
                0, 0, 60_000, 0, 0, 0, 0, SpellEngine.EFFECT_ACTIVATE_OBJECT, 0, 0, 0, 0, 0, 0, 0, 4);
        world.spells.rules.scriptTargets.noteTargets(DRINK, 1, 0, OBJECT_NEAR_CASTER);
        p.spells.add(DRINK);
        Item meat = new Item(world.nextItemGuid(), MEAT);
        meat.slot = 23;
        meat.count = 1;
        p.items.put(Guid.low(meat.guid), meat);
        client.clear();
        client.castSpell(world, DRINK, 1, p.guid);
        List<byte[]> seen = packets(Opcodes.SMSG_GAMEOBJECT_CUSTOM_ANIM);
        assertEquals(1, seen.size());
        assertEquals(shrine.guid, new WowBuffer(seen.get(0)).getU64());
        assertTrue(p.hasAura(DRINK));
    }

    /** TP-SL34-746 */
    @Test
    void aStompWithoutSecondEffectShouldHurtEveryoneItStuns() {
        Creature near = npc(FOE_FACTION, 3);
        Creature far = npc(FOE_FACTION, 5);
        world.spells.catalog.putTemplate(SPELL, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, 0f, 0,
                0, 0, 5_000, 0, 0, 0, 0, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 5, 5, 0, 0, 0, 0, 0);
        world.spells.rules.area.put(SPELL, new AreaTargets.Row(new int[] {CASTER_SRC, 0, CASTER_SRC},
                new int[] {FOES_AROUND, 0, FOES_AROUND}, new float[] {8, 0, 8}, new int[3], new float[] {1, 1, 1}, 0,
                false, false));
        p.spells.add(SPELL);
        int first = near.health();
        int second = far.health();
        cast();
        assertTrue(near.hasAura(SPELL) && far.hasAura(SPELL));
        assertEquals(first - 5, near.health());
        assertEquals(second - 5, far.health());
    }

    /** TP-SL34-745 */
    @Test
    void aTrapThatIsDisturbedShouldGoOffOnceItIsReadyAgain() {
        object(GameObjectUse.TYPE_TRAP, 3, 0, 0, 0, TRAP_SPELL);
        spell(TRAP_SPELL, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 0);
        run(500);
        assertFalse(p.hasAura(TRAP_SPELL), "it waits for nobody");
        spell(5);
        cast();
        assertTrue(p.hasAura(TRAP_SPELL));
        p.auras.clear();
        cast();
        assertFalse(p.hasAura(TRAP_SPELL), "four seconds between two");
        run(4_100);
        cast();
        assertTrue(p.hasAura(TRAP_SPELL));
    }

    /** TP-SL34-745 */
    @Test
    void anObjectThatWasClickedShouldServeASpellThatLooksForNone() {
        GameObject clicked = object(GameObjectUse.TYPE_DOOR, 3);
        world.spells.catalog.putTemplate(SPELL, SpellEngine.EFFECT_ACTIVATE_OBJECT, 0, 0, 0, 0, 0, 20f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 12, 0, 0);
        p.spells.add(SPELL);
        cast();
        assertEquals(GameObjectUse.STATE_READY, clicked.state, "nobody named it");
        WowBuffer b = new WowBuffer(32);
        b.putU32(SPELL);
        b.putU8(1);
        b.putU32(SpellCastTargets.GAMEOBJECT);
        b.putPackedGuid(clicked.guid);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
        assertEquals(GameObjectUse.STATE_ACTIVE_ALTERNATIVE, clicked.state);
    }
}
