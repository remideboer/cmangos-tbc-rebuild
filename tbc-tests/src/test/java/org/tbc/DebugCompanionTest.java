package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.debug.DebugInspect;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** What inspect_player tells about a companion: the client tests write its health and mana beside a fight. */
class DebugCompanionTest extends NpcScriptFixture {
    @Test
    void healthAndManaOfACompanion() {
        world.characters.save(world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_PRIEST,
                0, 1, 1, 1, 1, 0, world.objectMgr));
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 3_000);
        body.setHealth(3_000);
        body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 900);
        body.setInt(UpdateFields.UNIT_FIELD_POWER1, 120);
        String json = DebugInspect.inspectPlayer(world, p.name);
        assertTrue(json.contains("\"name\":\"Helper\""), json);
        assertTrue(json.contains("\"health\":3000,\"mana\":120,"), json);
    }
}
