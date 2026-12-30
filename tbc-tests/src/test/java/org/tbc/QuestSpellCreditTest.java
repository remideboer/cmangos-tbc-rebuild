package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.GameObjectTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.QuestExtras;
import org.tbc.world.content.QuestTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Group;
import org.tbc.world.content.Spawn;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellScriptTargets;
import org.tbc.world.world.World;

/** TP-SL34-726 to 733: quests that ask for a spell or an item on somebody or something. */
class QuestSpellCreditTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int QUEST = 9447;
    private static final int SALVE = 29314;
    private static final int SALVE_ITEM = 22962;
    private static final int TOMB = 181653;
    private static final int NEAR_CASTER = 38;
    private static final int OBJECT_NEAR_CASTER = 40;
    private static final int AT_PLACE = 46;
    private static final int CASTER_AREA = 22;
    private static final int NAMED_AT_CASTER = 7;
    private static final int OBJECT_MARK = 0x80000000;

    private record Step(int entry, int count, int required, long guid) {
    }

    /** What the client writes on the screen: "Injured Warrior: 1/2". */
    private static List<Step> steps(WowClientDouble c) {
        return java.util.stream.IntStream.range(0, c.opcodes.size())
                .filter(i -> c.opcodes.get(i) == Opcodes.SMSG_QUESTUPDATE_ADD_KILL)
                .mapToObj(i -> new WowBuffer(c.payloads.get(i))).map(b -> {
                    b.getU32();
                    return new Step(b.getU32(), b.getU32(), b.getU32(), b.getU64());
                }).toList();
    }

    private void take(int objective, int count, QuestExtras extras) {
        world.objectMgr.quests.put(QUEST, new QuestTemplate(QUEST, "Quest", 1, 0, 0, "", "", objective, count));
        world.objectMgr.questExtras.put(QUEST, extras);
        p.questLogId[0] = QUEST;
        p.questLogCounts[0][0] = 0;
        p.spells.add(SALVE);
        client.clear();
    }

    private static QuestExtras asks(int spell, int flags) {
        return new QuestExtras(spell, 0, flags, 0, 0, 0f, 0f, 0, 0, 0, 0);
    }

    private boolean done() {
        return client.saw(Opcodes.SMSG_QUESTUPDATE_COMPLETE);
    }

    private int logState() {
        return p.getInt(UpdateFields.PLAYER_QUEST_LOG_1_1 + 1) & 0xFF;
    }

    /** TP-SL34-726 */
    @Test
    void theSpellOnTheRightCreatureShouldCountAndAKillShouldNot() {
        Creature patient = npc(FRIENDLY, 3);
        Creature other = npc(FRIENDLY, 4);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(patient.entry, 2, asks(SALVE, 0));

        world.content.killedMonsterCredit(p, map, patient, client.session()::send);
        client.castSpell(world, SALVE, 1, other.guid);
        assertEquals(List.of(), steps(client));

        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(List.of(new Step(patient.entry, 1, 2, patient.guid)), steps(client));
        assertFalse(done());

        client.clear();
        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(List.of(new Step(patient.entry, 2, 2, patient.guid)), steps(client));
        assertTrue(done());
        assertEquals(Content.QUEST_STATE_COMPLETE, logState());
        client.clear();
        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(List.of(), steps(client));
    }

    /** TP-SL34-727 */
    @Test
    void theItemOfTheQuestShouldCountLikeItsSpell() {
        Creature patient = npc(FRIENDLY, 3);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(patient.entry, 1, asks(SALVE, 0));
        ItemTemplate t = new ItemTemplate();
        t.entry = SALVE_ITEM;
        t.spellId[0] = SALVE;
        world.objectMgr.items.put(SALVE_ITEM, t);
        Item salve = new Item(world.nextItemGuid(), SALVE_ITEM);
        salve.slot = 23;
        p.items.put((int) salve.guid, salve);

        WowBuffer b = new WowBuffer(48);
        b.putU8(255);
        b.putU8(salve.slot);
        b.putU8(0);
        b.putU8(1);
        b.putU64(UpdateBuilder.itemGuid(salve));
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(patient.guid);
        client.handle(world, Opcodes.CMSG_USE_ITEM, b.array());

        assertEquals(List.of(new Step(patient.entry, 1, 1, patient.guid)), steps(client));
        assertTrue(done());
    }

    /** TP-SL34-728 */
    @Test
    void anObjectShouldCountWhenTheSpellIsForItOrLooksForIt() {
        GameObject tomb = object(3);
        object(30);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(-TOMB, 2, asks(SALVE, 0));
        world.content.useGameObject(p, map, tomb, client.session()::send);
        assertEquals(List.of(), steps(client), "a click is not the spell");

        WowBuffer b = new WowBuffer(32);
        b.putU32(SALVE);
        b.putU8(1);
        b.putU32(SpellCastTargets.GAMEOBJECT);
        b.putPackedGuid(tomb.guid);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
        assertEquals(List.of(new Step(TOMB | OBJECT_MARK, 1, 2, tomb.guid)), steps(client));

        client.clear();
        world.spells.rules.scriptTargets.noteTargets(SALVE, OBJECT_NEAR_CASTER, 0, 0);
        world.spells.rules.scriptTargets.add(SALVE, 0, TOMB, 0);
        client.castSpell(world, SALVE, 1, 0);
        assertEquals(List.of(new Step(TOMB | OBJECT_MARK, 2, 2, tomb.guid)), steps(client));
        assertTrue(done());
    }

    private GameObject object(float away) {
        world.objectMgr.gameObjects.put(TOMB, new GameObjectTemplate(TOMB, 5, 1, "Tomb", "", "", "", new int[24], 1f));
        GameObject go = world.objectMgr.spawnGameObject(
                new Spawn(TOMB + (int) away, TOMB, p.mapId, p.x + away, p.y, p.z, 0f));
        map.add(go);
        return go;
    }

    /** TP-SL34-729 */
    @Test
    void theGroupShouldShareTheCreditOfAQuestThatCanBeShared() {
        Creature patient = npc(FRIENDLY, 3);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(patient.entry, 5, asks(SALVE, QuestExtras.SHARABLE));
        WowClientDouble other = enter(new World.Account(2, "MATE", new byte[40], 3, 1, "Win", "x86"), "Mate", 1);
        var mate = other.session().player();
        mate.relocate(p.x + 5, p.y, p.z, 0f);
        mate.questLogId[0] = QUEST;
        Group group = new Group();
        group.members.addAll(List.of(p, mate));
        p.group = group;
        mate.group = group;

        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(1, steps(client).size());
        assertEquals(List.of(new Step(patient.entry, 1, 5, patient.guid)), steps(other));

        world.objectMgr.questExtras.put(QUEST, asks(SALVE, 0));
        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(2, steps(client).size());
        assertEquals(1, steps(other).size(), "not a quest to share");

        world.objectMgr.questExtras.put(QUEST, asks(SALVE, QuestExtras.SHARABLE));
        mate.relocate(p.x + 200, p.y, p.z, 0f);
        client.castSpell(world, SALVE, 1, patient.guid);
        assertEquals(1, steps(other).size(), "too far away");
    }

    /** TP-SL34-730 */
    @Test
    void aSpellThatCreditsAKillOrEndsAQuestShouldReachTheClient() {
        int raptor = 23727;
        take(raptor, 1, asks(0, 0));
        lands(SpellEngine.EFFECT_KILL_CREDIT_GROUP, raptor);
        assertEquals(List.of(new Step(raptor, 1, 1, 0)), steps(client));
        assertTrue(done());

        p.questLogState[0] = 0;
        take(0, 0, QuestExtras.explore());
        lands(SpellEngine.EFFECT_QUEST_COMPLETE, QUEST);
        assertEquals(List.of(), steps(client), "there is nobody to name");
        assertTrue(done());
        assertEquals(Content.QUEST_STATE_COMPLETE, logState());

        p.questLogState[0] = 0;
        client.clear();
        lands(SpellEngine.EFFECT_QUEST_FAIL, QUEST);
        assertEquals(QUEST, new WowBuffer(client.payload(Opcodes.SMSG_QUESTUPDATE_FAILED)).getU32());
        assertEquals(Content.QUEST_STATE_FAIL, logState());
    }

    private void lands(int effect, int misc) {
        world.spells.catalog.putTemplate(BOLT, effect, 0, 1, 0, 0, 0, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, misc, 0, 0);
        p.spells.add(BOLT);
        client.castSpell(world, BOLT, 1, p.guid);
    }

    /** TP-SL34-731 */
    @Test
    void aPlaceToFindAndEnemiesToKillShouldBothBeNeeded() {
        Creature whelp = npc(MONSTER, 3);
        int trigger = 45;
        world.objectMgr.areaTriggerQuests.put(trigger, QUEST);
        take(whelp.entry, 1, QuestExtras.explore());

        world.content.killedMonsterCredit(p, map, whelp, client.session()::send);
        assertEquals(1, steps(client).size());
        assertFalse(done(), "the place is still to be found");

        client.clear();
        p.questLogCounts[0][0] = 0;
        world.content.exploreAreaTrigger(p, map, trigger, client.session()::send);
        assertEquals(List.of(), steps(client), "a place is no kill");
        assertTrue(done(), "the client says that an objective is done");
        assertEquals(0, logState());
        client.clear();
        world.content.exploreAreaTrigger(p, map, trigger, client.session()::send);
        assertFalse(done());

        world.content.killedMonsterCredit(p, map, whelp, client.session()::send);
        assertEquals(Content.QUEST_STATE_COMPLETE, logState());
    }

    /** TP-SL34-732 */
    @Test
    void aSpellForAPlaceShouldAlsoReachTheCreatureItLooksFor() {
        npc(FRIENDLY, 2);
        Creature emissary = npc(FRIENDLY, 5);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(emissary.entry, 1, asks(SALVE, 0));
        world.spells.rules.scriptTargets.noteTargets(SALVE, AT_PLACE, NEAR_CASTER, 0);
        world.spells.rules.scriptTargets.add(SALVE, SpellScriptTargets.TYPE_CREATURE, emissary.entry, 0);

        client.castSpell(world, SALVE, 1, 0);
        assertEquals(List.of(new Step(emissary.entry, 1, 1, emissary.guid)), steps(client));
    }

    /** TP-SL34-733 */
    @Test
    void anAreaForNamedCreaturesShouldReachThemAllAndNobodyElse() {
        Creature crate = npc(FRIENDLY, 3);
        Creature second = place(crate.entry, 5);
        Creature bystander = npc(MONSTER, 4);
        place(crate.entry, 25);
        spell(SALVE, SpellEngine.EFFECT_DUMMY, 0, 0);
        take(crate.entry, 5, asks(SALVE, 0));
        world.spells.rules.scriptTargets.add(SALVE, SpellScriptTargets.TYPE_CREATURE, crate.entry, 0);
        world.spells.rules.area.put(SALVE, new AreaTargets.Row(new int[] {CASTER_AREA, 0, 0},
                new int[] {NAMED_AT_CASTER, 0, 0}, new float[] {10, 0, 0}, new int[3], new float[3], 0, false, false));

        client.castSpell(world, SALVE, 1, 0);
        assertEquals(List.of(new Step(crate.entry, 1, 5, crate.guid), new Step(crate.entry, 2, 5, second.guid)),
                steps(client));
        assertFalse(bystander.inCombat);
    }
}
