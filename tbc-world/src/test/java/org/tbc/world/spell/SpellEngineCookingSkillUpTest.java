package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.profession.CoinFromOre;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Cooking CREATE_ITEM success raises Cooking 185 via SkillLineAbility. */
class SpellEngineCookingSkillUpTest {

    @Test
    void castWhenCharredWolfMeatSucceedsShouldRaiseCookingSkill() {
        SpellEngine eng = SpellEngine.alwaysHit(
                SpellWiring.defaults().withSkillLineAbilities(SkillLineAbility.seeded()));
        Player p = new Player();
        p.setHealth(100);
        p.guid = 1L;
        p.spells.add(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT);
        p.skills.learnSkill(Content.SKILL_COOKING, 1, 75, 1);
        p.relocate(0f, 0f, 0f, 0f);
        Item meat = new Item(50L, SpellProfessionSeed.REAGENT_STRINGY_WOLF_MEAT);
        meat.bag = 0;
        meat.slot = p.firstFreeBagSlot();
        meat.count = 1;
        p.items.put(Guid.low(meat.guid), meat);
        GameMap map = new GameMap(0, 0);
        map.add(p);
        GameObject fire = new GameObject();
        fire.guid = Guid.HIGH_GAMEOBJECT | 9L;
        fire.type = GameObjectUse.TYPE_SPELL_FOCUS;
        fire.spellFocusId = CoinFromOre.SPELL_FOCUS_COOKING;
        fire.spellFocusDist = 10;
        fire.relocate(0f, 0f, 0f, 0f);
        map.add(fire);
        assertTrue(eng.cast(p, map, 0, CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, 1,
                new WowBuffer(new byte[0]), (op, pay) -> {}));
        assertEquals(2, p.skills.skillValue(Content.SKILL_COOKING));
    }
}
