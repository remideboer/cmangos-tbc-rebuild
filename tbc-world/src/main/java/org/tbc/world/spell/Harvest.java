package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.content.WeaponSkills;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.loot.LootBag;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

import java.util.function.BiConsumer;

/**
 * Pick Pocket, Disenchant, Prospecting and Skinning end in a loot window of their own. {@link Fishing} only has its
 * check here.
 *
 * <p>Changes when: one of these has other conditions, or finds something else.
 * <p>Works with: {@link SpellEngine} and {@link SpellCastBar} (ask it before and during the cast), {@link Unlocking}
 * (opens the window), {@link LootBag} (what is in it), {@link Locks} (the skill that is needed).
 */
public final class Harvest {
    static final int SPELL_FAILED_CANT_BE_DISENCHANTED = 0x0D;
    static final int SPELL_FAILED_CANT_BE_PROSPECTED = 0x0F;
    static final int SPELL_FAILED_TARGET_NO_POCKETS = 0x76;
    static final int SPELL_FAILED_TARGET_UNSKINNABLE = 0x78;
    static final int SPELL_FAILED_NEED_MORE_ITEMS = 0x89;
    /** Prospecting takes five ores of one stack. */
    public static final int ORES = 5;
    private static final int SKILL_ENCHANTING = 333;
    private static final int ITEM_FLAG_IS_PROSPECTABLE = 0x40000;
    private static final int LOOT_ERROR_ALREADY_PICKPOCKETED = 15;
    /** mangosd.conf PickpocketRestockDelay. */
    private static final long RESTOCK_MS = 600_000;

    private Harvest() {}

    /** SMSG_CAST_RESULT: the client also wants to know which item is short, and by how many. */
    static boolean refuse(SpellEngine e, Player p, Unit target, SpellInfo sp, SpellCastTargets targets,
                          int castCount, BiConsumer<Integer, byte[]> send, boolean finishing) {
        int error = castError(e, p, target, sp, targets, finishing);
        if (error == 0) {
            return false;
        }
        WowBuffer b = new WowBuffer(16);
        b.putU32(sp.id());
        b.putU8(error);
        b.putU8(castCount);
        if (error == SPELL_FAILED_NEED_MORE_ITEMS) {
            Item ore = WeaponEnchants.carried(p, targets.itemGuid);
            b.putU32(ore.entry);
            b.putU32(ORES - ore.count);
        }
        if (error == WeaponEnchants.SPELL_FAILED_EQUIPPED_ITEM_CLASS) {
            b.putU32(Player.ITEM_CLASS_WEAPON);
            b.putU32(1 << WeaponSkills.ITEM_SUBCLASS_WEAPON_FISHING_POLE);
        }
        send.accept(Opcodes.SMSG_CAST_RESULT, b.array());
        return true;
    }

    /** Spell::CheckCast: 0, or the reason the client shows. */
    private static int castError(SpellEngine e, Player p, Unit target, SpellInfo sp, SpellCastTargets targets,
                                 boolean finishing) {
        ObjectMgr mgr = e.wiring().objectMgr();
        if (mgr == null) {
            return 0;
        }
        return switch (sp.effect()) {
            case SpellEngine.EFFECT_PICKPOCKET -> !(target instanceof Creature c) ? SpellEngine.SPELL_FAILED_BAD_TARGETS
                    : mgr.loot.pocketsOf.containsKey(c.entry) ? 0 : SPELL_FAILED_TARGET_NO_POCKETS;
            case SpellEngine.EFFECT_DISENCHANT -> disenchantError(p, template(mgr, p, targets));
            case SpellEngine.EFFECT_PROSPECTING -> prospectError(mgr, p, targets);
            case SpellEngine.EFFECT_SKINNING -> !(target instanceof Creature c) ? SpellEngine.SPELL_FAILED_BAD_TARGETS
                    : skinningError(e, p, c, finishing);
            case SpellEngine.EFFECT_TRANS_DOOR -> e.rules.fishing.castError(e, p, sp);
            case SpellEngine.EFFECT_TRIGGER_SPELL_2 -> Rituals.castError(p);
            default -> 0;
        };
    }

