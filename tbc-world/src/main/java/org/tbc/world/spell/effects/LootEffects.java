package org.tbc.world.spell.effects;

import org.tbc.world.content.Content;
import org.tbc.world.entity.Corpse;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.BattlegroundMaps;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Locks;
import org.tbc.world.spell.Skinning;
import org.tbc.world.spell.SpellEngine;

import static org.tbc.world.spell.SpellEngine.EFFECT_DISENCHANT;
import static org.tbc.world.spell.SpellEngine.EFFECT_OPEN_LOCK;
import static org.tbc.world.spell.SpellEngine.EFFECT_OPEN_LOCK_ITEM;
import static org.tbc.world.spell.SpellEngine.EFFECT_PICKPOCKET;
import static org.tbc.world.spell.SpellEngine.EFFECT_PROSPECTING;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKINNING;
import static org.tbc.world.spell.SpellEngine.EFFECT_SKIN_PLAYER_CORPSE;

/**
 * Effects that open something and show what is in it: a lock, ore, an item to disenchant, a pocket, a hide or the
 * corpse of a player.
 *
 * <p>Changes when: a spell effect opens loot in another way. What is inside belongs to the {@code loot} package.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link Locks} (the skill for a lock),
 * {@link Skinning} (who may skin, and the skill for it).
 */
public final class LootEffects {

    private LootEffects() {
    }

    /** Spell::m_CastItem / item target of a player caster; null for creature casters. */
    private static Item itemTarget(Unit caster) {
        return caster instanceof Player p ? p.spellItemTarget() : null;
    }

    static void register(EffectTable t) {
        t.register(EFFECT_OPEN_LOCK, (e, caster, target, sp, now) -> {
            openLock(e, caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_OPEN_LOCK_ITEM, (e, caster, target, sp, now) -> {
            openLock(e, caster, itemTarget(caster), sp.misc());
            return 0;
        });
        t.register(EFFECT_PROSPECTING, (e, caster, target, sp, now) -> {
            prospecting(caster, itemTarget(caster));
            return 0;
        });
        t.register(EFFECT_DISENCHANT, (e, caster, target, sp, now) -> {
            disenchant(caster, itemTarget(caster));
            return 0;
        });
        t.register(EFFECT_PICKPOCKET, (e, caster, target, sp, now) -> {
            pickPocket(caster, target);
            return 0;
        });
        t.register(EFFECT_SKINNING, (e, caster, target, sp, now) -> {
            skinning(e, caster, target);
            return 0;
        });
        t.register(EFFECT_SKIN_PLAYER_CORPSE, (e, caster, target, sp, now) -> {
            skinPlayerCorpse(caster, target);
            return 0;
        });
    }

    /**
     * Effect 33 / 59 — SPELL_EFFECT_OPEN_LOCK / OPEN_LOCK_ITEM. CMaNGOS player caster, itemTarget.
     * Opening 3365 / 3366. ITEM_DYNFLAG_UNLOCKED; loot.md clientLootType PICKPOCKETING (2).
     * {@code lockType} is EffectMiscValue (SharedDefines LockType) for gather skill-up.
     */
    public static void openLock(SpellEngine e, Unit caster, Item item, int lockType) {
        if (!(caster instanceof Player p) || item == null) {
            return;
        }
        item.flags |= Content.ITEM_DYNFLAG_UNLOCKED;
        int skillId = Locks.skillForLockType(lockType);
        int pure = skillId == 0 ? 0 : p.skills.skillValue(skillId);
        if (pure > 0) {
            p.skills.updateGatherSkill(skillId, pure, e.rules.locks.required(Locks.lockId(e.objectMgr(), item), lockType),
                    1, e.wiring().gatherSkillRoll());
        }
        p.lootWindows.showOpenLockLoot(item.guid);
    }

    /**
     * Effect 127 — SPELL_EFFECT_PROSPECTING. CMaNGOS player caster, itemTarget ShowContentTo.
     * Prospecting 31252. Item loot clientLootType PICKPOCKETING (2).
     */
    public static void prospecting(Unit caster, Item item) {
        if (!(caster instanceof Player p) || item == null) {
            return;
        }
        p.lootWindows.showProspectingLoot(item.guid);
    }

    /**
     * Effect 99 — SPELL_EFFECT_DISENCHANT. CMaNGOS player caster, itemTarget ShowContentTo.
     * Disenchant 13262. Item loot clientLootType PICKPOCKETING (2).
     */
    public static void disenchant(Unit caster, Item item) {
        if (!(caster instanceof Player p) || item == null) {
            return;
        }
        p.lootWindows.showDisenchantLoot(item.guid);
    }

    /**
     * Effect 71 — SPELL_EFFECT_PICKPOCKET. CMaNGOS player caster, creature target.
     * Pick Pocket 921. loot.md clientLootType PICKPOCKETING (2).
     */
    public static void pickPocket(Unit caster, Unit target) {
        if (!(caster instanceof Player p) || !(target instanceof Creature c)) {
            return;
        }
        p.lootWindows.showPickpocketLoot(c.guid);
    }

    /**
     * Effect 95 — SPELL_EFFECT_SKINNING. CMaNGOS player caster, creature target.
     * Skinning 8613. loot.md clientLootType PICKPOCKETING (2). Clears UNIT_FLAG_SKINNABLE.
     * UpdateGatherSkill once when loot is first opened (skill known).
     */
    public static void skinning(SpellEngine e, Unit caster, Unit target) {
        Skinning.open(e, caster, target, e.objectMgr(), e.wiring().gatherSkillRoll(), e.effectPackets());
    }

    /**
     * Effect 116 — SPELL_EFFECT_SKIN_PLAYER_CORPSE. CMaNGOS player caster, BG victim
     * RemovedInsignia. Remove Insignia 22027. SMSG_PLAYER_SKINNED + CLIENT_LOOT_CORPSE.
     */
    public static void skinPlayerCorpse(Unit caster, Unit target) {
        if (!(caster instanceof Player looter) || !(target instanceof Player victim)) {
            return;
        }
        if (!BattlegroundMaps.isBattlegroundOrArena(victim.mapId)) {
            return;
        }
        boolean repop = false;
        if (victim.deathTimerEndsAtMs > 0) {
            victim.deathTimerEndsAtMs = 0;
            repop = true;
        }
        Corpse bones = victim.corpse;
        if (bones == null) {
            return;
        }
        victim.lootWindows.setLastSkinnedRepop(repop ? 1 : 0);
        bones.corpseType = Corpse.CORPSE_BONES;
        bones.setInt(UpdateFields.CORPSE_FIELD_DYNAMIC_FLAGS, Corpse.CORPSE_DYNFLAG_LOOTABLE);
        looter.lootWindows.showInsigniaLoot(bones.guid);
    }
}
