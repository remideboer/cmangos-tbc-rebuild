package org.tbc.world.companion;

import org.tbc.world.Deviation;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.companion.role.StatWeights.Style;
import org.tbc.world.content.EquipRules;
import org.tbc.world.content.EquipSlots;
import org.tbc.world.content.ItemBinding;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.training.FreeEquipment;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * A companion that gets gear puts it on when it is better than what it wears. What becomes soulbound by wearing it waits for
 * the player to say so. docs/features/companion-consumables-and-upgrades.md
 *
 * <p>Changes when: another rule decides what is an upgrade, or what may be replaced.
 * <p>Works with: {@link CompanionWorth} (points for an item), {@link EquipRules} (what somebody may wear),
 * {@link CompanionBags} (swaps the items), {@link CompanionAppearance} (shows the new gear), {@code AreaLoot} (brings the
 * gear, and asks whom it helps most).
 */
public final class CompanionUpgrades {
    /** Less than this is not worth a swap. */
    static final double BETTER_BY = 1.10;
    /** In an empty place anything helps, however little. */
    private static final double SOMETHING = 0.01;

    private static final int SHIRT = 3;
    private static final int TABARD = 18;
    private static final int TYPE_TRINKET = 12;
    private static final int TYPE_RELIC = 28;
    private static final int SHIELD = 6;
    private static final int PROJECTILE = 6;
    private static final int FISHING_POLE = 20;
    private static final int ON_EQUIP = 1;
    private static final int VIRTUAL_FIELDS = 9;
    /** An effect that no weight can count, such as a chance on hit. */
    private static final Set<Integer> SPECIAL_AURAS = Set.of(SpellEngine.SPELL_AURA_DUMMY,
            AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL, AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL,
            AuraEngine.SPELL_AURA_PROC_TRIGGER_DAMAGE, AuraEngine.SPELL_AURA_ADD_FLAT_MODIFIER,
            AuraEngine.SPELL_AURA_ADD_PCT_MODIFIER, AuraEngine.SPELL_AURA_OVERRIDE_CLASS_SCRIPTS);

    private record Swap(Item item, int slot, double gain) {
    }

    private CompanionUpgrades() {
    }

    /** {@code character} has a new item. Nothing happens when it is not the one behind a companion of {@code owner}. */
    public static void got(Player owner, Player character, Item it) {
        if (Deviation.COMPANION_UPGRADES.on() && owner.companions != null) {
            Arrays.stream(owner.companions).filter(c -> c != null && c.snapshot() == character).forEach(c -> c.newGear.add(it));
        }
    }

    /** Out of combat: compares what it got since the last time. */
    static void settle(World world, Player owner, Companion companion) {
        if (companion.newGear.isEmpty() || companion.isCasting() || companion.snapshot().trade != null) {
            return;
        }
        List<Item> all = new ArrayList<>(companion.newGear);
        companion.newGear.clear();
        if (Deviation.COMPANION_UPGRADES.on()) {
            wear(world, owner, companion, all, false);
        }
    }

    /** The player asks for it: everything in the bags counts, also what becomes soulbound. @return what to tell the player */
    static String wearAll(World world, Player owner, Companion companion) {
        String name = companion.snapshot().name;
        if (companion.worldBody() == null || !companion.worldBody().alive() || companion.worldBody().inCombat || owner.inCombat) {
            return name + " can't change gear now.";
        }
        if (companion.snapshot().trade != null) {
            return "Finish the trade with " + name + " first.";
        }
        companion.newGear.clear();
        int worn = wear(world, owner, companion, CompanionBags.items(companion.snapshot()), true);
        return worn == 0 ? name + " has nothing better in the bags." : null;
    }

    /** How much better {@code it} would make this member of the party; 0 when it is no upgrade. */
    public static double gain(World world, Player owner, Player member, Item it) {
        Companion companion = owner.companions == null ? null : Arrays.stream(owner.companions)
                .filter(c -> c != null && c.snapshot() == member).findFirst().orElse(null);
        CompanionWorth worth = companion == null ? CompanionWorth.ofPlayer(world, member) : CompanionWorth.of(world, companion);
        Swap best = best(world, worth, companion == null ? null : companion.pet(), List.of(it));
        return best == null ? 0 : best.gain;
    }