    private static int skinningError(SpellEngine e, Player p, Creature c, boolean finishing) {
        if ((c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_SKINNABLE) == 0) {
            return SPELL_FAILED_TARGET_UNSKINNABLE;
        }
        int skill = p.skills.skillTotal(Skinning.skillFor(e.wiring().objectMgr(), c));
        int required = Skinning.required(c, skill);
        if (required > skill) {
            return Locks.SPELL_FAILED_LOW_CASTLEVEL;
        }
        return finishing && skill < Locks.MAX_SKILL && e.rules.locks.resists(skill, required)
                ? Locks.SPELL_FAILED_TRY_AGAIN : 0;
    }

    private static ItemTemplate template(ObjectMgr mgr, Player p, SpellCastTargets targets) {
        Item it = WeaponEnchants.carried(p, targets.itemGuid);
        return it == null ? null : mgr.item(it.entry);
    }

    private static int disenchantError(Player p, ItemTemplate t) {
        if (t == null || t.disenchantId == 0) {
            return SPELL_FAILED_CANT_BE_DISENCHANTED;
        }
        return t.requiredDisenchantSkill > p.skills.skillTotal(SKILL_ENCHANTING) ? Locks.SPELL_FAILED_LOW_CASTLEVEL : 0;
    }

    private static int prospectError(ObjectMgr mgr, Player p, SpellCastTargets targets) {
        ItemTemplate t = template(mgr, p, targets);
        if (t == null || (t.flags & ITEM_FLAG_IS_PROSPECTABLE) == 0 || !mgr.loot.prospected.containsKey(t.entry)) {
            return SPELL_FAILED_CANT_BE_PROSPECTED;
        }
        if (t.requiredSkillRank > p.skills.skillTotal(Content.SKILL_JEWELCRAFTING)) {
            return Locks.SPELL_FAILED_LOW_CASTLEVEL;
        }
        return WeaponEnchants.carried(p, targets.itemGuid).count < ORES ? SPELL_FAILED_NEED_MORE_ITEMS : 0;
    }

    static void finished(World world, GameMap map, Player p, SpellCastTargets targets, SpellInfo sp,
                         BiConsumer<Integer, byte[]> send) {
        if (sp == null) {
            return;
        }
        if (sp.effect() == SpellEngine.EFFECT_PICKPOCKET) {
            Creature c = map.creatures.get(targets.unitGuid);
            if (c != null && c.alive()) {
                send.accept(Opcodes.SMSG_LOOT_RESPONSE, pockets(world, p, c));
            }
            return;
        }
        if (sp.effect() == SpellEngine.EFFECT_SKINNING) {
            Skinning.show(p, map.creatures.get(targets.unitGuid), send);
            return;
        }
        Item it = WeaponEnchants.carried(p, targets.itemGuid);
        if (it == null) {
            return;
        }
        if (sp.effect() == SpellEngine.EFFECT_DISENCHANT) {
            p.skills.updateCraftSkill(sp.id(), world.spells.skillLineAbilities(), world.spells.craftSkillRoll());
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, LootBag.disenchant(world, p, it));
        } else if (sp.effect() == SpellEngine.EFFECT_PROSPECTING) {
            p.skills.updateGatherSkill(Content.SKILL_JEWELCRAFTING, p.skills.skillValue(Content.SKILL_JEWELCRAFTING),
                    world.objectMgr.item(it.entry).requiredSkillRank, 1, world.spells.craftSkillRoll());
            send.accept(Opcodes.SMSG_LOOT_RESPONSE, LootBag.prospect(world, p, it));
        }
    }

    /** Emptied pockets stay empty for ten minutes; the client then says that they were already picked. */
    private static byte[] pockets(World world, Player p, Creature c) {
        if (c.pocketsEmptyAtMs != 0) {
            if (world.nowMs() < c.pocketsEmptyAtMs + RESTOCK_MS) {
                WowBuffer b = new WowBuffer(10);
                b.putU64(c.guid);
                b.putU8(0);
                b.putU8(LOOT_ERROR_ALREADY_PICKPOCKETED);
                return b.array();
            }
            c.pocketsEmptyAtMs = 0;
            c.pockets = null;
        }
        return LootBag.pickPockets(world, p, c);
    }
}
