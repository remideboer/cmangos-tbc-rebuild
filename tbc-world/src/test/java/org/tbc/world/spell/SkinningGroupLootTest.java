package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.content.LootRow;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A skinning group whose chances sum to 100 yields one hide, the way CMaNGOS rolls the group. */
class SkinningGroupLootTest {
    private static final int LIGHT_LEATHER = 2318;
    private static final int RUINED_SCRAPS = 2934;

    @Test
    void openWhenGroupChancesSumTo100ShouldAlwaysIncludeOneHide() {
        ObjectMgr objects = new ObjectMgr();
        objects.skinning.lootIdByEntry.put(113, 113);
        objects.skinning.rows.put(113, List.of(
                new LootRow(LIGHT_LEATHER, 40f, 1, 1, false, 1),
                new LootRow(RUINED_SCRAPS, 60f, 1, 1, false, 1)));
        Player skinner = new Player();
        skinner.guid = 7;
        Creature boar = new Creature();
        boar.guid = 11;
        boar.entry = 113;
        SpellEngine engine = new SpellEngine();
        for (int i = 0; i < 40; i++) {
            boar.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_SKINNABLE);
            boar.skinned = false;
            Skinning.open(engine, skinner, boar, objects, () -> 1, (op, payload) -> {});
            assertEquals(1, boar.lootItems.size());
            int item = boar.lootItems.get(0).itemId();
            assertTrue(item == LIGHT_LEATHER || item == RUINED_SCRAPS);
        }
    }
}
