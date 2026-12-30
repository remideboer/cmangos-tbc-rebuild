package org.tbc.world.companion;

import org.tbc.common.WowBuffer;
import org.tbc.world.companion.role.AbilityTag;
import org.tbc.world.companion.role.CompanionAbilityTags;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.NpcCastCheck;
import org.tbc.world.world.World;

import java.util.EnumSet;
import java.util.Set;

/**
 * A spell its player clicked on the bar of a companion: cast at once, or as soon as the companion can.
 *
 * <p>Changes when: an order has to be refused, delayed or carried out in another way.
 * <p>Works with: {@code PetHandler} (passes on the click), {@link CompanionBehavior} (carries it out when it can),
 * {@link CompanionAbilityTags} (whether a friend or an enemy is the target), {@link CompanionForms} and
 * {@link CompanionTools} (orders with rules of their own).
 */
public final class CompanionOrders {
    private static final Set<AbilityTag> HOSTILE = EnumSet.of(AbilityTag.SCHOOL_DAMAGE, AbilityTag.WEAPON_DAMAGE,
            AbilityTag.PERIODIC_DAMAGE, AbilityTag.TAUNT);

    private static final Set<Integer> TAKES = Set.of(SpellEngine.EFFECT_POWER_DRAIN, SpellEngine.EFFECT_HEALTH_LEECH,
            SpellEngine.EFFECT_POWER_BURN);
    private static final int SPELL_FAILED_SILENCED = 0x63;
    private static final int SPELL_FAILED_TARGETS_DEAD = 0x68;

    private CompanionOrders() {}

    /** {@code target} is what the player has selected, 0 for nothing. A spell that cannot be cast now is refused. */
    public static void give(World world, Player owner, int spell, long target) {
        Companion companion = owner.companion;
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        Creature body = companion.worldBody();
        if (sp == null || body == null) {
            return;
        }
        if (CompanionForms.click(world, companion, body, spell)) {
            return;
        }
        Unit unit = receiver(world, owner, body, sp, target);
        int refusal = refusal(world, owner, sp, unit);
        if (refusal != 0) {
            WowBuffer b = new WowBuffer(5);
            b.putU32(spell);
            b.putU8(refusal);
            owner.session.send(Opcodes.SMSG_PET_CAST_FAILED, b.array());
            return;
        }
        CompanionForms.leaveFor(world, companion, body, spell);
        companion.requestSpell(spell, unit.guid);
        if (!friend(owner, unit)) {
            owner.pet.retreating = false;
            owner.pet.victim = unit.guid;
        }
    }

    /**
     * An enemy for a harmful spell. A helpful one goes to the selected friend, and to the player when an enemy or
     * nothing is selected.
     */
    private static Unit receiver(World world, Player owner, Creature body, SpellEngine.SpellInfo sp, long target) {
        AuraTargets targets = world.spells.rules.auraTargets;
        if (harms(world, sp)) {
            long foe = target != 0 ? target : owner.pet.victim != 0 ? owner.pet.victim : owner.foeGuid();
            return CompanionBehavior.resolveCastUnit(world, owner, body, foe);
        }
        boolean aroundItself = sp.maxRange() <= 0f && world.spells.rules.area.covers(sp.id());
        if (targets.onlyCaster(sp.id()) || CompanionTools.needsNobody(world, sp) || aroundItself) {
            return body;
        }
        Unit chosen = CompanionBehavior.resolveCastUnit(world, owner, body, target);
        if (chosen != null && (friend(owner, chosen) || !helps(world, sp))) {
            return chosen;
        }
        return owner;
    }

    /** The state changed since the order, or the friend is out of range. */
    static boolean refused(World world, Player owner, int spell, Unit unit) {
        SpellEngine.SpellInfo sp = world.spells.info(spell);
        Creature body = owner.companion.worldBody();
        return refusal(world, owner, sp, unit) != 0 || unit != body && body.distance2d(unit) > sp.maxRange();
    }

    private static int refusal(World world, Player owner, SpellEngine.SpellInfo sp, Unit unit) {
        if (unit == null || harms(world, sp) && friend(owner, unit)) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        if (!unit.alive()) {
            return SPELL_FAILED_TARGETS_DEAD;
        }
        Player snap = owner.companion.snapshot();
        if (!snap.cooldowns.isSpellReady(sp.id(), world.spells.categories.category(sp.id()), world.nowMs())) {
            return SpellEngine.SPELL_FAILED_NOT_READY;
        }
        if (NpcCastCheck.prevented(world, owner.companion.worldBody(), sp.id())) {
            return SPELL_FAILED_SILENCED;
        }
        if (harms(world, sp) && world.spells.missingReagent(snap, sp.id()) != 0) {
            return SpellEngine.SPELL_FAILED_REAGENTS;
        }
        int tool = CompanionTools.refusal(world, snap, sp);
        if (tool != 0) {
            return tool;
        }
        Creature body = owner.companion.worldBody();
        int form = CompanionForms.refusal(world, snap, body, sp.id());
        if (form != 0) {
            return form;
        }
        int state = harms(world, sp) ? world.spells.rules.stateError(world.spells, body, snap, unit, sp) : 0;
        if (state == 0) {
            state = DummySpells.companionError(world.spells, body, world.mapOf(body), unit, sp);
        }
        if (state != 0) {
            return state;
        }
        return SpellPowerCost.hasPower(snap, sp) ? 0 : SpellEngine.SPELL_FAILED_NO_POWER;
    }

    private static boolean harms(World world, SpellEngine.SpellInfo sp) {
        return world.spells.rules.auraTargets.harmful(sp.id()) || TAKES.contains(sp.effect())
                || CompanionAbilityTags.tags(sp).stream().anyMatch(HOSTILE::contains);
    }

    private static boolean helps(World world, SpellEngine.SpellInfo sp) {
        return world.spells.rules.auraTargets.forFriend(sp.id())
                || CompanionAbilityTags.classify(sp, world.spells.extraEffectsOf(sp.id()), 0)
                        != CompanionAbilityTags.SpellClass.OTHER;
    }

    /** The player, a companion of the player, or a member of the group with its companions. */
    static boolean friend(Player owner, Unit unit) {
        if (unit == null) {
            return false;
        }
        if (unit instanceof Player member) {
            return member == owner || owner.group != null && owner.group.members.contains(member);
        }
        return CompanionService.companionByPetGuid(owner, unit.guid) != null
                || owner.group != null && owner.group.members.stream()
                        .anyMatch(m -> CompanionService.companionByPetGuid(m, unit.guid) != null);
    }
}
