package org.tbc.world.spell.effects;

import org.tbc.world.entity.Guid;
import org.tbc.world.spell.SpellCreateItem;
import org.tbc.world.spell.SpellEngine;

import java.util.function.BiConsumer;

import static org.tbc.world.spell.SpellEngine.EFFECT_CREATE_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_DURABILITY_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_DURABILITY_DAMAGE_PCT;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_HELD_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_CHANGE_ITEM;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.WeaponEnchants;

/**
 * Effects that act on an item: making it, turning it into another one, enchanting it, wearing it down.
 *
 * <p>Changes when: a spell effect treats an item in another way. What opens and shows loot is in {@link LootEffects}.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link SpellCreateItem} (puts a made item in the
 * bags), {@link WeaponEnchants} (how long an enchant stays, and what the client sees of it).
 */
public final class ItemEffects {

    private ItemEffects() {
    }

    /** Spell::m_CastItem / item target of a player caster; null for creature casters. */
    private static Item itemTarget(Unit caster) {
        return caster instanceof Player p ? p.spellItemTarget() : null;
    }

    static void register(EffectTable t) {
        t.register(EFFECT_CREATE_ITEM, (e, caster, target, sp, now) -> {
            int count = Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2);
            var send = e.effectPackets();
            // Guid from nextItemGuid / StoreNewItem — never items.size()+1 (overwrites prior crafts).
            Item created = createItem(e, target, sp.misc(), count, 0L, send);
            if (created != null && caster instanceof Player crafter) {
                crafter.skills.updateCraftSkill(sp.id(), e.skillLineAbilities(), e.craftSkillRoll());
            }
            return 0;
        });
        t.register(EFFECT_SUMMON_CHANGE_ITEM, (e, caster, target, sp, now) -> {
            summonChangeItem(caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_ENCHANT_HELD_ITEM, (e, caster, target, sp, now) -> {
            enchantHeldItem(target, sp.misc());
            WeaponEnchants.held(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_ENCHANT_ITEM, (e, caster, target, sp, now) -> {
            Item item = itemTarget(caster);
            enchantItem(caster, item, sp.misc());
            if (item != null) {
                ((Player) caster).skills.updateCraftSkill(sp.id(), e.skillLineAbilities(), e.craftSkillRoll());
                WeaponEnchants.lasting(caster, item, e.effectPackets());
            }
            return 0;
        });
        t.register(EFFECT_ENCHANT_ITEM_TEMPORARY, (e, caster, target, sp, now) -> {
            enchantItemTemporary(caster, itemTarget(caster), sp.misc());
            WeaponEnchants.started(caster, itemTarget(caster), sp, now, e.effectPackets());
            return 0;
        });
        t.register(EFFECT_DURABILITY_DAMAGE, (e, caster, target, sp, now) -> {
            durabilityDamage(target, sp.misc(), Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
        t.register(EFFECT_DURABILITY_DAMAGE_PCT, (e, caster, target, sp, now) -> {
            durabilityDamagePct(target, sp.misc(), Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
    }

    /**
     * Effect 111 — SPELL_EFFECT_DURABILITY_DAMAGE. CMaNGOS DurabilityPointsLoss on
     * player slot (misc). Melt Weapon 21388 is mainhand.
     */
    public static void durabilityDamage(Unit target, int slot, int points) {
        if (!(target instanceof Player p) || points <= 0) {
            return;
        }
        if (slot < 0) {
            p.durability.durabilityPointsLossAll(points, slot < -1);
            return;
        }
        if (slot >= Player.INVENTORY_SLOT_BAG_END) {
            return;
        }
        Item item = p.itemAt(0, slot);
        if (item != null) {
            p.durability.durabilityPointsLoss(item, points);
        }
    }

    /**
     * Effect 115 — SPELL_EFFECT_DURABILITY_DAMAGE_PCT. CMaNGOS DurabilityLoss percent of max.
     * Corrupt Weapon 23436 is ranged slot 17 at 100%.
     */
    public static void durabilityDamagePct(Unit target, int slot, int pct) {
        if (!(target instanceof Player p) || pct <= 0) {
            return;
        }
        if (slot < 0 || slot >= Player.INVENTORY_SLOT_BAG_END) {
            return;
        }
        Item item = p.itemAt(0, slot);
        if (item != null) {
            p.durability.durabilityLoss(item, pct / 100.0);
        }
    }

    /**
     * Effect 92 — SPELL_EFFECT_ENCHANT_HELD_ITEM. CMaNGOS player target mainhand TEMP_ENCHANTMENT_SLOT.
     * Flametongue Totem Effect 8230 misc 124. Different existing temp enchant is a no-op.
     */
    public static void enchantHeldItem(Unit target, int enchantId) {
        Player p = target == null ? null : target.holder();
        Item item = p == null || enchantId == 0 ? null : p.itemAt(0, Player.EQUIPMENT_SLOT_MAINHAND);
        if (item == null) {
            return;
        }
        if (item.tempEnchant != 0 && item.tempEnchant != enchantId) {
            return;
        }
        item.tempEnchant = enchantId;
    }

    /**
     * Effect 53 — SPELL_EFFECT_ENCHANT_ITEM. CMaNGOS PERM_ENCHANTMENT_SLOT on itemTarget.
     * Sharpen Blade 2605 misc enchant 1.
     */
    public static void enchantItem(Unit caster, Item item, int enchantId) {
        if (!(caster instanceof Player)) {
            return;
        }
        if (item == null) {
            return;
        }
        if (enchantId == 0) {
            return;
        }
        item.enchant = enchantId;
    }

    /**
     * Effect 54 — SPELL_EFFECT_ENCHANT_ITEM_TEMPORARY. CMaNGOS TEMP_ENCHANTMENT_SLOT on itemTarget.
     * Deadly Poison 2823 misc enchant 7. Replaces an existing temp enchant.
     */
    public static void enchantItemTemporary(Unit caster, Item item, int enchantId) {
        if (!(caster instanceof Player)) {
            return;
        }
        if (item == null) {
            return;
        }
        if (enchantId == 0) {
            return;
        }
        item.tempEnchant = enchantId;
    }

    /**
     * Effect 34 — SPELL_EFFECT_SUMMON_CHANGE_ITEM. CMaNGOS ConvertItem on the cast item.
     * Summon Thunderstrike 21180 EffectItemType 17223.
     */
    public static void summonChangeItem(Unit caster, Item oldItem, int newItemId) {
        if (!(caster instanceof Player) || oldItem == null || newItemId <= 0) {
            return;
        }
        oldItem.entry = newItemId;
    }

    /** Effect 24 — add item id × count from damage; bag CREATE/INV + ITEM_PUSH. */
    public static Item createItem(SpellEngine e, Unit target, int itemId, int count, long itemGuid) {
        return createItem(e, target, itemId, count, itemGuid, null);
    }
    public static Item createItem(SpellEngine e, Unit target, int itemId, int count, long itemGuid, BiConsumer<Integer, byte[]> send) {
        return SpellCreateItem.create(target, itemId, count, itemGuid, send,
                e.objectMgr(), e.wiring().nextItemGuid());
    }
}
