package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Auction;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * The search form of the auction window (CMaNGOS HandleAuctionListItems, BuildListAuctionItems, AuctionSorter).
 * Fields: spec/03-protocol/packets/auction.md
 *
 * <p>Changes when: the client gets another search field or another order. The packets around it are in
 * {@link AuctionHandler}.
 * <p>Works with: {@link Auction} (what is searched), {@link ItemTemplate} (name, level, quality and kind to match).
 */
record AuctionSearch(int from, String name, int minLevel, int maxLevel, int slot, int itemClass, int subClass,
                     int quality, boolean usable, boolean everything, Comparator<Auction> order) {
    private static final int ANY = -1;
    private static final int COLUMNS = 12;
    private static final int INVTYPE_CHEST = 5;
    private static final int INVTYPE_ROBE = 20;
    private static final int ITEM_CLASS_RECIPE = 9;
    /** Everything after the name but the columns: two levels, four filters, two switches and the column count. */
    private static final int FORM_BYTES = 21;

    /** What the client asks for, or null when it makes no sense. */
    static AuctionSearch read(World world, WowBuffer in) {
        int from = in.getU32();
        String name = in.getCString().toLowerCase(Locale.ROOT);
        if (in.remaining() < FORM_BYTES) {
            return null;
        }
        int minLevel = in.getU8();
        int maxLevel = in.getU8();
        int slot = in.getU32();
        int itemClass = in.getU32();
        int subClass = in.getU32();
        int quality = in.getU32();
        boolean usable = in.getU8() != 0;
        boolean everything = in.getU8() != 0;
        int columns = in.getU8();
        if (columns >= COLUMNS || in.remaining() < columns * 2) {
            return null;
        }
        Comparator<Auction> order = (a, b) -> 0;
        for (int i = 0; i < columns; i++) {
            int column = in.getU8();
            boolean reversed = in.getU8() != 0;
            if (column >= COLUMNS) {
                return null;
            }
            Comparator<Auction> by = by(world, column);
            order = order.thenComparing(reversed ? by.reversed() : by);
        }
        return new AuctionSearch(from, name, minLevel, maxLevel, slot, itemClass, subClass, quality, usable,
                everything, order);
    }

    List<Auction> in(World world, Player p, Stream<Auction> listings) {
        return listings.filter(a -> everything || matches(world, p, a)).sorted(order).toList();
    }

    private boolean matches(World world, Player p, Auction a) {
        ItemTemplate t = world.objectMgr.item(a.itemEntry());
        if (t == null) {
            return false;
        }
        return (itemClass == ANY || t.itemClass == itemClass)
                && (subClass == ANY || t.subClass == subClass)
                && (slot == ANY || t.inventoryType == slot
                        || slot == INVTYPE_CHEST && t.inventoryType == INVTYPE_ROBE)
                && (quality == ANY || t.quality >= quality)
                && (minLevel == 0 || t.requiredLevel >= minLevel && (maxLevel == 0 || t.requiredLevel <= maxLevel))
                && (!usable || usable(world, p, t))
                && a.name().toLowerCase(Locale.ROOT).contains(name);
    }

    /** Player::CanUseItem, and a recipe that is not known yet. */
    private static boolean usable(World world, Player p, ItemTemplate t) {
        if (p.level < t.requiredLevel || !allows(t.allowableClass, p.clazz) || !allows(t.allowableRace, p.race)
                || t.requiredSkill != 0 && p.skills.skillTotal(t.requiredSkill) < Math.max(1, t.requiredSkillRank)
                || t.requiredSpell != 0 && !p.spells.contains(t.requiredSpell)) {
            return false;
        }
        if (t.itemClass == Player.ITEM_CLASS_WEAPON) {
            return (p.weaponProficiency() & 1 << t.subClass) != 0;
        }
        if (t.itemClass == Player.ITEM_CLASS_ARMOR) {
            return t.subClass == 0 || (p.armorProficiency() & 1 << t.subClass) != 0;
        }
        return t.itemClass != ITEM_CLASS_RECIPE || !known(world, p, t);
    }

    private static boolean known(World world, Player p, ItemTemplate recipe) {
        for (int spell : recipe.spellId) {
            if (p.spells.contains(spell)
                    || world.spells.rules.learnsWith.of(spell).stream().anyMatch(p.spells::contains)) {
                return true;
            }
        }
        return false;
    }

    private static boolean allows(int mask, int index) {
        return mask == ANY || (mask & 1 << index - 1) != 0;
    }

    /** AuctionEntry::CompareAuctionEntry. */
    private static Comparator<Auction> by(World world, int column) {
        Comparator<Auction> buyout = Comparator.comparingInt(Auction::buyout);
        Comparator<Auction> price = Comparator.comparingInt(a -> a.currentBid() != 0 ? a.currentBid() : a.startBid());
        return switch (column) {
            case 0 -> Comparator.comparingInt(a -> template(world, a).requiredLevel);
            case 1 -> Comparator.comparingInt(a -> template(world, a).quality);
            case 2 -> buyout.thenComparingInt(Auction::currentBid);
            case 3 -> Comparator.comparingLong(Auction::expiresMs);
            case 4 -> Comparator.comparingLong(Auction::bidder);
            case 5 -> Comparator.comparing(Auction::name);
            case 6 -> price.thenComparing(buyout);
            case 7 -> Comparator.comparing(a -> seller(world, a));
            case 8 -> price;
            case 9 -> Comparator.comparingInt(a -> a.item() == null ? 1 : a.item().count);
            case 10 -> buyout;
            default -> (a, b) -> 0;
        };
    }

    private static ItemTemplate template(World world, Auction a) {
        ItemTemplate t = world.objectMgr.item(a.itemEntry());
        return t == null ? new ItemTemplate() : t;
    }

    private static String seller(World world, Auction a) {
        String name = world.characters.nameByGuid(a.owner());
        return name == null ? "" : name;
    }
}
