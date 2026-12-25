package org.tbc.world.entity;

public final class Item {
    public long guid;
    public int entry;
    public int count = 1;
    public int bag;
    public int slot;
    /** What is left of the charges of each of its spells, negative when the item goes with the last one. */
    public final int[] charges = new int[5];
    public int durability;
    public int maxDurability;
    public int ownerGuid;
    public int displayId;
    /** ItemPrototype Class — ITEM_CLASS_WEAPON / ARMOR; offhand swing requires WEAPON. */
    public int itemClass;
    /** ItemPrototype ContainerSlots. Non-zero means the 8606 client must see TYPEID_CONTAINER. */
    public int containerSlots;
    public int inventoryType;
    /** ItemPrototype SubClass — 2H axe/mace/sword/polearm/staff/spear for SoR handedness. */
    public int subClass;
    /** The lasting enchant; on a charter the petition. */
    public int enchant;
    /** Gems are not built yet: this only shows that something was put in a socket. */
    public int socketBonus;
    public int tempEnchant;
    /** Full duration of the temporary enchant, and when it ends; 0 is no clock. */
    public int tempEnchantMs;
    public long tempEnchantUntilMs;
    public int quality;
    public int flags;
    public boolean soulbound;
    private static final int DYNFLAG_BINDED = 0x1;
    /** ItemPrototype Delay (ms) — Seal of Righteousness / client tooltips use proto, not UNIT_FIELD. */
    public int delay;
    /** ItemPrototype DmgMin[0] / DmgMax[0]. */
    public float dmgMin;
    public float dmgMax;

    public Item(long guid, int entry) {
        this.guid = guid;
        this.entry = entry;
    }

    /** Item::IsBroken: it stays on, but gives nothing. */
    public boolean broken() {
        return maxDurability > 0 && durability <= 0;
    }

    /** ITEM_FIELD_FLAGS as the client reads it. */
    public int dynamicFlags() {
        return flags | (soulbound ? DYNFLAG_BINDED : 0);
    }

    /**
     * CMaNGOS Item::IsFitToSpellRequirements (class + subclass mask; inv-type omitted).
     * {@code equippedItemClass == -1} → any class; {@code subClassMask == 0} → any subclass.
     */
    public boolean isFitToSpellRequirements(int equippedItemClass, int subClassMask) {
        if (equippedItemClass != -1 && itemClass != equippedItemClass) {
            return false;
        }
        if (subClassMask != 0 && ((subClassMask & (1 << subClass)) == 0)) {
            return false;
        }
        return true;
    }

    /** Copy weapon line used by the 8606 client for SoR buff/action-bar tooltips. */
    public void applyWeaponLine(int inventoryType, int delayMs, float minDmg, float maxDmg) {
        applyWeaponLine(inventoryType, 0, delayMs, minDmg, maxDmg);
    }

    public void applyWeaponLine(int inventoryType, int subClass, int delayMs, float minDmg, float maxDmg) {
        this.inventoryType = inventoryType;
        this.subClass = subClass;
        this.delay = delayMs;
        this.dmgMin = minDmg;
        this.dmgMax = maxDmg;
    }
}
