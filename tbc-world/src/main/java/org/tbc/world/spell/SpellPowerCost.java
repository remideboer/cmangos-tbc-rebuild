package org.tbc.world.spell;

import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * What a spell costs in mana, rage, energy or health, after talents, and taking it (CMaNGOS Spell::CheckPower,
 * TakePower).
 *
 * <p>Changes when: the price of a spell is worked out in another way.
 * <p>Works with: {@link SpellEngine} (asks and pays), {@link SpellMods} (talents that make it cheaper),
 * {@code ClasslessPowerAddon} (shows the bars of a Hero), {@code CompanionBehavior} (whether a companion can pay).
 */
public final class SpellPowerCost {
    /** SharedDefines.h Powers: the spell is paid with health. */
    static final int POWER_HEALTH = -2;
    private static final int SCHOOLS = 7;
    /** SPELL_ATTR_EX4_WEAPON_SPEED_COST_SCALING: 20 energy plus 10 per second of offhand speed. */
    private static final int SHIV = 5938;
    private static final int SPELL_FAILED_CASTER_AURASTATE = 0x14;

    private SpellPowerCost() {}

    /** Spell::CalculatePowerCost: flat, a part of the base, auras on the school, then the talents. */
    public static int powerCost(Player caster, SpellEngine.SpellInfo sp) {
        if (sp == null || caster == null) {
            return sp == null ? 0 : Math.max(0, sp.mana());
        }
        int cost = byTheBook(caster, sp);
        if (cost <= 0) {
            return 0;
        }
        int school = Integer.numberOfTrailingZeros(sp.school());
        boolean known = school < SCHOOLS;
        cost += known ? caster.getInt(UpdateFields.UNIT_FIELD_POWER_COST_MODIFIER + school) : 0;
        cost += sp.id() == SHIV ? caster.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + 1) / 100 : 0;
        cost = SpellMods.apply(caster, sp.id(), SpellModifiers.SPELLMOD_COST, cost);
        float part = known ? caster.getFloat(UpdateFields.UNIT_FIELD_POWER_COST_MULTIPLIER + school) : 0f;
        return Math.max(0, (int) (cost * (1f + part)));
    }

    /** Before auras and talents. */
    static int byTheBook(Player caster, SpellEngine.SpellInfo sp) {
        return sp.mana() + sp.costPercent() * base(caster, sp.powerType()) / 100;
    }

    /** What a percentage of the cost is taken from: base mana or health without gear, and otherwise the whole bar. */
    private static int base(Player caster, int powerType) {
        return switch (powerType) {
            case POWER_HEALTH -> caster.getInt(UpdateFields.UNIT_FIELD_BASE_HEALTH);
            case Player.POWER_MANA -> caster.getInt(UpdateFields.UNIT_FIELD_BASE_MANA);
            default -> caster.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType);
        };
    }

    /** Spell::CheckPower. 0 when the caster can pay. */
    static int castError(Player caster, SpellEngine.SpellInfo sp) {
        if (hasPower(caster, sp)) {
            return 0;
        }
        return sp.powerType() == POWER_HEALTH ? SPELL_FAILED_CASTER_AURASTATE : SpellEngine.SPELL_FAILED_NO_POWER;
    }

    /** Power back to the caster, with the bar update. */
    static void givePower(Player caster, int powerType, int amount, BiConsumer<Integer, byte[]> send) {
        int field = UpdateFields.UNIT_FIELD_POWER1 + powerType;
        int max = caster.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + powerType);
        caster.setInt(field, Math.min(Math.max(max, caster.getInt(field)), caster.getInt(field) + amount));
        sendPower(caster, field, send);
    }

    public static boolean hasPower(Player caster, SpellEngine.SpellInfo sp) {
        int cost = caster == null ? 0 : powerCost(caster, sp);
        if (cost <= 0) {
            return true;
        }
        return sp.powerType() == POWER_HEALTH ? caster.health() > cost : currentPower(caster, sp.powerType()) >= cost;
    }

    public static void takePower(Player caster, SpellEngine.SpellInfo sp, BiConsumer<Integer, byte[]> send) {
        if (caster == null) {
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
        } else if (pt == POWER_HEALTH) {
            caster.payHealth(Math.min(cost, caster.health() - 1));
            field = UpdateFields.UNIT_FIELD_HEALTH;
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

    public static int currentPower(Player caster, int powerType) {
        if (powerType == Player.POWER_RAGE) {
            return caster.rage();
        }
        if (powerType == Player.POWER_ENERGY) {
            return caster.getInt(UpdateFields.UNIT_FIELD_POWER4);
        }
        return caster.getInt(UpdateFields.UNIT_FIELD_POWER1);
    }
}
