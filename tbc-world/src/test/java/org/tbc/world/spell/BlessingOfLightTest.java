package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-683: the client promises more health from two heals; the server gave the buff and nothing else. */
class BlessingOfLightTest {
    private static final int PALADIN = 10;
    private static final int BLESSING = 27144;
    private static final int HOLY_LIGHT = 27136;
    private static final int FLASH_OF_LIGHT = 27137;
    private static final int OTHER_HEAL = 70_001;
    private static final int SOULS_REDEEMED = 38320;
    private static final int LIBRAM_OF_LIGHT = 28851;
    private static final int DUMMY = SpellEngine.SPELL_AURA_DUMMY;

    private final SpellEngine spells = SpellEngine.alwaysHit();
    private final Player healer = player(1L);
    private final Player target = player(2L);

    @Test
    void holyLightAndFlashOfLightHealMoreOnWhoeverHasTheBlessing() {
        spells.putTemplate(BLESSING, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 2, 0, 580, 580, 30f, 0, 0, 0, 600_000,
                SpellEngine.EFFECT_APPLY_AURA, DUMMY, 185, 185, 0, 0, 0, 0, 0, 0);
        spells.putTemplate(SOULS_REDEEMED, SpellEngine.EFFECT_APPLY_AURA, DUMMY, 1, 0, 120, 120, 0f, 0, 0, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        family(BLESSING, 0x10000000L);
        family(HOLY_LIGHT, 0x80000000L);
        family(FLASH_OF_LIGHT, 0x40000000L);

        assertEquals(1_000, heal(HOLY_LIGHT));
        spells.apply(healer, target, spells.info(BLESSING), 0);
        assertEquals(1_000, heal(OTHER_HEAL));
        assertEquals(1_000 + 290, heal(HOLY_LIGHT), "the heal takes its usual part of it, half in this test");
        assertEquals(1_000 + 92, heal(FLASH_OF_LIGHT));
        healer.gear.spells.add(SOULS_REDEEMED);
        assertEquals(1_000 + 350, heal(HOLY_LIGHT));
        assertEquals(1_000 + 122, heal(FLASH_OF_LIGHT));
        healer.gear.spells.add(LIBRAM_OF_LIGHT);
        assertEquals(1_000 + 122 + 41, heal(FLASH_OF_LIGHT));
        assertEquals(1_000 + 350, heal(HOLY_LIGHT));
    }

    private void family(int id, long flags) {
        spells.rules.put(id, new SpellRules.Row(PALADIN, flags, 0, 1f, 0f, 0, 0));
    }

    private int heal(int id) {
        target.setHealth(1_000);
        DirectHeal.heal(spells, healer, target, new SpellInfo(id, SpellEngine.EFFECT_HEAL, 0, 2, 0, 1_000, 1_000, 40f, 0, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0.5f, 0f, 0, 0));
        return target.health() - 1_000;
    }

    private static Player player(long guid) {
        Player p = new Player();
        p.guid = guid;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        return p;
    }
}
