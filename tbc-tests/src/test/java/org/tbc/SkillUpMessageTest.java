package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.LootRow;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.profession.CoinFromOre;
import org.tbc.world.spell.GameObjectUse;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-1320 to 1322, D-112: the client learns of every point of a profession at once. It writes "Your skill in
 * Cooking has increased to 2." by itself when the field of the skill changes; the server has no packet for that line.
 */
class SkillUpMessageTest extends NpcScriptFixture {
    private static final int STRINGY_WOLF_MEAT = 2672;
    private static final int SKINNING = 8_613;
    private static final int HIDES = 74_100;
    private static final int HIDE = 74_003;

    @BeforeEach
    void theWorldStepsThisConnection() {
        world.addSession(client.session());
    }

    /** What the client was last told: the value in the low half, the maximum in the high half. */
    private int shown(int skill) {
        return client.valuesField(p.guid, p.skills.skillFields(skill).get(1));
    }

    private static int bar(int value, int max) {
        return max << 16 | value;
    }

    private void fire() {
        GameObject fire = new GameObject();
        fire.guid = Guid.HIGH_GAMEOBJECT | 990_001L;
        fire.type = GameObjectUse.TYPE_SPELL_FOCUS;
        fire.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
        fire.spellFocusDist = 10;
        fire.relocate(p.x, p.y, p.z, 0f);
        map.add(fire);
    }

    private void meat(int count) {
        Item meat = new Item(world.nextItemGuid(), STRINGY_WOLF_MEAT);
        meat.slot = p.firstFreeBagSlot();
        meat.count = count;
        p.items.put(Guid.low(meat.guid), meat);
    }

    private void cook() {
        client.clear();
        client.castSpell(world, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1, 0);
        run(200);
        assertTrue(client.saw(Opcodes.SMSG_ITEM_PUSH_RESULT), "You create: [Charred Wolf Meat]");
    }

    /** TP-SL34-1320 */
    @Test
    void threeOrangeMealsShowCookingTwoThreeAndFourWithoutAnyFight() {
        fire();
        meat(3);
        assertEquals(1, p.skills.skillValue(Content.SKILL_COOKING));

        for (int skill = 2; skill <= 4; skill++) {
            cook();
            assertEquals(bar(skill, 75), shown(Content.SKILL_COOKING), "one message for each meal");
            client.clear();
            run(1_000);
            assertThrows(AssertionError.class, () -> shown(Content.SKILL_COOKING), "sent once, not every step");
        }
    }

    /** TP-SL34-1321 */
    @Test
    void aMealThatTeachesNothingShowsNothing() {
        fire();
        meat(1);
        p.skills.learnSkill(Content.SKILL_COOKING, 75, 75, 1);
        run(200);

        cook();

        assertThrows(AssertionError.class, () -> shown(Content.SKILL_COOKING));
    }

    /** TP-SL34-1322 */
    @Test
    void aSkinnedBeastShowsTheNewSkinningSkill() {
        ItemTemplate hide = new ItemTemplate();
        hide.entry = HIDE;
        hide.name = "Hide";
        hide.stackable = 20;
        world.objectMgr.items.put(HIDE, hide);
        world.objectMgr.skinning.rows.put(HIDES, List.of(new LootRow(HIDE, 100f, 1, 1)));
        world.spells.rules.locks.roll((low, high) -> high);
        spell(SKINNING, SpellEngine.EFFECT_SKINNING, 0, 0, 1_500);
        p.spells.add(SKINNING);
        p.skills.learnSkill(Content.SKILL_SKINNING, 1, 75, 1);
        run(200);
        Creature beast = npc(MONSTER, 3);
        world.objectMgr.skinning.lootIdByEntry.put(beast.entry, HIDES);
        beast.setHealth(0);
        beast.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_SKINNABLE);

        WowBuffer b = new WowBuffer(32);
        b.putU32(SKINNING);
        b.putU8(1);
        b.putU32(SpellCastTargets.UNIT);
        b.putPackedGuid(beast.guid);
        client.handle(world, Opcodes.CMSG_CAST_SPELL, b.array());
        run(1_700);

        assertTrue(client.saw(Opcodes.SMSG_LOOT_RESPONSE));
        assertFalse(p.inCombat);
        assertEquals(bar(2, 75), shown(Content.SKILL_SKINNING));
    }
}
