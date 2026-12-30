package org.tbc.world.content;

import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.training.FreeEquipment;

import java.util.function.IntFunction;

/**
 * Whether a player may wear an item. CMaNGOS Player::CanEquipItem, CanUseItem and CanUnequipItem; every answer is an
 * InventoryResult of Item.h.
 *
 * <p>Changes when: another condition decides whether something can be worn.
 * <p>Works with: {@code InventoryHandler} (asks it before every change of gear), {@link EquipSlots} (which places suit
 * an item), {@link FreeEquipment} (a setting that lets everyone wear everything), {@link ClasslessCharacterPolicy} (a
 * Hero), {@link ReputationPrices} (items that ask for a standing).
 */
public final class EquipRules {
    public static final int OK = 0;
    public static final int LEVEL = 1;
    public static final int SKILL = 2;
    public static final int PROFICIENCY = 8;
    public static final int NEVER = 10;
    public static final int TWO_HANDER_IN_USE = 13;
    public static final int NO_DUAL_WIELD = 14;
    public static final int NOT_EQUIPPABLE = 20;
    public static final int CANT_BE_SWAPPED = 21;
    public static final int ONE_QUIVER = 33;
    public static final int STUNNED = 37;
    public static final int DEAD = 38;
    public static final int ONE_AMMO_POUCH = 42;
    public static final int IN_COMBAT = 60;
    public static final int REPUTATION = 64;
    public static final int UNIQUE = 67;

    private static final int MAIN_HAND = Player.EQUIPMENT_SLOT_MAINHAND;
    private static final int OFF_HAND = Player.EQUIPMENT_SLOT_OFFHAND;
    private static final int TYPE_WEAPON = 13;
    private static final int TYPE_SHIELD = 14;
    private static final int TYPE_TWO_HANDER = 17;
    private static final int TYPE_OFF_HAND_WEAPON = 22;
    private static final int TYPE_HELD = 23;
    private static final int TYPE_RELIC = 28;
    private static final int CLASS_PROJECTILE = 6;
    private static final int CLASS_QUIVER = 11;
    private static final int SUBCLASS_AMMO_POUCH = 3;
    /** Axes to swords, staves, fist weapons, daggers to wands. */
    private static final int WEAPONS_WITH_SKILL = 0x1FF | 1 << 10 | 1 << 13 | 0x1F << 15;
    /** Cloth to plate, and shields. */
    private static final int ARMOR_WITH_SKILL = 0b1011110;
    private static final int FISHING_POLE = 20;
    private static final int SKILL_FISHING = 356;
    private static final int FLAG_UNIQUE_EQUIPPABLE = 0x80000;

    private EquipRules() {}

    /** The free slot, else the one to swap with; -1 for what nobody wears. CMaNGOS Player::FindEquipSlot. */
    public static int slotFor(Player p, ItemTemplate t, IntFunction<ItemTemplate> items) {
        int[] slots = EquipSlots.of(t.inventoryType);
        for (int slot : slots) {
            if (p.itemAt(0, slot) == null) {
                return slot;
            }
        }
        if (t.inventoryType == TYPE_WEAPON && p.canDualWield() && p.itemAt(0, OFF_HAND) == null
                && !twoHander(worn(p, MAIN_HAND, items))) {
            return OFF_HAND;
        }
        return slots.length == 0 ? -1 : slots[0];
    }

    /** {@code it} goes into {@code slot}, in place of what is there. */
    public static int wear(Player p, Item it, int slot, IntFunction<ItemTemplate> items) {
        ItemTemplate t = items.apply(it.entry);
        if (t == null) {
            return OK;
        }
        if ((p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_STUNNED) != 0) {
            return STUNNED;
        }
        if (p.inCombat && !changesInCombat(t)) {
            return IN_COMBAT;
        }
        if (slot == OFF_HAND && !p.canDualWield()
                && (t.inventoryType == TYPE_WEAPON || t.inventoryType == TYPE_OFF_HAND_WEAPON)) {
            return NO_DUAL_WIELD;
        }
        if (!EquipSlots.fits(p, t.inventoryType, slot)) {
            return NOT_EQUIPPABLE;
        }
        int personal = ClasslessCharacterPolicy.isClassless(p) ? OK : use(p, t);
        if (personal != OK) {
            return personal;
        }
        if (slot == OFF_HAND && twoHander(worn(p, MAIN_HAND, items))) {
            return TWO_HANDER_IN_USE;
        }
        return alreadyWorn(p, it, t, slot, items);
    }

