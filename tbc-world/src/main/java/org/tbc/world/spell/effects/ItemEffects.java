package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_CREATE_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_DISENCHANT;
import static org.tbc.world.spell.SpellEngine.EFFECT_DURABILITY_DAMAGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_DURABILITY_DAMAGE_PCT;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_HELD_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_ENCHANT_ITEM_TEMPORARY;
import static org.tbc.world.spell.SpellEngine.EFFECT_OPEN_LOCK;
import static org.tbc.world.spell.SpellEngine.EFFECT_OPEN_LOCK_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_PICKPOCKET;
import static org.tbc.world.spell.SpellEngine.EFFECT_PROSPECTING;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKINNING;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKIN_PLAYER_CORPSE;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_CHANGE_ITEM;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.WeaponEnchants;

/** Effects that act on an item target or on a corpse/pocket (lock, enchant, prospect, skin, durability). */
final class ItemEffects {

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
            Item created = e.createItem(target, sp.misc(), count, 0L, send);
            if (created != null && caster instanceof Player crafter) {
                crafter.updateCraftSkill(sp.id(), e.skillLineAbilities(), e.craftSkillRoll());
            }
            return 0;
        });
        t.register(EFFECT_OPEN_LOCK, (e, caster, target, sp, now) -> {
            e.openLock(caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_OPEN_LOCK_ITEM, (e, caster, target, sp, now) -> {
            e.openLock(caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_SUMMON_CHANGE_ITEM, (e, caster, target, sp, now) -> {
            e.summonChangeItem(caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_ENCHANT_HELD_ITEM, (e, caster, target, sp, now) -> {
            e.enchantHeldItem(target, sp.misc());
            WeaponEnchants.held(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_ENCHANT_ITEM, (e, caster, target, sp, now) -> {
            Item item = itemTarget(caster);
            e.enchantItem(caster, item, sp.misc());
            if (item != null) {
                ((Player) caster).updateCraftSkill(sp.id(), e.skillLineAbilities(), e.craftSkillRoll());
                WeaponEnchants.lasting(caster, item, e.effectPackets());
            }
            return 0;
        });
        t.register(EFFECT_ENCHANT_ITEM_TEMPORARY, (e, caster, target, sp, now) -> {
            e.enchantItemTemporary(caster, itemTarget(caster), sp.misc());
            WeaponEnchants.started(caster, itemTarget(caster), sp, now, e.effectPackets());
            return 0;
        });
        t.register(EFFECT_PROSPECTING, (e, caster, target, sp, now) -> {
            e.prospecting(caster, itemTarget(caster));
            return 0;
        });
        t.register(EFFECT_DISENCHANT, (e, caster, target, sp, now) -> {
            e.disenchant(caster, itemTarget(caster));
            return 0;
        });
        t.register(EFFECT_DURABILITY_DAMAGE, (e, caster, target, sp, now) -> {
            e.durabilityDamage(target, sp.misc(), Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
        t.register(EFFECT_DURABILITY_DAMAGE_PCT, (e, caster, target, sp, now) -> {
            e.durabilityDamagePct(target, sp.misc(), Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2));
            return 0;
        });
        t.register(EFFECT_PICKPOCKET, (e, caster, target, sp, now) -> {
            e.pickPocket(caster, target);
            return 0;
        });
        t.register(EFFECT_SKINNING, (e, caster, target, sp, now) -> {
            e.skinning(caster, target);
            return 0;
        });
        t.register(EFFECT_SKIN_PLAYER_CORPSE, (e, caster, target, sp, now) -> {
            e.skinPlayerCorpse(caster, target);
            return 0;
        });
    }
}
