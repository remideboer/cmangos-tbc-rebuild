package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.ConsumedAuras;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellRules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL34-681 and 682: the client keeps Conflagrate, Swiftmend and Envenom grey until UNIT_FIELD_AURASTATE of the target
 * says that the aura they use up is there.
 */
class ConsumedAurasTest extends NpcScriptFixture {
    private static final int WARLOCK = 5;
    private static final int DRUID = 7;
    private static final int IMMOLATE = 27215;
    private static final int CONFLAGRATE = 30912;
    private static final int INCINERATE = 32231;
    private static final int REJUVENATION = 26982;
    private static final int REGROWTH = 26980;
    private static final int SWIFTMEND = 18562;
    private static final int TARGET_AURASTATE = 106;
    private static final int LOW = 100_000;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 10);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
    }

    /** TP-SL34-681 */
    @Test
    void immolateLightsConflagrateWhichUsesItUp() {
        lasting(IMMOLATE, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 10, 15_000);
        family(IMMOLATE, WARLOCK, 0x4L, 0);
        spell(CONFLAGRATE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 500);
        family(CONFLAGRATE, WARLOCK, 0x200L, ConsumedAuras.AURA_STATE_CONFLAGRATE);
        spell(INCINERATE, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 400);
        family(INCINERATE, WARLOCK, 0x4000000000L, 0);

        assertEquals(400, harm(INCINERATE));
        assertEquals(0, harm(CONFLAGRATE));
        assertEquals(TARGET_AURASTATE, refused());
        harm(IMMOLATE);
        assertTrue(lit(foe, ConsumedAuras.AURA_STATE_CONFLAGRATE));
        assertEquals(500, harm(INCINERATE), "a quarter more on a burning enemy");
        assertEquals(500, harm(CONFLAGRATE));
        assertFalse(foe.hasAura(IMMOLATE));
        assertFalse(lit(foe, ConsumedAuras.AURA_STATE_CONFLAGRATE));

        world.spells.apply(npc(MONSTER, 20), foe, world.spells.catalog.info(IMMOLATE), world.nowMs());
        assertEquals(0, harm(CONFLAGRATE), "somebody else set it on fire");
        assertTrue(foe.hasAura(IMMOLATE));
    }

    /** TP-SL34-682 */
    @Test
    void swiftmendGivesAllTicksOfTheHealThatEndsFirst() {
        lasting(REJUVENATION, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 265, 12_000);
        family(REJUVENATION, DRUID, 0x10L, 0);
        lasting(REGROWTH, AuraEngine.SPELL_AURA_PERIODIC_HEAL, 182, 21_000);
        family(REGROWTH, DRUID, 0x40L, 0);
        spell(SWIFTMEND, SpellEngine.EFFECT_HEAL, 0, 1);
        family(SWIFTMEND, DRUID, 0x200000000L, ConsumedAuras.AURA_STATE_SWIFTMEND);

        assertEquals(0, heal(SWIFTMEND));
        assertEquals(TARGET_AURASTATE, refused());
        heal(REGROWTH);
        heal(REJUVENATION);
        assertEquals(4 * 265, heal(SWIFTMEND));
        assertFalse(p.hasAura(REJUVENATION));
        assertTrue(lit(p, ConsumedAuras.AURA_STATE_SWIFTMEND), "Regrowth is still there");
        assertEquals(7 * 182, heal(SWIFTMEND));
        assertFalse(lit(p, ConsumedAuras.AURA_STATE_SWIFTMEND));
    }

    private void lasting(int id, int aura, int amount, int lastsMs) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 2, 0, amount, amount, 40f, 0, 0, 0, lastsMs,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3_000, 0, 0);
    }

    private void family(int id, int family, long flags, int state) {
        world.spells.rules.put(id, new SpellRules.Row(family, flags, state, 1f, 0f, 0, 0));
    }

    private int harm(int spell) {
        foe.setHealth(HEALTH);
        cast(spell, foe);
        return HEALTH - foe.health();
    }

    private int heal(int spell) {
        p.setHealth(LOW);
        cast(spell, p);
        return p.health() - LOW;
    }

    private void cast(int spell, Unit target) {
        p.spells.add(spell);
        world.advanceMs(1_600);
        client.clear();
        client.castSpell(world, spell, 1, target.guid);
    }

    private int refused() {
        WowBuffer b = new WowBuffer(client.payload(Opcodes.SMSG_CAST_RESULT));
        b.getU32();
        return b.getU8();
    }

    /** What the client was told last. */
    private boolean lit(Unit unit, int state) {
        return (client.valuesField(unit.guid, UpdateFields.UNIT_FIELD_AURASTATE) & 1 << state - 1) != 0;
    }
}
