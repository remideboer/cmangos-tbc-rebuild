package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.ai.EventAi.Script;
import org.tbc.world.ai.EventCreatureAI;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellScriptTargets;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-064..068: enemies that damage alone cannot kill, and the stone or salve that ends them. */
class DeathPreventionTest {
    private static final Account ACC = new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86");
    private static final int SERVANT = 7670;
    private static final int STONE = 141858;
    private static final int SHACKLE_SHATTER = 10835;
    private static final int FEL_CURSE = 12938;
    private static final int FEL_SALVE = 11582;
    private static final int BLAST = 99_001;
    private static final int NEAR_CASTER = 38;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void login() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(ACC);
        client.login(world, world.characters
                .create(ACC.id(), "Shatter", 1, 1, 0, 1, 1, 1, 1, 0, world.objectMgr).guid);
        p = client.session().player();
        p.level = 70;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 50_000);
        p.setHealth(50_000);
        world.spells.catalog.putTemplate(BLAST, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 1, 0, 2_000, 2_000, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        p.spells.add(BLAST);
    }

    /** TP-SL34-064 */
    @Test
    void theServantStaysAtOneHealthAndKeepsFighting() {
        Creature c = servant();
        client.castSpell(world, BLAST, 1, c.guid);
        assertEquals(1, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        run(3_000);
        client.clear();
        client.castSpell(world, BLAST, 2, c.guid);
        run(12_000);
        assertEquals(1, c.health(), "no way back to full health while the fight goes on");
        assertTrue(c.inCombat);
        assertEquals(p.guid, c.victim);
        assertTrue(client.saw(Opcodes.SMSG_ATTACKERSTATEUPDATE), "still hits");
        assertFalse(c.lootable);
    }

    /** TP-SL34-065: the wire answer is the shatter spell on the Servant, a corpse and the kill on the quest. */
    @Test
    void theStoneOfBindingKillsTheWeakenedServantAndCountsForTheQuest() {
        GameObject stone = stone();
        Creature c = servant();
        world.objectMgr.quests.put(2681, new QuestTemplate(2681, "The Stones That Bind Us", 1, 0, 0, "", "",
                SERVANT, 9, 0, 0, 1, 0, 0, 0));
        p.questLogId[0] = 2681;
        client.castSpell(world, BLAST, 1, c.guid);
        run(1_000);
        client.clear();
        use(stone);

        WowBuffer go = new WowBuffer(client.payload(Opcodes.SMSG_SPELL_GO));
        go.getPackedGuid();
        go.getPackedGuid();
        assertEquals(SHACKLE_SHATTER, go.getU32());
        go.getU16();
        go.getU32();
        assertEquals(1, go.getU8(), "one target");
        assertEquals(c.guid, go.getU64());
        assertFalse(c.alive());
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
        assertTrue(client.saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
    }

    /** TP-SL34-065: a healthy Servant shrugs it off, and without one in reach the stone does nothing. */
    @Test
    void theStoneDoesNothingToAHealthyOrDistantServant() {
        GameObject stone = stone();
        Creature c = servant();
        world.engage(c, p);
        run(1_000);
        use(stone);
        assertTrue(c.alive());
        assertEquals(1_000, c.health());

        p.relocate(p.x + 60, p.y, p.z, p.o);
        stone.relocate(p.x, p.y, p.z, 0f);
        client.clear();
        use(stone);
        assertFalse(client.saw(Opcodes.SMSG_SPELL_GO));
    }

    /** TP-SL34-066: the salve lifts the protection of the demon next to the player and has more than one charge. */
    @Test
    void felSalveMakesTheDemonMortalAndLosesOneCharge() {
        Creature grol = creature(7665, script(EventAi.EVENT_SPAWNED, 0, 0, 0, prevent(1), Action.none()),
                script(EventAi.EVENT_SPELLHIT, 0, FEL_CURSE, -1, prevent(0), Action.none()));
        target(FEL_CURSE, 7665, 2);
        Item salve = salve();
        client.castSpell(world, BLAST, 1, grol.guid);
        run(500);
        assertEquals(1, grol.health());

        client.clear();
        useItem(salve);
        assertEquals(-4, client.valuesField(UpdateBuilder.itemGuid(salve), UpdateFields.ITEM_FIELD_SPELL_CHARGES));
        assertFalse(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        client.castSpell(world, BLAST, 2, grol.guid);
        assertFalse(grol.alive());
        assertTrue(p.items.containsValue(salve));

        client.clear();
        useItem(salve);
        assertEquals(0x0B, client.payload(Opcodes.SMSG_CAST_RESULT)[4] & 0xFF, "no living demon left: bad targets");
        assertEquals(-4, salve.charges[0], "a refused cast costs nothing");

        salve.charges[0] = -1;
        creature(7665, script(EventAi.EVENT_SPAWNED, 0, 0, 0, prevent(1), Action.none()));
        useItem(salve);
        assertFalse(p.items.containsValue(salve), "gone with the last charge");
    }

    /** TP-SL34-067: Mana Warp: a script may let its creature die while it is still protected. */
    @Test
    void aScriptThatDiesEndsAProtectedCreature() {
        Creature c = creature(16530, script(EventAi.EVENT_SPAWNED, 0, 0, 0, prevent(1), Action.none()),
                script(EventAi.EVENT_HP, 0, 10, 0, new Action(EventAi.ACTION_DIE, 0, 0, 0), Action.none()));
        client.castSpell(world, BLAST, 1, c.guid);
        assertTrue(c.alive());
        client.clear();
        run(1_000);
        assertFalse(c.alive());
        assertEquals(0, client.valuesField(c.guid, UpdateFields.UNIT_FIELD_HEALTH));
    }

    /** TP-SL34-068: Rift Spawn: a creature that sends itself away is gone from the screen. */
    @Test
    void aScriptThatDespawnsTakesTheCreatureAway() {
        Creature c = creature(6492, script(EventAi.EVENT_SPAWNED, 0, 0, 0, prevent(1), Action.none()),
                script(EventAi.EVENT_HP, 0, 10, 0, new Action(EventAi.ACTION_FORCE_DESPAWN, 2_000, 0, 0),
                        Action.none()));
        client.heartbeat(world, p.x + 1, p.y, p.z, p.o);
        assertTrue(client.sawCreateObject(c.guid));
        client.castSpell(world, BLAST, 1, c.guid);
        client.clear();
        run(1_500);
        assertFalse(client.saw(Opcodes.SMSG_DESTROY_OBJECT));
        run(2_000);
        assertEquals(c.guid, new WowBuffer(client.payload(Opcodes.SMSG_DESTROY_OBJECT)).getU64());
        assertFalse(client.saw(Opcodes.SMSG_QUESTUPDATE_ADD_KILL));
    }

    /** TP-SL34-069: what a script does once per fight comes back in the next fight and after a respawn. */
    @Test
    void theServantWeakensAgainInTheNextFightAndAfterARespawn() {
        GameObject stone = stone();
        Creature c = servant();
        client.castSpell(world, BLAST, 1, c.guid);
        run(1_000);
        world.combat.evade(c, EventAi.NOOP);
        run(5_000);
        assertEquals(1_000, c.health());
        client.castSpell(world, BLAST, 2, c.guid);
        run(1_000);
        use(stone);
        assertFalse(c.alive(), "weak again in the second fight");

        c.respawnAtMs = world.nowMs() + 1_000;
        run(2_000);
        assertEquals(1_000, c.health());
        client.castSpell(world, BLAST, 3, c.guid);
        assertEquals(1, c.health(), "protected again after the respawn");
        run(1_000);
        use(stone);
        assertFalse(c.alive());
    }

    /** TP-SL34-069: the same creature shouts at every new attacker, not only at the first one. */
    @Test
    void anAggroLineRunsInEveryFight() {
        int[] shouts = {0};
        Creature c = creature(7667, script(EventAi.EVENT_AGGRO, 0, 0, 0, Action.cast(BLAST, 0), Action.none()));
        EventAi.SpellCast count = (cr, t, id) -> shouts[0]++;
        for (int fight = 1; fight <= 2; fight++) {
            c.eventAi.onAggro(c, p, count);
            assertEquals(fight, shouts[0]);
            c.eventAi.onEvade(c, count);
            c.eventAi.onReachedHome(c, count);
        }
    }

    /** creature_ai_scripts 767001..767005. */
    private Creature servant() {
        target(SHACKLE_SHATTER, SERVANT, 1);
        return creature(SERVANT, script(EventAi.EVENT_SPAWNED, 0, 0, 0, prevent(1), phase(0)),
                script(EventAi.EVENT_HP, 0, 5, 0, phase(1), Action.none()),
                script(EventAi.EVENT_SPELLHIT, 1, SHACKLE_SHATTER, -1, prevent(0),
                        new Action(EventAi.ACTION_DIE, 0, 0, 0)));
    }

    private Creature creature(int entry, Script... scripts) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Demon", 1, 14, 1_000, 8, 0, "", "", 0));
        Creature c = world.objectMgr.spawnCreature(entry, p.mapId, p.x + 2, p.y, p.z, 0f, world.scripts);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 1_000);
        c.setHealth(1_000);
        c.eventAi = new EventAi(() -> 0);
        c.eventAi.load(List.of(scripts));
        c.ai = new EventCreatureAI();
        c.eventAi.onSpawned(c, EventAi.NOOP);
        world.map(p.mapId, p.instanceId).add(c);
        return c;
    }

    private static Script script(int event, int notInPhases, int p1, int p2, Action a1, Action a2) {
        return new Script(event, notInPhases, 100, 0, p1, p2, 0, 0, a1, a2, Action.none());
    }

    private static Action prevent(int on) {
        return new Action(EventAi.ACTION_SET_DEATH_PREVENTION, on, 0, 0);
    }

    private static Action phase(int to) {
        return new Action(EventAi.ACTION_SET_PHASE, to, 0, 0);
    }

    private void target(int spell, int entry, int school) {
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_DUMMY, 0, school, 0, 0, 0, 40f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        world.spells.rules.scriptTargets.noteTarget(spell, NEAR_CASTER);
        world.spells.rules.scriptTargets.add(spell, SpellScriptTargets.TYPE_CREATURE, entry, 0);
    }

    /** Stone of Binding: dbscripts_on_go_template_use casts the shatter spell with SOURCE_TARGETS_SELF. */
    private GameObject stone() {
        world.objectMgr.gameObjects.put(STONE, new GameObjectTemplate(STONE, GameObjectUse.TYPE_GOOBER, 1,
                "Stone of Binding", "", "", "", new int[24], 1f, 0));
        world.objectMgr.dbScriptStore.add(new Step(DbScriptStore.GAMEOBJECT_TEMPLATE, STONE, 0, 15, SHACKLE_SHATTER,
                0, 0, 0, 0, 4, 0, 0, 0, 0, 0f, 0, 0, 0, 0, 0f, 0));
        GameObject go = new GameObject();
        go.guid = Guid.HIGH_GAMEOBJECT | 9_077L;
        go.entry = STONE;
        go.type = GameObjectUse.TYPE_GOOBER;
        go.relocate(p.x, p.y + 1, p.z, 0f);
        world.map(p.mapId, p.instanceId).add(go);
        return go;
    }

    private Item salve() {
        ItemTemplate t = new ItemTemplate();
        t.entry = FEL_SALVE;
        t.name = "Fel Salve";
        t.spellId[0] = FEL_CURSE;
        t.spellCharges[0] = -5;
        world.objectMgr.items.put(FEL_SALVE, t);
        Item it = new Item(world.nextItemGuid(), FEL_SALVE);
        it.slot = 23;
        p.items.put((int) it.guid, it);
        return it;
    }

    private void useItem(Item it) {
        WowBuffer use = new WowBuffer(20);
        use.putU8(255);
        use.putU8(it.slot);
        use.putU8(0);
        use.putU8(1);
        use.putU64(UpdateBuilder.itemGuid(it));
        use.putU32(0);
        client.handle(world, Opcodes.CMSG_USE_ITEM, use.array());
    }

    private void use(GameObject go) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(go.guid);
        client.handle(world, Opcodes.CMSG_GAMEOBJ_USE, b.array());
    }

    private void run(int ms) {
        for (int t = 0; t < ms; t += 100) {
            world.advanceMs(100);
            world.tick(100);
        }
    }
}
