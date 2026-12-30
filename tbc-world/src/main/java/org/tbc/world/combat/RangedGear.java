package org.tbc.world.combat;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.catalog.ItemCatalog;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.function.BiConsumer;

/**
 * What a character shoots or throws with: the weapon in the ranged slot, and the arrows and bullets for it. The
 * catalog may be null; an item then speaks for itself.
 *
 * <p>Changes when: other weapons or ammunition can be used, or the way they are used up.
 * <p>Works with: {@link AutoShot} and {@code Shots} (ask what is in hand and spend it), {@link GearWear} (the wear of
 * the weapon).
 */
public final class RangedGear {
    /** ItemSubclass.h ITEM_SUBCLASS_WEAPON_THROWN. */
    public static final int SUBCLASS_THROWN = 16;
    /** ItemSubclass.h ITEM_SUBCLASS_WEAPON_WAND. */
    public static final int SUBCLASS_WAND = 19;
    /** SpellDefines.h. */
    static final int SPELL_FAILED_EQUIPPED_ITEM = 0x1A;
    static final int SPELL_FAILED_NO_AMMO = 0x46;
    private static final int REQUIRES_NO_AMMO = 46699;
    /** ItemPrototype.h INVTYPE_AMMO and INVTYPE_THROWN: the projectile the client draws. */
    private static final int INVTYPE_AMMO = 24;
    private static final int INVTYPE_THROWN = 25;
    private static final int INVTYPE_RANGEDRIGHT = 26;
    /** CMaNGOS WriteAmmoToPacket fallbacks when the ammo template has no display. */
    private static final int AMMO_DISPLAY_ARROW = 5996;
    private static final int AMMO_DISPLAY_BULLET = 5998;

    private RangedGear() {
    }

    /** The bow, gun or crossbow, with or without ammunition; else null. */
    static Item shooter(ItemCatalog mgr, Player gear) {
        Item weapon = weapon(mgr, gear);
        return weapon != null && shoots(subClass(mgr, weapon)) ? weapon : null;
    }

    static boolean holdsWand(ItemCatalog mgr, Player gear) {
        Item weapon = weapon(mgr, gear);
        return weapon != null && subClass(mgr, weapon) == SUBCLASS_WAND;
    }

    private static boolean shoots(int subClass) {
        return subClass == AutoShot.SUBCLASS_BOW || subClass == AutoShot.SUBCLASS_GUN
                || subClass == AutoShot.SUBCLASS_CROSSBOW;
    }

    /** Thori'dal, the Stars' Fury conjures its arrows. */
    private static boolean makesItsOwn(Player gear) {
        return gear.gear.spells.contains(REQUIRES_NO_AMMO);
    }

    /** Player::GetWeaponForAttack without broken weapons. */
    private static Item weapon(ItemCatalog mgr, Player gear) {
        Item weapon = gear == null ? null : gear.durability.usable(Player.EQUIPMENT_SLOT_RANGED);
        return weapon != null && itemClass(mgr, weapon) == Player.ITEM_CLASS_WEAPON ? weapon : null;
    }

    /** The stack of {@code PLAYER_AMMO_ID} that fits the weapon, else null. */
    static Item ammoStack(ItemCatalog mgr, Player gear) {
        int ammoId = gear.getInt(UpdateFields.PLAYER_AMMO_ID);
        Item weapon = shooter(mgr, gear);
        if (ammoId <= 0 || weapon == null) {
            return null;
        }
        int wanted = ammoSubclass(mgr, weapon);
        for (Item it : gear.items.values()) {
            if (it != null && it.entry == ammoId && it.count > 0 && isProjectile(mgr, it, wanted)) {
                return it;
            }
        }
        return null;
    }

    static int ammoSubclass(ItemCatalog mgr, Item weapon) {
        return subClass(mgr, weapon) == AutoShot.SUBCLASS_GUN ? AutoShot.SUBCLASS_BULLET : AutoShot.SUBCLASS_ARROW;
    }

    static boolean isProjectile(ItemCatalog mgr, Item it, int wanted) {
        return itemClass(mgr, it) == AutoShot.ITEM_CLASS_PROJECTILE && subClass(mgr, it) == wanted;
    }

    private static int itemClass(ItemCatalog mgr, Item it) {
        ItemTemplate t = it.itemClass != 0 || mgr == null ? null : mgr.item(it.entry);
        return t == null ? it.itemClass : t.itemClass;
    }

