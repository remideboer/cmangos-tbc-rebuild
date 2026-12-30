package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

/** Whether a drink gives somebody mana: only to who uses mana at all. */
final class EatDrinkMana {
    private EatDrinkMana() {
    }

    static boolean hasPool(Unit target) {
        if (target.maxPower() <= 0) {
            return false;
        }
        if (target instanceof Player player) {
            return player.powerType == Player.POWER_MANA;
        }
        int power = (target.getInt(UpdateFields.UNIT_FIELD_BYTES_0) >>> 24) & 0xFF;
        return power == Unit.POWER_MANA;
    }
}
