package org.tbc.world.gamedata;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The words that our tables use for the numbers of the client. The tables refuse any other word.
 *
 * <p>Changes when: an item has a number without a word; the table then needs the word too.
 * <p>Works with: {@link ItemTables} (writes and reads them).
 */
enum ItemWords {
    QUALITY(0, "poor", "common", "uncommon", "rare", "epic", "legendary", "artifact"),
    BINDS(0, "never", "on_pickup", "on_equip", "on_use", "quest"),
    MATERIAL(-1, "consumable", "unknown", "metal", "wood", "liquid", "jewelry", "chain", "plate", "cloth", "leather"),
    WORN_AS(1, "head", "neck", "shoulders", "shirt", "chest", "waist", "legs", "feet", "wrists", "hands", "finger",
            "trinket", "one_hand", "shield", "ranged", "cloak", "two_hand", "bag", "tabard", "robe", "main_hand",
            "off_hand", "held", "ammo", "thrown", "wand_or_gun", "quiver", "relic"),
    SHEATH(0, "not_shown", "main_hand", "off_hand", "back_left", "back_right", "hip_left", "hip_right", "shield"),
    SCHOOL(0, "physical", "holy", "fire", "nature", "frost", "shadow", "arcane"),
    STAT(0, "mana", "health", null, "agility", "strength", "intellect", "spirit", "stamina", null, null, null, null,
            "defense_rating", "dodge_rating", "parry_rating", "block_rating", "melee_hit_rating", "ranged_hit_rating",
            "spell_hit_rating", "melee_crit_rating", "ranged_crit_rating", "spell_crit_rating",
            "melee_hit_taken_rating", "ranged_hit_taken_rating", "spell_hit_taken_rating", "melee_crit_taken_rating",
            "ranged_crit_taken_rating", "spell_crit_taken_rating", "melee_haste_rating", "ranged_haste_rating",
            "spell_haste_rating", "hit_rating", "crit_rating", "hit_taken_rating", "crit_taken_rating",
            "resilience_rating", "haste_rating", "expertise_rating"),
    AMMO(2, "arrows", "bullets", "itself"),
    STANDING(0, "hated", "hostile", "unfriendly", "neutral", "friendly", "honored", "revered", "exalted"),
    CAST_WHEN(0, "used", "worn", "on_hit", "other", "soulstone", "carried", "learned"),
    FOOD(1, "meat", "fish", "cheese", "bread", "fungus", "fruit", "raw_meat", "raw_fish"),
    BACKGROUND(0, "plain", "parchment", "stone", "marble", "silver", "bronze", "valentine", "illidan"),
    /** One for each bit. */
    FLAG(0, "no_pickup", "conjured", "has_loot", "heroic", "deprecated", "no_destroy", "playercast", "no_equip_cooldown",
            "multi_loot_quest", "wrapper", "uses_resources", "multi_drop", "refundable", "petition", "has_text",
            "no_disenchant", "real_duration", "no_creator", "prospectable", "unique_equipped", "ignored_for_auras",
            "allowed_in_arena", "no_durability_loss", "usable_when_shapeshifted", "bit_24", "bit_25", "bit_26", "bit_27",
            "bit_28", "bit_29", "bit_30", "bit_31"),
    /** One for each bit. */
    BAG_FAMILY(0, "arrows", "bullets", "soul_shards", "leatherworking", "inscription", "herbs", "enchanting",
            "engineering", "keys", "gems", "mining", "soulbound_equipment", "vanity_pets", "currency", "quest_items"),
    /** 7 is on three test swords of Blizzard. */
    SOCKET(Map.of(1, "meta", 2, "red", 4, "yellow", 8, "blue", 7, "any"));

    private final Map<Integer, String> words;
    private final Map<String, Integer> numbers;

    ItemWords(int first, String... words) {
        this(byNumber(first, words));
    }

    ItemWords(Map<Integer, String> words) {
        this.words = words;
        this.numbers = words.entrySet().stream().collect(Collectors.toMap(Map.Entry::getValue, Map.Entry::getKey));
    }

    private static Map<Integer, String> byNumber(int first, String... words) {
        Map<Integer, String> out = new TreeMap<>();
        for (int i = 0; i < words.length; i++) {
            if (words[i] != null) {
                out.put(first + i, words[i]);
            }
        }
        return out;
    }

    String word(int number) {
        String word = words.get(number);
        if (word == null) {
            throw new IllegalStateException(name().toLowerCase(Locale.ROOT) + " " + number + " is not known");
        }
        return word;
    }

    int number(String word) {
        Integer number = numbers.get(word);
        if (number == null) {
            throw new IllegalStateException(name().toLowerCase(Locale.ROOT) + " \"" + word + "\" is not known");
        }
        return number;
    }

    /** The words of a number that is a list of bits. */
    List<String> ofBits(int bits) {
        return IntStream.range(0, Integer.SIZE).filter(i -> (bits >> i & 1) != 0).mapToObj(this::word).toList();
    }

    int bit(String word) {
        return 1 << number(word);
    }
}