    private static int wear(World world, Player owner, Companion companion, Collection<Item> found, boolean mayBind) {
        Player snap = companion.snapshot();
        CompanionWorth worth = CompanionWorth.of(world, companion);
        List<Item> left = new ArrayList<>(found);
        int worn = 0;
        for (Swap next = next(world, worth, companion, left); next != null; next = next(world, worth, companion, left)) {
            left.remove(next.item);
            ItemTemplate t = world.objectMgr.item(next.item.entry);
            if (!mayBind && ItemBinding.bindsWhenWorn(next.item, t)) {
                CompanionBags.tell(owner, snap.name + " could use " + t.name
                        + ", but it becomes soulbound. Choose Wear upgrades to allow it.");
            } else if (swap(world, snap, next)) {
                worn++;
                CompanionBags.tell(owner, snap.name + " puts on " + t.name + ".");
            }
        }
        if (worn > 0) {
            ItemBinding.worn(snap, world.objectMgr.items);
            snap.gearStale = true;
            AutoShot.equipCarriedAmmo(world, snap);
            show(world, owner, companion);
            world.characters.save(snap);
        }
        return worn;
    }

    private static Swap next(World world, CompanionWorth worth, Companion companion, List<Item> left) {
        List<Item> bags = CompanionBags.items(worth.who);
        return best(world, worth, companion.pet(), left.stream().filter(bags::contains).toList());
    }

    private static Swap best(World world, CompanionWorth worth, Pet bar, List<Item> items) {
        return items.stream().flatMap(it -> places(world, worth.who, it).mapToObj(slot -> compare(world, worth, bar, it, slot)))
                .filter(Objects::nonNull).max(Comparator.comparingDouble(Swap::gain)).orElse(null);
    }

    private static IntStream places(World world, Player who, Item it) {
        ItemTemplate t = world.objectMgr.item(it.entry);
        boolean gear = t != null && (t.itemClass == Player.ITEM_CLASS_WEAPON || t.itemClass == Player.ITEM_CLASS_ARMOR);
        return !gear ? IntStream.empty() : IntStream.range(0, Player.EQUIPMENT_SLOT_END)
                .filter(slot -> slot != SHIRT && slot != TABARD && EquipSlots.fits(who, t.inventoryType, slot));
    }

    /** Null when {@code it} is no upgrade in {@code slot}, or may not go there. */
    private static Swap compare(World world, CompanionWorth worth, Pet bar, Item it, int slot) {
        Player who = worth.who;
        ItemTemplate t = world.objectMgr.item(it.entry);
        int answer = EquipRules.wear(who, it, slot, world.objectMgr::item);
        if (it.broken() || answer != EquipRules.OK && answer != EquipRules.IN_COMBAT || !trained(who, t)) {
            return null;
        }
        List<Item> old = replaced(who, t, slot);
        double before = 0;
        for (Item each : old) {
            if (!mayGo(world, worth, each, t) || !barAllows(world, bar, each, t)) {
                return null;
            }
            before += worth.item(each, each.slot);
        }
        double after = worth.item(it, slot);
        if (slot == Player.EQUIPMENT_SLOT_RANGED && !old.isEmpty() && !shoots(world, who, it, old.get(0))) {
            return null;
        }
        if (old.isEmpty()) {
            return new Swap(it, slot, Math.max(after, SOMETHING));
        }
        return after > before * BETTER_BY ? new Swap(it, slot, after - before) : null;
    }

    /** What {@code who} never learned stays in the bag, also when everybody may wear everything. */
    private static boolean trained(Player who, ItemTemplate t) {
        return t.itemClass == Player.ITEM_CLASS_WEAPON
                ? t.subClass != FISHING_POLE && FreeEquipment.standardWeapon(who, t.subClass)
                : FreeEquipment.standardArmor(who, t.subClass);
    }

