package org.tbc.world.content;

import org.tbc.world.classless.ArmorPenaltyPolicy;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.combat.AutoShot;
import org.tbc.world.combat.MainhandWeaponStats;
import org.tbc.world.combat.SheetAttackPower;
import org.tbc.world.entity.GearPower;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.entity.WornKinds;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.training.FreeEquipment;

import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * What the gear of a player adds up to: weapon damage, stats, armor, resistances, ratings and spell power, worked out
 * again at every change (CMaNGOS _ApplyItemBonuses, ApplyItemEquipSpell).
 *
 * <p>Changes when: an item gives another kind of bonus, or bonuses are added up in another way.
 * <p>Works with: {@link ObjectMgr} (calls it when gear changes), {@link GearPower} (the sums), {@link WornKinds} (what
 * is in the hands), {@link SheetAttackPower} (attack power), {@link FreeEquipment} (what untrained gear is worth
 * less).
 */
final class EquippedItemBonuses {
    private final Map<Integer, ItemTemplate> templates;
    /** Null in a catalog without a world: "Equip:" spells and enchants then add nothing. */
    SpellEngine spells;

    EquippedItemBonuses(Map<Integer, ItemTemplate> templates) {
        this.templates = templates;
    }

    /** ItemPrototype.h ITEM_SPELLTRIGGER_ON_EQUIP. */
    private static final int ITEM_SPELLTRIGGER_ON_EQUIP = 1;
    /** ItemPrototype.h ItemModType. */
    private static final int ITEM_MOD_MANA = 0;
    private static final int ITEM_MOD_HEALTH = 1;
    private static final int ITEM_MOD_AGILITY = 3;
    private static final int ITEM_MOD_STRENGTH = 4;
    private static final int ITEM_MOD_INTELLECT = 5;
    private static final int ITEM_MOD_SPIRIT = 6;
    private static final int ITEM_MOD_STAMINA = 7;
    private static final int ITEM_MOD_COUNT = 48;
    /** {@code {ITEM_MOD, CombatRating...}}: hit, crit and haste rating count for melee and ranged, not for spells. */
    private static final int[][] RATINGS = {{12, 1}, {13, 2}, {14, 3}, {15, 4}, {16, 5}, {17, 6}, {18, 7}, {19, 8},
        {20, 9}, {21, 10}, {22, 11}, {23, 12}, {24, 13}, {25, 14}, {26, 15}, {27, 16}, {28, 17}, {29, 18}, {30, 19},
        {31, 5, 6}, {32, 8, 9}, {33, 11, 12, 13}, {34, 14, 15, 16}, {35, 14, 15, 16}, {36, 17, 18}, {37, 23}};
    /** Armor subclasses. */
    private static final int PLATE = 4;
    private static final int SHIELD = 6;
    /** Unit stats 0..4 are strength, agility, stamina, intellect and spirit. */
    private static final int STRENGTH = 0;
    private static final int AGILITY = 1;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int SPIRIT = 4;

