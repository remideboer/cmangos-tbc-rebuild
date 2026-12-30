package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Paladin.cpp spell_seal_of_the_crusader: its 40% speed increase reduces
 * main-hand damage by 100 / 140 so the seal itself does not grant free DPS.
 */
class SealOfTheCrusaderTest {
    private static final int SEAL_OF_THE_CRUSADER = 21082;

    @Test
    void castRankOneShouldBalanceMainhandDamageUntilSealIsRemoved() {
        SpellEngine spells = new SpellEngine();
        spells.catalog.putTemplate(SEAL_OF_THE_CRUSADER,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER,
                2, 0, 36, 36, 0f, 0, 1500, 0, 30_000,
                SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_ATTACKSPEED, 40, 40,
                SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 21183, 21183,
                0, 0);

        Player player = new Player();
        player.setHealth(100);
        player.guid = 1;
        player.spells.add(SEAL_OF_THE_CRUSADER);
        player.weaponPower.setBaseMainhandWeapon(70f, 70f, 2000);
        GameMap map = new GameMap(0, 0);
        map.add(player);

        assertTrue(spells.cast(player, map, 0, SEAL_OF_THE_CRUSADER, 1,
                new WowBuffer(new byte[0]), (opcode, payload) -> {}));

        float attackPowerDamage = 36f / 14f * 2f;
        float sealedDamage = (70f + attackPowerDamage) * 100f / 140f;
        assertEquals(Math.round(2000 * 100f / 140f),
                player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(sealedDamage,
                player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);

        player.weaponPower.setBaseMainhandWeapon(140f, 140f, 2000);
        assertEquals((140f + attackPowerDamage) * 100f / 140f,
                player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);

        AuraRemoval.unapply(spells, player, SEAL_OF_THE_CRUSADER);
        assertEquals(2000, player.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME));
        assertEquals(140f, player.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE), 0.001f);
        assertEquals(0, player.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS));
    }
}
