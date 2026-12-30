package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-172: effects 32, 140, 141 and 142 start their second spell, and the client sees who casts it. */
class ForcedSpellTest extends NpcScriptFixture {
    private static final int FIRST = 990_401;
    private static final int WORTH = 300;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 8);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
    }

    @Test
    void aMissileBringsItsLoad() {
        first(SpellEngine.EFFECT_TRIGGER_MISSILE, 0);
        cast();
        assertEquals(1, casts(foe, BOLT));
        assertEquals(500_000 - 20, p.health());
    }

    /** Doom Bolt of the Dragonmaw Wind Reavers. */
    @Test
    void aSpellWithValueIsWorthWhatTheFirstOneIs() {
        first(SpellEngine.EFFECT_TRIGGER_SPELL_WITH_VALUE, WORTH);
        cast();
        assertEquals(1, casts(foe, BOLT));
        assertEquals(500_000 - WORTH, p.health());
    }

    /** Lightning Prod of the Coilskar Wranglers. */
    @Test
    void aForcedPlayerCastsTheSpellItself() {
        first(SpellEngine.EFFECT_FORCE_CAST, 0);
        cast();
        assertEquals(0, casts(foe, BOLT));
        assertTrue(packets(Opcodes.SMSG_SPELL_GO).stream().map(WowBuffer::new).anyMatch(b -> {
            b.getPackedGuid();
            return b.getPackedGuid() == p.guid && b.getU32() == BOLT;
        }));
        assertEquals(500_000 - 20, p.health());
    }

    @Test
    void aForcedSpellCanKillThePlayer() {
        first(SpellEngine.EFFECT_FORCE_CAST_WITH_VALUE, 600_000);
        cast();
        assertFalse(p.alive());
        assertTrue(client.saw(Opcodes.SMSG_CORPSE_RECLAIM_DELAY) || client.saw(Opcodes.SMSG_FORCE_MOVE_ROOT),
                "the player gets the release window");
    }

    private void cast() {
        new CreatureCasts(world, map).cast(foe, p, FIRST);
        run(100);
    }

    private void first(int effect, int amount) {
        world.spells.catalog.putTemplate(FIRST, effect, 0, 1, 0, amount, amount, 100f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, BOLT, 0, 0);
    }
}