    /** What is in {@code slot} leaves it. */
    public static int takeOff(Player p, int slot, IntFunction<ItemTemplate> items) {
        ItemTemplate t = worn(p, slot, items);
        return t != null && p.inCombat && !changesInCombat(t) ? IN_COMBAT : OK;
    }

    /** A two-handed weapon and something in the other hand: CMaNGOS Player::AutoUnequipOffhandIfNeed. */
    public static boolean needsBothHands(Player p, IntFunction<ItemTemplate> items) {
        return p.itemAt(0, OFF_HAND) != null && twoHander(worn(p, MAIN_HAND, items));
    }

    public static boolean twoHander(ItemTemplate t) {
        return t != null && t.inventoryType == TYPE_TWO_HANDER;
    }

    /** Player::CanUseItem for a right click in the bag. A Hero only needs the profession. */
    public static int click(Player p, ItemTemplate t) {
        return ClasslessCharacterPolicy.isClassless(p) ? profession(p, t) : use(p, t);
    }

    private static int profession(Player p, ItemTemplate t) {
        int skill = t.requiredSkill == 0 ? 0 : p.skills.skillTotal(t.requiredSkill);
        return t.requiredSkill == 0 || skill >= Math.max(1, t.requiredSkillRank) ? OK : skill == 0 ? PROFICIENCY : SKILL;
    }

    /** Class, race, profession, spell, level and the skill for this kind of weapon or armor. */
    private static int use(Player p, ItemTemplate t) {
        boolean free = t.inventoryType != 0 && FreeEquipment.applies(p);
        if (!free && ((t.allowableClass & 1 << p.clazz - 1) == 0 || (t.allowableRace & 1 << p.race - 1) == 0)) {
            return NEVER;
        }
        int profession = profession(p, t);
        if (profession != OK) {
            return profession;
        }
        if (t.requiredSpell != 0 && !p.spells.contains(t.requiredSpell)) {
            return PROFICIENCY;
        }
        if (!free && p.level < t.requiredLevel) {
            return LEVEL;
        }
        if (!free && !proficient(p, t)) {
            return PROFICIENCY;
        }
        return ReputationPrices.earned(p, t) ? OK : REPUTATION;
    }

    /** Item::GetSkill: rings and relics ask for nothing. A mask of 0 means nobody told what the class can use. */
    private static boolean proficient(Player p, ItemTemplate t) {
        boolean weapon = t.itemClass == Player.ITEM_CLASS_WEAPON;
        if (weapon && t.subClass == FISHING_POLE) {
            return p.skills.skillTotal(SKILL_FISHING) > 0;
        }
        int mask = weapon ? p.weaponProficiency() : t.itemClass == Player.ITEM_CLASS_ARMOR ? p.armorProficiency() : 0;
        int kind = 1 << t.subClass;
        return mask == 0 || (mask & kind) != 0 || ((weapon ? WEAPONS_WITH_SKILL : ARMOR_WITH_SKILL) & kind) == 0;
    }

    private static int alreadyWorn(Player p, Item it, ItemTemplate t, int slot, IntFunction<ItemTemplate> items) {
        boolean unique = (t.flags & FLAG_UNIQUE_EQUIPPABLE) != 0;
        for (Item other : p.items.values()) {
            if (other == it || other.bag != 0 || other.slot == slot || other.slot >= Player.INVENTORY_SLOT_BAG_END) {
                continue;
            }
            if (unique && other.entry == it.entry && other.slot < Player.EQUIPMENT_SLOT_END) {
                return UNIQUE;
            }
            ItemTemplate o = items.apply(other.entry);
            if (t.itemClass == CLASS_QUIVER && o != null && o.itemClass == CLASS_QUIVER) {
                return o.subClass == SUBCLASS_AMMO_POUCH ? ONE_AMMO_POUCH : ONE_QUIVER;
            }
        }
        return OK;
    }

    /** ItemPrototype::CanChangeEquipStateInCombat. */
    private static boolean changesInCombat(ItemTemplate t) {
        return t.itemClass == Player.ITEM_CLASS_WEAPON || t.itemClass == CLASS_PROJECTILE
                || t.inventoryType == TYPE_SHIELD || t.inventoryType == TYPE_HELD || t.inventoryType == TYPE_RELIC;
    }

    private static ItemTemplate worn(Player p, int slot, IntFunction<ItemTemplate> items) {
        Item it = p.itemAt(0, slot);
        return it == null ? null : items.apply(it.entry);
    }
}
