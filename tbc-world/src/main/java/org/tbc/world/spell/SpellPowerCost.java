package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * CMaNGOS Spell::CheckPower / TakePower — cost after SPELLMOD_COST.
 */
final class SpellPowerCost {
    /** SPELL_ATTR_EX4_WEAPON_SPEED_COST_SCALING: 20 energy plus 10 per second of offhand speed. */
    private static final int SHIV = 5938;

    private SpellPowerCost() {}

    static int powerCost(Player caster, SpellEngine.SpellInfo sp) {
        if (sp == null) {
            return 0;
        }
        int cost = sp.mana();
        if (caster != null && cost > 0) {
            cost += sp.id() == SHIV ? caster.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1) / 100 : 0;
            cost = caster.spellMods().apply(sp.id(), SpellModifiers.SPELLMOD_COST, cost);
        }
        return Math.max(0, cost);
    }

    /** Power back to the caster, with the bar update. */
    static void givePower(Player caster, int powerType, int amount, BiConsumer<Integer, byte[]> send) {
        int field = UpdateFields.UNIT_FIELD_POWER1 + powerType;
        int max = caster.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType);
        caster.setInt(field, Math.min(Math.max(max, caster.getInt(field)), caster.getInt(field) + amount));
        sendPower(caster, field, send);
    }

    static boolean hasPower(Player caster, SpellEngine.SpellInfo sp) {
        if (caster == null || sp == null || sp.mana() <= 0) {
            return true;
        }
        return currentPower(caster, sp.powerType()) >= powerCost(caster, sp);
    }

    static void takePower(Player caster, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (caster == null || sp == null || sp.mana() <= 0) {
            return;
        }
        int cost = powerCost(caster, sp);
        if (cost <= 0) {
            return;
        }
        int pt = sp.powerType();
        int field = UpdateFields.UNIT_FIELD_POWER1 + pt;
        if (pt == Player.POWER_RAGE) {
            caster.setRage(caster.rage() - cost);
            field = UpdateFields.UNIT_FIELD_POWER2;
        } else if (pt == Player.POWER_ENERGY) {
            int cur = caster.getInt(UpdateFields.UNIT_FIELD_POWER4);
            caster.setInt(UpdateFields.UNIT_FIELD_POWER4, Math.max(0, cur - cost));
            field = UpdateFields.UNIT_FIELD_POWER4;
        } else {
            int cur = caster.getInt(UpdateFields.UNIT_FIELD_POWER1);
            caster.setInt(UpdateFields.UNIT_FIELD_POWER1, Math.max(0, cur - cost));
            caster.noteManaUse();
            field = UpdateFields.UNIT_FIELD_POWER1;
        }
        if (send != null) {
            sendPower(caster, field, send);
        }
    }

    /** One power bar to its owner, and to the Hero addon when that class shows it. */
    static void sendPower(Player caster, int field, BiConsumer<Integer, byte[]> send) {
        var pwr = UpdateBuilder.maybeCompress(UpdateBuilder.values(caster, field));
        send.accept(pwr.opcode(), pwr.payload());
        if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(caster) && caster.session != null) {
            org.tbc.world.classless.ClasslessPowerAddon.pushIfPowerFields(caster.session, new int[]{field});
        }
    }

    static int currentPower(Player caster, int powerType) {
        if (powerType == Player.POWER_RAGE) {
            return caster.rage();
        }
        if (powerType == Player.POWER_ENERGY) {
            return caster.getInt(UpdateFields.UNIT_FIELD_POWER4);
        }
        return caster.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }
}