    static int subClass(ItemCatalog mgr, Item it) {
        ItemTemplate t = it.subClass != 0 || mgr == null ? null : mgr.item(it.entry);
        return t == null ? it.subClass : t.subClass;
    }

    /** Spell::CheckCast for a weapon shot: something to shoot with, and something to shoot. 0 when it can go. */
    public static int castError(ItemCatalog mgr, Player gear, boolean wand) {
        if (weapon(mgr, gear) == null || holdsWand(mgr, gear) != wand) {
            return SPELL_FAILED_EQUIPPED_ITEM;
        }
        return shooter(mgr, gear) != null && !makesItsOwn(gear) && ammoStack(mgr, gear) == null ? SPELL_FAILED_NO_AMMO : 0;
    }

    /** Spell::TakeAmmo: one arrow or bullet, one of a stack of knives, or a point of durability of a single one. */
    public static void spend(ItemCatalog mgr, Player gear, BiConsumer<Integer, byte[]> send) {
        Item weapon = weapon(mgr, gear);
        if (weapon == null) {
            return;
        }
        boolean thrown = subClass(mgr, weapon) == SUBCLASS_THROWN;
        ItemTemplate t = mgr == null ? null : mgr.item(weapon.entry);
        if (thrown && t != null && t.stackable <= 1) {
            wear(gear, weapon, send);
            return;
        }
        Item stack = thrown ? weapon : makesItsOwn(gear) ? null : ammoStack(mgr, gear);
        if (stack != null) {
            take(gear, stack, send);
        }
    }

    private static void wear(Player gear, Item weapon, BiConsumer<Integer, byte[]> send) {
        if (weapon.maxDurability <= 0) {
            return;
        }
        gear.durability.durabilityPointsLoss(weapon, 1);
        GearWear.show(weapon, send);
    }

    private static void take(Player gear, Item stack, BiConsumer<Integer, byte[]> send) {
        stack.count--;
        if (stack.count <= 0) {
            gear.items.values().remove(stack);
            gear.gearStale |= stack.bag == 0 && stack.slot == Player.EQUIPMENT_SLOT_RANGED;
            publishGone(gear, stack, send);
        } else if (send != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItem(stack, UpdateFields.ITEM_FIELD_STACK_COUNT));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    /** Bag icon drops by one. The last round clears the slot the client is showing. */
    public static void publishGone(Player gear, Item stack, BiConsumer<Integer, byte[]> send) {
        if (send == null) {
            return;
        }
        WowBuffer gone = new WowBuffer(8);
        gone.putU64(UpdateBuilder.itemGuid(stack));
        send.accept(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
        if (stack.bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + stack.slot * 2;
            gear.setGuid(field, 0L);
            var slot = UpdateBuilder.maybeCompress(UpdateBuilder.values(gear, field, field + 1));
            send.accept(slot.opcode(), slot.payload());
            return;
        }
        Item holder = gear.itemAt(0, stack.bag);
        if (holder == null) {
            return;
        }
        int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + stack.slot * 2;
        var slot = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItemGuid(holder, field, 0L));
        send.accept(slot.opcode(), slot.payload());
    }

    /** Spell::WriteAmmoToPacket: display id and inventory type of what flies. */
    public static int[] ammoVisual(ItemCatalog mgr, Player gear) {
        Item weapon = weapon(mgr, gear);
        if (holdsWand(mgr, gear)) {
            // The client draws the bolt of the wand itself.
            return new int[] {0, INVTYPE_RANGEDRIGHT};
        }
        boolean thrown = weapon != null && subClass(mgr, weapon) == SUBCLASS_THROWN;
        Item flying = thrown ? weapon : makesItsOwn(gear) ? null : ammoStack(mgr, gear);
        ItemTemplate t = flying == null || mgr == null ? null : mgr.item(flying.entry);
        int display = flying != null && !thrown && ammoSubclass(mgr, weapon) == AutoShot.SUBCLASS_BULLET
                ? AMMO_DISPLAY_BULLET : AMMO_DISPLAY_ARROW;
        int inventoryType = thrown ? INVTYPE_THROWN : INVTYPE_AMMO;
        return new int[] {t == null || t.displayId == 0 ? display : t.displayId,
            t == null || t.inventoryType == 0 ? inventoryType : t.inventoryType};
    }
}
