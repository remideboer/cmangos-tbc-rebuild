package org.tbc.world.content;

/** Subset of item_template used by SMSG_ITEM_QUERY_SINGLE_RESPONSE. */
public final class ItemTemplate {
    public int entry;
    public int itemClass;
    public int subClass;
    public int unk = -1;
    public String name = "";
    public int displayId;
    public int quality;
    public int flags;
    public int buyPrice;
    public int sellPrice;
    public int inventoryType;
    public int allowableClass = -1;
    public int allowableRace = -1;
    public int itemLevel;
    public int requiredLevel;
    public int requiredSkill;
    public int requiredSkillRank;
    public int requiredSpell;
    public int requiredHonorRank;
    public int requiredCityRank;
    public int requiredReputationFaction;
    public int requiredReputationRank;
    public int maxCount;
    public int stackable = 1;
    /** item_template.buycount. Ammo is 200: one vendor click is that many. */
    public int buyCount = 1;
    public int containerSlots;
    public final int[] statType = new int[10];
    public final int[] statValue = new int[10];
    public final float[] dmgMin = new float[5];
    public final float[] dmgMax = new float[5];
    public final int[] dmgType = new int[5];
    public int armor;
    public int holyRes;
    public int fireRes;
    public int natureRes;
    public int frostRes;
    public int shadowRes;
    public int arcaneRes;
    public int delay = 1000;
    public int ammoType;
    public float rangedModRange;
    public int bonding;
    public String description = "";
    public int pageText;
    public int languageId;
    public int pageMaterial;
    public int startQuest;
    public int lockId;
    /** Copper in a lockbox. */
    public int minMoney;
    public int maxMoney;
    public int material;
    public int sheath;
    public int randomProperty;
    public int randomSuffix;
    /** The tables behind these two, or null when the item has neither. */
    public RandomProperties rolls;
    public int block;
    public int itemSet;
    public int maxDurability;
    public int area;
    public int map;
    public int bagFamily;
    public int totemCategory;
    public final int[] socketColor = new int[3];
    public final int[] socketContent = new int[3];
    public int socketBonus;
    public int gemProperties;
    /** disenchant_loot_template entry; 0 can not be disenchanted. */
    public int disenchantId;
    public int requiredDisenchantSkill = -1;
    public float armorDamageModifier;
    public int duration;
    /** What a pet must like to eat it, from 1 for meat; 0 is no food. */
    public int foodType;
    /** item_template spellid_1..5 / spelltrigger_1..5 / spellcharges_1..5. */
    public final int[] spellId = new int[5];
    public final int[] spellTrigger = new int[5];
    public final int[] spellCharges = new int[5];
    /** item_template spellppmRate_1..5: procs per minute of a "Chance on hit" line, 0 for the default. */
    public final float[] spellPerMinute = new float[5];
    /** item_template spellcooldown_1..5 / spellcategory_1..5 / spellcategorycooldown_1..5 (-1 = use Spell.dbc). */
    public final int[] spellCooldown = {-1, -1, -1, -1, -1};
    public final int[] spellCategory = new int[5];
    public final int[] spellCategoryCooldown = {-1, -1, -1, -1, -1};
}

