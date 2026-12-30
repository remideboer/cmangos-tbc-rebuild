package org.tbc.world.entity;

/**
 * One item of a player, with everything that can differ between two of the same kind: number, wear, charges, enchants,
 * gems and suffix. What all of them share is in the item template.
 *
 * <p>Changes when: single items can differ in something new.
 * <p>Works with: {@code ItemStore} (the templates), {@code InventoryPersist} (saves it), {@code WeaponEnchants} and
 * {@code Gems} (what is on it).
 */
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
    /** Enchantment slots 2 to 4: the enchant of the gem in each socket. */
    public final int[] gems = new int[3];
    /** Enchantment slot 5: the enchant for gems that all match their socket. */
    public int socketBonus;
    public static final int FIRST_SOCKET = 2;
    /** ItemRandomProperties id, or the negative ItemRandomSuffix id; 0 is a plain item. */
    public int randomProperty;
    /** The points a suffix shares out, which the client needs for its tooltip. */
    public int propertySeed;
    /** Enchantment slots 6 to 10: what the random property gives. */
    public final int[] propertyEnchants = new int[5];
    /** How much each of them gives; 0 is the amount of the enchant itself. */
    public final int[] propertyAmounts = new int[5];
    private static final int FIRST_PROPERTY = 6;
    public static final int ENCHANT_SLOTS = 11;
    /** Id, duration and charges per enchantment slot. */
    public static final int ENCHANT_FIELDS = 3;
    public int tempEnchant;
    /** Full duration of the temporary enchant, and when it ends; 0 is no clock. */
    public int tempEnchantMs;
    public long tempEnchantUntilMs;
    /** Improved Weapon Totems: percent more from the enchant that a totem put on it. */
    public int totemBonus;
    public int quality;
    public int flags;
    /** What is left in a clam or a lockbox, or what this turns into; null until someone looks. */
    public org.tbc.world.loot.LootBag loot;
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

    /** The lasting enchant of an enchantment slot, 0 for the others. */
    public int enchantIn(int slot) {
        return slot >= FIRST_PROPERTY && slot < ENCHANT_SLOTS ? propertyEnchants[slot - FIRST_PROPERTY]
                : slot == 0 ? enchant : slot == FIRST_SOCKET + gems.length ? socketBonus
                : slot >= FIRST_SOCKET && slot < FIRST_SOCKET + gems.length ? gems[slot - FIRST_SOCKET] : 0;
    }

    /** Everything that makes this item differ from another of its kind. */
    public void copyEnchants(Item from) {
        enchant = from.enchant;
        System.arraycopy(from.gems, 0, gems, 0, gems.length);
        socketBonus = from.socketBonus;
        tempEnchant = from.tempEnchant;
        tempEnchantMs = from.tempEnchantMs;
        tempEnchantUntilMs = from.tempEnchantUntilMs;
        randomProperty = from.randomProperty;
        propertySeed = from.propertySeed;
        System.arraycopy(from.propertyEnchants, 0, propertyEnchants, 0, propertyEnchants.length);
        System.arraycopy(from.propertyAmounts, 0, propertyAmounts, 0, propertyAmounts.length);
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
