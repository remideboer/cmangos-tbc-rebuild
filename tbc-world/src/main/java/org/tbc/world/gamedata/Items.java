package org.tbc.world.gamedata;

import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.PageText;

import java.lang.reflect.Array;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * Every kind of item, the lists of random properties that they roll from, and the pages of books.
 *
 * <p>Changes when: the server wants to know something else about items.
 * <p>Works with: {@link ItemReader} and {@link CmangosItemReader} (fill it), {@code ItemLoader} (hands it to the rules).
 */
public record Items(Map<Integer, ItemTemplate> kinds, Map<Integer, List<Chance>> randomLists,
                    Map<Integer, PageText> pages) {
    /** For a world without a database. */
    public static final Items NONE = new Items(Map.of(), Map.of(), Map.of());
    /** Warrior to druid; 6 and 10 do not exist. */
    static final int CLASSES = 0b101_1101_1111;
    /** Human to draenei; 9 does not exist. */
    static final int RACES = 0b110_1111_1111;
    private static final int EVERYONE = -1;

    /** {@code number} is a property or a suffix in the files of the client. */
    public record Chance(int number, float percent) {
    }

    List<CreatureTables.Food> food() {
        return kinds.values().stream().filter(t -> t.foodType > 0)
                .map(t -> new CreatureTables.Food(t.entry, t.foodType, t.itemLevel)).toList();
    }

    /**
     * Without what means nothing: the language of an item without a page, the charges of a spell that is not there. Our
     * own tables have no place for it. docs/content-database.md names what a player could notice.
     */
    public Items tidied() {
        kinds.values().forEach(Items::tidy);
        TreeSet<Integer> used = new TreeSet<>();
        kinds.values().forEach(t -> used.add(t.randomProperty != 0 ? t.randomProperty : t.randomSuffix));
        Map<Integer, List<Chance>> lists = new HashMap<>();
        randomLists.forEach((id, list) -> {
            if (used.contains(id)) {
                lists.put(id, list.stream().sorted(Comparator.comparingInt(Chance::number)).toList());
            }
        });
        return new Items(kinds, lists, pages);
    }

    private static void tidy(ItemTemplate t) {
        t.allowableClass = mask(t.allowableClass, CLASSES);
        t.allowableRace = mask(t.allowableRace, RACES);
        t.requiredCityRank = 0;
        t.requiredSkillRank = t.requiredSkill == 0 ? 0 : t.requiredSkillRank;
        t.requiredReputationRank = t.requiredReputationFaction == 0 ? 0 : t.requiredReputationRank;
        t.languageId = t.pageText == 0 ? 0 : t.languageId;
        t.pageMaterial = t.pageText == 0 ? 0 : t.pageMaterial;
        t.sheath = t.inventoryType == 0 ? 0 : t.sheath;
        t.requiredDisenchantSkill = t.disenchantId == 0 ? -1 : t.requiredDisenchantSkill;
        for (int i = 0; i < t.statType.length; i++) {
            t.statType[i] = t.statValue[i] == 0 ? 0 : t.statType[i];
        }
        for (int i = 0; i < t.dmgType.length; i++) {
            t.dmgType[i] = t.dmgMin[i] == 0 && t.dmgMax[i] == 0 ? 0 : t.dmgType[i];
        }
        for (int i = 0; i < t.socketContent.length; i++) {
            t.socketContent[i] = 0;
        }
        for (int i = 0; i < t.spellId.length; i++) {
            boolean spell = t.spellId[i] != 0;
            t.spellTrigger[i] = spell ? t.spellTrigger[i] : 0;
            t.spellCharges[i] = spell ? t.spellCharges[i] : 0;
            t.spellCategory[i] = spell ? t.spellCategory[i] : 0;
            t.spellPerMinute[i] = spell ? Math.max(0, t.spellPerMinute[i]) : 0;
            t.spellCooldown[i] = spell ? Math.max(-1, t.spellCooldown[i]) : -1;
            t.spellCategoryCooldown[i] = spell ? Math.max(-1, t.spellCategoryCooldown[i]) : -1;
        }
    }

    /** No one at all is taken for everyone: the tokens of Tier 4 have race mask 0, and every race turns them in. */
    private static int mask(int of, int all) {
        int some = of & all;
        return some == 0 || some == all ? EVERYONE : some;
    }

    /** What is not the same in {@code other}, the first {@code most} of it, in words. */
    public List<String> differences(Items other, int most) {
        List<String> out = new ArrayList<>();
        TreeSet<Integer> all = new TreeSet<>(kinds.keySet());
        all.addAll(other.kinds.keySet());
        for (int id : all) {
            ItemTemplate mine = kinds.get(id);
            ItemTemplate theirs = other.kinds.get(id);
            if (mine == null || theirs == null) {
                out.add("item " + id + " is only in one of them");
            } else {
                compare(mine, theirs, out);
            }
            if (out.size() >= most) {
                return out.subList(0, most);
            }
        }
        if (!randomLists.equals(other.randomLists)) {
            out.add("the lists of random properties");
        }
        if (!pages.equals(other.pages)) {
            out.add("the pages of books");
        }
        return out;
    }

    /** By way of the fields themselves, so a new one cannot be forgotten here. */
    private static void compare(ItemTemplate mine, ItemTemplate theirs, List<String> out) {
        try {
            for (Field f : ItemTemplate.class.getFields()) {
                String a = text(f.get(mine));
                String b = text(f.get(theirs));
                if (!a.equals(b)) {
                    out.add("item " + mine.entry + " " + f.getName() + ": " + a + " became " + b);
                }
            }
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(Object value) {
        if (value == null || !value.getClass().isArray()) {
            return String.valueOf(value);
        }
        List<Object> each = new ArrayList<>();
        for (int i = 0; i < Array.getLength(value); i++) {
            each.add(Array.get(value, i));
        }
        return each.toString();
    }
}
