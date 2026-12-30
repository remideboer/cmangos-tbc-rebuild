package org.tbc.world.combat;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * Attack power and armor that level, strength and agility give, and the weapon damage that follows from it.
 * CMaNGOS StatSystem.cpp Player::UpdateAttackPowerAndDamage. The Hero class has no rule there and gets none here.
 */
public final class SheetAttackPower {
    private static final int[] FIELDS = {UpdateFields.UNIT_FIELD_ATTACK_POWER,
        UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER, UpdateFields.UNIT_FIELD_MINDAMAGE,
        UpdateFields.UNIT_FIELD_MAXDAMAGE, UpdateFields.UNIT_FIELD_MINOFFHANDDAMAGE,
        UpdateFields.UNIT_FIELD_MAXOFFHANDDAMAGE, UpdateFields.UNIT_FIELD_MINRANGEDDAMAGE,
        UpdateFields.UNIT_FIELD_MAXRANGEDDAMAGE};

    private SheetAttackPower() {
    }

    /** Brings the sheet up to date with level, stats and form. Cheap when nothing changed. */
    public static void refresh(Player p, BiConsumer<Integer, byte[]> send) {
        int strength = p.getInt(UpdateFields.UNIT_FIELD_STAT0);
        int agility = p.getInt(UpdateFields.UNIT_FIELD_STAT1);
        formBonus(p, send);
        if (p.armor.refreshArmor() && send != null) {
            var armor = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_RESISTANCES));
            send.accept(armor.opcode(), armor.payload());
        }
        int melee = Math.max(0, melee(p.clazz, p.level, strength, agility, p.shapeshiftForm()));
        int ranged = Math.max(0, ranged(p.clazz, p.level, agility, p.shapeshiftForm()));
        if (melee == p.getInt(UpdateFields.UNIT_FIELD_ATTACK_POWER)
                && ranged == p.getInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER)) {
            return;
        }
        p.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER, melee);
        p.setInt(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER, ranged);
        p.weaponPower.updateWeaponDamage();
        if (send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, FIELDS));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    /** "Increases attack power in Cat, Bear and Moonkin forms only": changes with the form, not with the gear. */
    private static void formBonus(Player p, BiConsumer<Integer, byte[]> send) {
        int gear = p.gear.attackPower(p.shapeshiftForm());
        if (gear == p.weaponPower.equippedAttackPowerBonus()) {
            return;
        }
        p.weaponPower.setEquippedAttackPowerBonus(gear);
        if (send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
                    UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    public static int melee(int clazz, int level, int strength, int agility, int form) {
        return switch (clazz) {
            case Player.CLASS_WARRIOR, Player.CLASS_PALADIN -> level * 3 + strength * 2 - 20;
            case Player.CLASS_ROGUE, Player.CLASS_HUNTER -> level * 2 + strength + agility - 20;
            case Player.CLASS_SHAMAN -> level * 2 + strength * 2 - 20;
            // SHAPESHIFT_FLAG_AGILITY_ATTACK_BONUS: Cat Form alone
            case Player.CLASS_DRUID -> level * 3 + strength * 2 - 20 + (form == Unit.FORM_CAT ? agility : 0);
            case Player.CLASS_MAGE, Player.CLASS_PRIEST, Player.CLASS_WARLOCK -> strength - 10;
            default -> 0;
        };
    }

    public static int ranged(int clazz, int level, int agility, int form) {
        return switch (clazz) {
            case Player.CLASS_HUNTER -> level * 2 + agility - 10;
            case Player.CLASS_ROGUE, Player.CLASS_WARRIOR -> level + agility - 10;
            case Player.CLASS_DRUID -> form == Unit.FORM_CAT || form == Unit.FORM_BEAR || form == Unit.FORM_DIREBEAR
                    ? 0 : agility - 10;
            case Player.CLASS_CLASSLESS -> 0;
            default -> agility - 10;
        };
    }
}