    /** What leaves its place: a two-hander also asks for the other hand. */
    private static List<Item> replaced(Player who, ItemTemplate t, int slot) {
        return Stream.of(who.itemAt(0, slot),
                EquipRules.twoHander(t) ? who.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND) : null).filter(Objects::nonNull).toList();
    }

    private static boolean mayGo(World world, CompanionWorth worth, Item worn, ItemTemplate by) {
        ItemTemplate t = world.objectMgr.item(worn.entry);
        if (t == null) {
            return true;
        }
        boolean shield = t.itemClass == Player.ITEM_CLASS_ARMOR && t.subClass == SHIELD;
        boolean keepsShield = shield && worth.style == Style.TANK && !(by.itemClass == t.itemClass && by.subClass == SHIELD);
        return !keepsShield && t.inventoryType != TYPE_TRINKET && t.inventoryType != TYPE_RELIC
                && !special(world, t) && world.spells.rules.enchants.of(worn.enchant).isEmpty()
                && !partOfSet(world, worth.who, t);
    }

    /** Something to use, a chance on hit, or an effect that is not a stat. */
    private static boolean special(World world, ItemTemplate t) {
        return IntStream.range(0, t.spellId.length).filter(i -> t.spellId[i] != 0).anyMatch(i -> {
            SpellInfo sp = world.spells.catalog.info(t.spellId[i]);
            return t.spellTrigger[i] != ON_EQUIP
                    || sp != null && CompanionItemUse.effects(world, sp).anyMatch(e -> SPECIAL_AURAS.contains(e.aura()));
        });
    }

    /** Whether taking off one piece ends a bonus of its set. */
    private static boolean partOfSet(World world, Player who, ItemTemplate t) {
        if (t.itemSet == 0) {
            return false;
        }
        int pieces = (int) IntStream.range(0, Player.EQUIPMENT_SLOT_END).mapToObj(slot -> who.itemAt(0, slot))
                .filter(Objects::nonNull).map(it -> world.objectMgr.item(it.entry))
                .filter(each -> each != null && each.itemSet == t.itemSet).count();
        return world.spells.rules.sets.spells(who, t.itemSet, pieces).size()
                > world.spells.rules.sets.spells(who, t.itemSet, pieces - 1).size();
    }

    /** Backstab stays possible: a spell on the bar that the old weapon suits must suit the new one. */
    private static boolean barAllows(World world, Pet bar, Item worn, ItemTemplate by) {
        ItemTemplate t = world.objectMgr.item(worn.entry);
        if (bar == null || t == null || t.itemClass != Player.ITEM_CLASS_WEAPON) {
            return true;
        }
        int kept = by.itemClass == Player.ITEM_CLASS_WEAPON ? 1 << by.subClass : 0;
        return IntStream.range(PetHandlerBar.SPELL_SLOT_START, PetHandlerBar.SPELL_SLOT_END)
                .map(i -> world.spells.rules.weapons.of(bar.actionBar[i] & 0xFFFFFF))
                .allMatch(mask -> (mask & 1 << t.subClass) == 0 || (mask & kept) != 0);
    }

    /** A hunter only takes to another kind of ammunition when there is some in the bags. */
    private static boolean shoots(World world, Player who, Item it, Item worn) {
        int needs = ammunition(world, it);
        return who.clazz != Player.CLASS_HUNTER || needs == ammunition(world, worn) || CompanionBags.items(who).stream()
                .map(each -> world.objectMgr.item(each.entry))
                .anyMatch(t -> t != null && t.itemClass == PROJECTILE && t.subClass == needs);
    }

    private static int ammunition(World world, Item weapon) {
        return world.objectMgr.item(weapon.entry).subClass == AutoShot.SUBCLASS_GUN
                ? AutoShot.SUBCLASS_BULLET : AutoShot.SUBCLASS_ARROW;
    }

    /** @return false when the bags have no room for what comes off */
    private static boolean swap(World world, Player snap, Swap what) {
        List<Item> old = replaced(snap, world.objectMgr.item(what.item.entry), what.slot);
        int free = old.size() > 1 ? snap.firstFreeBagSlot() : 0;
        if (free < 0) {
            return false;
        }
        List<Item> moved = new ArrayList<>(List.of(what.item));
        moved.addAll(old);
        CompanionBags.place(snap, moved, Arrays.copyOf(new int[] {0, what.item.bag, 0}, moved.size()),
                Arrays.copyOf(new int[] {what.slot, what.item.slot, free}, moved.size()));
        return true;
    }

    /** What is in the hands, and the rest of the look. */
    private static void show(World world, Player owner, Companion companion) {
        Creature body = companion.worldBody();
        CompanionAppearance.dress(body, companion.snapshot(), world.objectMgr);
        var hands = UpdateBuilder.maybeCompress(UpdateBuilder.values(body,
                IntStream.range(0, VIRTUAL_FIELDS).map(i -> UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + i).toArray()));
        CompanionViewers.sendToViewers(world, owner, body, hands.opcode(), hands.payload());
        if (!body.looks.showsForm()) {
            CompanionViewers.sendToViewers(world, owner, body, Opcodes.SMSG_MIRRORIMAGE_DATA,
                    CompanionAppearance.encodeLook(body, companion.snapshot(), world.objectMgr));
        }
    }
}