    /** UNIT_FIELD_MIN/MAXDAMAGE + BASEATTACKTIME from weapons; STAT2 / RESISTANCES from _ApplyItemBonuses. */
    void apply(Player p) {
        if (p == null) {
            return;
        }
        if (p.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH) <= 0f) {
            p.setFloat(UpdateFields.UNIT_FIELD_COMBATREACH, 1.5f);
        }
        syncWeaponAttack(p);
        Item offItem = p.itemAt(0, Player.EQUIPMENT_SLOT_OFFHAND);
        ItemTemplate off = equippedTemplate(p, Player.EQUIPMENT_SLOT_OFFHAND);
        if (offItem != null && off != null) {
            offItem.itemClass = off.itemClass;
        }
        // GetWeaponForAttack: Class == ITEM_CLASS_WEAPON only — shields must not keep OH swing fields.
        if (off != null && off.itemClass == Player.ITEM_CLASS_WEAPON && off.dmgMax[0] > 0f) {
            p.weaponPower.setBaseOffhandWeapon(off.dmgMin[0], off.dmgMax[0], off.delay > 0 ? off.delay : 2000);
        } else {
            p.weaponPower.setBaseOffhandWeapon(0f, 0f, 2000);
        }
        ItemTemplate ranged = equippedTemplate(p, Player.EQUIPMENT_SLOT_RANGED);
        p.attackTimes.arm(Unit.RANGED_ATTACK,
                ranged != null && ranged.itemClass == Player.ITEM_CLASS_WEAPON ? ranged.delay : 0);
        p.worn = kinds(p);
        GearPower gear = new GearPower();
        int[] mods = new int[ITEM_MOD_COUNT];
        float classlessSpeedPenalty = 0f;
        boolean classless = ClasslessCharacterPolicy.isClassless(p);
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            if (t.itemClass == Player.ITEM_CLASS_WEAPON && FreeEquipment.untrainedKind(p, t.subClass)) {
                addPart(t, mods, gear, FreeEquipment.weaponBonuses());
            } else {
                add(t, mods, gear, 0);
            }
            if (classless && t.itemClass == Player.ITEM_CLASS_ARMOR) {
                var allowed = ArmorPenaltyPolicy.forPiece(p, t);
                gear.resistances[0] += allowed.armor() - t.armor;
                mods[ITEM_MOD_STRENGTH] += allowed.strength() - sum(t, ITEM_MOD_STRENGTH);
                mods[ITEM_MOD_AGILITY] += allowed.agility() - sum(t, ITEM_MOD_AGILITY);
                classlessSpeedPenalty -= allowed.speedPenaltyPct() * 100f;
            }
            addEnchants(p, p.itemAt(0, slot), mods, gear);
        }
        addSets(p, gear);
        for (int slot = Player.INVENTORY_SLOT_BAG_START; slot < Player.INVENTORY_SLOT_BAG_END; slot++) {
            ItemTemplate quiver = equippedTemplate(p, slot);
            if (quiver != null) {
                addEquipLines(quiver, gear, 0);
            }
        }
        publish(p, mods, gear);
        p.speeds.setEquipmentSpeedPenaltyPct(classless ? classlessSpeedPenalty : 0f);
        applyEquippedItemSpells(p);
        p.weaponPower.updateExpertise();
    }

    private WornKinds kinds(Player p) {
        int armor = 0;
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t != null && t.itemClass == Player.ITEM_CLASS_ARMOR && t.subClass <= PLATE) {
                armor = Math.max(armor, t.subClass);
            }
        }
        ItemTemplate off = equippedTemplate(p, Player.EQUIPMENT_SLOT_OFFHAND);
        return new WornKinds(armor, off != null && off.itemClass == Player.ITEM_CLASS_ARMOR && off.subClass == SHIELD,
                weaponKind(p, Player.EQUIPMENT_SLOT_MAINHAND), weaponKind(p, Player.EQUIPMENT_SLOT_OFFHAND),
                weaponKind(p, Player.EQUIPMENT_SLOT_RANGED));
    }

    private int weaponKind(Player p, int slot) {
        ItemTemplate t = equippedTemplate(p, slot);
        return t == null || t.itemClass != Player.ITEM_CLASS_WEAPON ? WornKinds.EMPTY : t.subClass;
    }

    /** As {@link #add}, with only a part of the stats and "Equip:" lines. */
    private void addPart(ItemTemplate t, int[] mods, GearPower gear, float part) {
        int[] own = new int[ITEM_MOD_COUNT];
        GearPower lines = new GearPower();
        add(t, own, lines, 0);
        for (int i = 0; i < own.length; i++) {
            mods[i] += Math.round(own[i] * part);
        }
        gear.addPart(lines, part);
    }

    /** The stats, resistances and "Equip:" lines of one item. */
    private void add(ItemTemplate t, int[] mods, GearPower gear, int spellAmount) {
        gear.block += t.block;
        int[] schools = {t.armor, t.holyRes, t.fireRes, t.natureRes, t.frostRes, t.shadowRes, t.arcaneRes};
        for (int i = 0; i < schools.length; i++) {
            gear.resistances[i] += schools[i];
        }
        for (int i = 0; i < t.statType.length; i++) {
            if (t.statType[i] >= 0 && t.statType[i] < ITEM_MOD_COUNT) {
                mods[t.statType[i]] += t.statValue[i];
            }
        }
        addEquipLines(t, gear, spellAmount);
    }

    private void addEquipLines(ItemTemplate t, GearPower gear, int amount) {
        for (int i = 0; i < t.spellId.length; i++) {
            if (t.spellTrigger[i] == ITEM_SPELLTRIGGER_ON_EQUIP && t.spellId[i] != 0) {
                addSpell(t.spellId[i], gear, amount);
            }
        }
    }

    /** {@code amount} 0 is that of the spell itself. */
    private void addSpell(int spellId, GearPower gear, int amount) {
        gear.spells.add(spellId);
        if (spells != null && spells.catalog.info(spellId) != null) {
            spells.rules.equip.add(spells, spellId, gear, amount);
        } else if (spellId == Content.SPELL_ATTACK_POWER_60) {
            gear.addAttackPower(0, Content.SPELL_ATTACK_POWER_60_AMOUNT);
        }
    }

    /** Every set once, for all its worn pieces. */
    private void addSets(Player p, GearPower gear) {
        Map<Integer, Integer> pieces = new TreeMap<>();
        for (int slot = 0; spells != null && slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t != null && t.itemSet != 0) {
                pieces.merge(t.itemSet, 1, Integer::sum);
            }
        }
        pieces.forEach((set, worn) -> spells.rules.sets.spells(p, set, worn).forEach(id -> addSpell(id, gear, 0)));
    }

    /** Player::ApplyEnchantment for every enchant of the item, the gems and the random property included. */
    private void addEnchants(Player p, Item item, int[] mods, GearPower gear) {
        if (spells == null) {
            return;
        }
        addEnchants(p, item, mods, gear, item.tempEnchant);
    }

    /** {@code temporary} is an oil, a stone or a poison on top of what stays; 0 for none. */
    private void addEnchants(Player p, Item item, int[] mods, GearPower gear, int temporary) {
        for (int id : new int[] {item.enchant, temporary, item.gems[0], item.gems[1], item.gems[2], item.socketBonus}) {
            ItemTemplate gives = spells.rules.enchants.gear(id);
            if (gives != null && spells.rules.gems.active(p, id, templates::get)) {
                add(gives, mods, gear, 0);
            }
            if (spells.rules.gems.active(p, id, templates::get)) {
                gear.addWeaponDamage(item.slot, spells.rules.enchants.blow(p, item, id));
            }
        }
        for (int i = 0; i < item.propertyEnchants.length; i++) {
            ItemTemplate gives = spells.rules.enchants.gear(item.propertyEnchants[i], item.propertyAmounts[i]);
            if (gives != null) {
                add(gives, mods, gear, item.propertyAmounts[i]);
                gear.addWeaponDamage(item.slot, (int) gives.dmgMin[0]);
            }
        }
    }

    private static int sum(ItemTemplate t, int mod) {
        int sum = 0;
        for (int i = 0; i < t.statType.length; i++) {
            sum += t.statType[i] == mod ? t.statValue[i] : 0;
        }
        return sum;
    }

    /** What {@code item} gives by itself, with its lasting enchants and gems, worn or not. */
    ItemPower ofOne(Player p, Item item) {
        ItemTemplate t = templates.get(item.entry);
        GearPower gear = new GearPower();
        int[] mods = new int[ITEM_MOD_COUNT];
        add(t, mods, gear, 0);
        if (spells != null) {
            addEnchants(p, item, mods, gear, 0);
        }
        addRatings(mods, gear);
        int[] stats = {ITEM_MOD_STRENGTH, ITEM_MOD_AGILITY, ITEM_MOD_STAMINA, ITEM_MOD_INTELLECT, ITEM_MOD_SPIRIT};
        for (int i = 0; i < stats.length; i++) {
            gear.stats[i] += mods[stats[i]];
        }
        return new ItemPower(gear, mods[ITEM_MOD_HEALTH]);
    }

    private static void addRatings(int[] mods, GearPower gear) {
        for (int[] rating : RATINGS) {
            for (int i = 1; i < rating.length; i++) {
                gear.ratings[rating[i]] += mods[rating[0]];
            }
        }
    }

    /** UpdateAllStats: every total goes to its field; what auras added to that field stays. */
    private static void publish(Player p, int[] mods, GearPower gear) {
        addRatings(mods, gear);
        p.gear = gear;
        p.applyGearBonuses(mods[ITEM_MOD_STAMINA] + gear.stats[STAMINA], gear.resistances[0],
                mods[ITEM_MOD_AGILITY] + gear.stats[AGILITY], mods[ITEM_MOD_STRENGTH] + gear.stats[STRENGTH],
                mods[ITEM_MOD_INTELLECT] + gear.stats[INTELLECT], mods[ITEM_MOD_SPIRIT] + gear.stats[SPIRIT],
                mods[ITEM_MOD_HEALTH], mods[ITEM_MOD_MANA]);
        for (int school = 1; school < gear.resistances.length; school++) {
            p.base(UpdateFields.UNIT_FIELD_RESISTANCES + school, gear.resistances[school]);
        }
        for (int rating = 1; rating < GearPower.RATINGS; rating++) {
            p.base(UpdateFields.PLAYER_FIELD_COMBAT_RATING_1 + rating, gear.ratings[rating]);
        }
        p.base(UpdateFields.PLAYER_SHIELD_BLOCK, gear.block);
        p.base(UpdateFields.PLAYER_FIELD_MOD_HEALING_DONE_POS, gear.healing);
        p.base(UpdateFields.UNIT_FIELD_RANGED_ATTACK_POWER_MODS, p.isWandUser() ? 0 : gear.rangedAttackPower);
        p.base(UpdateFields.PLAYER_FIELD_MOD_TARGET_PHYSICAL_RESISTANCE, gear.targetArmor);
        p.base(UpdateFields.PLAYER_FIELD_MOD_TARGET_RESISTANCE, gear.targetResistance);
        p.base(UpdateFields.PLAYER_FIELD_MOD_DAMAGE_DONE_POS, gear.physical());
        p.updateSpellDamageBonusDone(gear.spellDamage(2), gear.spellDamage(4), gear.spellDamage(8),
                gear.spellDamage(16), gear.spellDamage(32), gear.spellDamage(64));
        p.recovery.updateManaRegen();
        p.weaponPower.setEquippedAttackPowerBonus(gear.attackPower(p.shapeshiftForm()));
        p.gearStale = false;
        SheetAttackPower.refresh(p, null);
    }

    /** Player::ApplyItemEquipSpell — ITEM_SPELLTRIGGER_ON_EQUIP writes UNIT_FIELD_AURA. */
    private void applyEquippedItemSpells(Player p) {
        Set<Integer> wanted = new LinkedHashSet<>();
        for (int slot = 0; slot < Player.EQUIPMENT_SLOT_END; slot++) {
            ItemTemplate t = equippedTemplate(p, slot);
            if (t == null) {
                continue;
            }
            for (int i = 0; i < t.spellId.length; i++) {
                if (t.spellId[i] == 0 || t.spellTrigger[i] != ITEM_SPELLTRIGGER_ON_EQUIP) {
                    continue;
                }
                wanted.add(t.spellId[i]);
            }
        }
        p.syncItemEquipAuras(wanted);
    }

    /**
     * Heal mainhand Item weapon line from template and push UNIT_FIELD attack speed/damage.
     * Cheap enough to call before seal procs so SoR handedness matches the client buff tooltip.
     */
    void syncWeaponAttack(Player p) {
        if (p == null) {
            return;
        }
        healEquippedWeaponLine(p, Player.EQUIPMENT_SLOT_MAINHAND);
        healEquippedWeaponLine(p, Player.EQUIPMENT_SLOT_OFFHAND);
        ItemTemplate main = equippedTemplate(p, Player.EQUIPMENT_SLOT_MAINHAND);
        if (main != null && main.dmgMax[0] > 0f) {
            p.weaponPower.setBaseMainhandWeapon(main.dmgMin[0], main.dmgMax[0],
                    main.delay > 0 ? main.delay : 2000);
        } else {
            p.weaponPower.setBaseMainhandWeapon(1.0f, 3.0f, 2000);
        }
        armRanged(p);
    }

    /** The ranged weapon and the arrows or bullets for it. A wand and a thrown weapon use none. */
    private void armRanged(Player p) {
        Item it = p.durability.usable(Player.EQUIPMENT_SLOT_RANGED);
        ItemTemplate t = equippedTemplate(p, Player.EQUIPMENT_SLOT_RANGED);
        if (it == null || (t == null ? it.itemClass : t.itemClass) != Player.ITEM_CLASS_WEAPON) {
            p.ranged.arm(0f, 0f, 1, 0f, 0f);
            return;
        }
        int subClass = t == null ? it.subClass : t.subClass;
        boolean shoots = subClass == AutoShot.SUBCLASS_BOW || subClass == AutoShot.SUBCLASS_GUN
                || subClass == AutoShot.SUBCLASS_CROSSBOW;
        ItemTemplate ammo = shoots ? templates.get(p.getInt(UpdateFields.PLAYER_AMMO_ID)) : null;
        p.ranged.arm(t == null ? it.dmgMin : t.dmgMin[0], t == null ? it.dmgMax : t.dmgMax[0],
                t == null ? 1 : 1 << t.dmgType[0], ammo == null ? 0f : ammo.dmgMin[0], ammo == null ? 0f : ammo.dmgMax[0]);
    }

    /**
     * Copy subclass / inventoryType / delay / dmg from template. Normalizes InventoryType to
     * {@link SpellEngine#INVTYPE_2HWEAPON} when subclass is a 2H weapon (client $HND / SoR).
     */
    static void applyWeaponProto(Item it, ItemTemplate t) {
        if (it == null || t == null) {
            return;
        }
        it.itemClass = t.itemClass;
        it.containerSlots = t.containerSlots;
        it.subClass = t.subClass;
        it.inventoryType = t.inventoryType;
        it.delay = t.delay;
        it.dmgMin = t.dmgMin[0];
        it.dmgMax = t.dmgMax[0];
        // Armor subclass 6 is a shield. Weapon subclass 6 is a polearm. Only weapons fold into 2H.
        if (t.itemClass == Player.ITEM_CLASS_WEAPON && MainhandWeaponStats.isTwoHandSubclass(t.subClass)) {
            it.inventoryType = SpellEngine.INVTYPE_2HWEAPON;
        }
    }

    /**
     * Copy inventoryType / delay / dmg from {@link ItemTemplate} onto the equipped {@link Item}
     * whenever the template has a weapon line. Fixes delay-only fills that left inventoryType as
     * 1H (SoR combat log used the 1H formula while the client buff used Item.dbc 2H).
     */
    private void healEquippedWeaponLine(Player p, int slot) {
        Item it = p.itemAt(0, slot);
        if (it == null) {
            return;
        }
        ItemTemplate t = templates.get(it.entry);
        if (t == null || t.delay <= 0) {
            return;
        }
        applyWeaponProto(it, t);
    }

    /** Player::_ApplyItemMods skips a broken item. */
    private ItemTemplate equippedTemplate(Player p, int slot) {
        Item it = p.durability.usable(slot);
        return it == null ? null : templates.get(it.entry);
    }
}
