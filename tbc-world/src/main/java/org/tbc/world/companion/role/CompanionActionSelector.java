package org.tbc.world.companion.role;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.companion.Companion;
import org.tbc.world.companion.CompanionBuffPolicy;
import org.tbc.world.companion.CompanionChannel;
import org.tbc.world.companion.CompanionForms;
import org.tbc.world.companion.CompanionHealPolicy;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.DummySpells;
import org.tbc.world.spell.Judgement;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellPowerCost;
import org.tbc.world.world.NpcCastCheck;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * The next spell of a companion that acts by itself: gathers what is on its bar and around it, and lets the strategy
 * of its role choose.
 *
 * <p>Changes when: a choice needs to know something else about the situation. The choice itself is in
 * {@link RoleStrategies}.
 * <p>Works with: {@code CompanionSpellChoice} (asks it), {@link CompanionCombatContext} (the situation it hands over),
 * {@link RoleStrategies} (choose), {@link CompanionBuffPolicy} (a buff when there is nothing better),
 * {@link DummySpells} (spells whose effect is hidden in a script).
 */
public final class CompanionActionSelector {
    private static final Set<AbilityTag> HEALS = Set.of(AbilityTag.HEAL, AbilityTag.HOT);

    private CompanionActionSelector() {}

    public static Optional<CompanionAction> decideHeal(World world, Player owner, Creature body) {
        CompanionCombatContext ctx = context(world, owner, body, null);
        if (ctx == null) {
            return Optional.empty();
        }
        Optional<CompanionAction> heal = heal(ctx);
        HealRestraint restraint = owner.companion.restraint;
        if (restraint == HealRestraint.NONE || heal.filter(a -> allows(restraint, ctx, a)).isPresent()) {
            return heal;
        }
        ctx.enabledSpells().removeIf(bs -> !HealRestraint.quick(bs.spell(), world.spells.rules.area.covers(bs.spellId())));
        return heal(ctx).filter(a -> allows(restraint, ctx, a));
    }

    private static Optional<CompanionAction> heal(CompanionCombatContext ctx) {
        Optional<CompanionAction> roleHeal = RoleStrategies.forRole(ctx.role()).decideHeal(ctx);
        return roleHeal.isPresent() ? roleHeal : RoleStrategies.emergencyHeal(ctx);
    }

    private static boolean allows(HealRestraint restraint, CompanionCombatContext ctx, CompanionAction heal) {
        Unit friend = heal.targetGuid() == ctx.body().guid ? ctx.body() : friend(ctx, heal.targetGuid());
        return friend != null && restraint.allows(heal.spell(), ctx.world().spells.rules.area.covers(heal.spellId()), friend, ctx.body());
    }

    private static Unit friend(CompanionCombatContext ctx, long guid) {
        Player player = ctx.world().maps.playerByGuid(guid);
        return player != null ? player : ctx.world().mapOf(ctx.body()).creatures.get(guid);
    }

    /** A spell with autocast on that makes enemies care less about its caster, such as Fade; ready, and not running yet. */
    public static Optional<SpellInfo> fade(World world, Player owner) {
        Creature body = owner.companion.worldBody();
        return enabledSpells(world, owner, null).stream().map(CompanionCombatContext.BarSpell::spell)
                .filter(sp -> sp.aura() == AuraEngine.SPELL_AURA_MOD_TOTAL_THREAT && sp.minDmg() + sp.maxDmg() < 0
                        && !world.spells.rules.auraTargets.harmful(sp.id()) && !body.hasAura(sp.id())).findFirst();
    }

    /** A taunt for one enemy, or Righteous Defense, with autocast on and ready. */
    public static Optional<SpellInfo> taunt(World world, Player owner) {
        return enabledSpells(world, owner, null).stream().map(CompanionCombatContext.BarSpell::spell)
                .filter(sp -> DummySpells.drawsAttackers(sp.id()) || onlyTaunts(world, sp)).findFirst();
    }

    /** Taunt and Growl, but not Mocking Blow, which also hits, nor a shout at everyone around. */
    public static boolean onlyTaunts(World world, SpellInfo sp) {
        Set<AbilityTag> tags = tagsOf(world, sp.id(), sp);
        return tags.contains(AbilityTag.TAUNT) && !tags.contains(AbilityTag.WEAPON_DAMAGE)
                && !world.spells.rules.area.covers(sp.id());
    }

    /** One missing beneficial buff, or empty when none is worth casting. */
    public static Optional<CompanionBuffPolicy.Choice> decideBuff(World world, Player owner, Creature body) {
        CompanionCombatContext ctx = context(world, owner, body, null);
        if (ctx == null || world.surfaces() == null) {
            return Optional.empty();
        }
        List<SpellInfo> spells = new ArrayList<>();
        for (CompanionCombatContext.BarSpell bs : ctx.enabledSpells()) {
            // Effects 2-3 and CategoryRecoveryTime: Gift of the Naaru / Renew / racials are not buffs.
            // A lasting curse or Vampiric Embrace looks like a buff, but is meant for the enemy.
            if (!world.spells.rules.auraTargets.harmful(bs.spellId())
                    && CompanionAbilityTags.isBuff(bs.spell(), world.spells.catalog.extraEffectsOf(bs.spellId()),
                    world.spells.categories.categoryRecoveryMs(bs.spellId()))) {
                spells.add(bs.spell());
            }
        }
        CompanionBuffPolicy.Choice choice = CompanionBuffPolicy.decide(
                body, owner, owner.companion.snapshot(), ctx.inCombat(), ctx.nearbyHostiles(), spells,
                (from, to) -> world.surfaces().lineOfSight().clear(from, to),
                (target, sp) -> world.spells.rules.stacking.improves(world.spells, body, target, sp));
        return Optional.ofNullable(choice);
    }

    /** A totem, a trap or a weapon enchant that the companion should renew now. */
    public static Optional<SpellInfo> decideTool(World world, Player owner, Creature body) {
        CompanionCombatContext ctx = context(world, owner, body, null);
        return ctx == null ? Optional.empty() : ToolUpkeep.decide(ctx);
    }

    public static Optional<CompanionAction> decideDamage(World world, Player owner, Creature body,
                                                          Creature prey) {
        return decideDamage(world, owner, body, prey, sp -> true);
    }

    /** @param usable whether the companion can use the spell from where it stands */
    public static Optional<CompanionAction> decideDamage(World world, Player owner, Creature body, Creature prey,
                                                          Predicate<SpellInfo> usable) {
        CompanionCombatContext ctx = context(world, owner, body, prey);
        if (ctx == null) {
            return Optional.empty();
        }
        ctx.enabledSpells().removeIf(bs -> !usable.test(bs.spell()));
        return RoleStrategies.forRole(ctx.role()).decideDamage(DotUpkeep.withoutRunning(ctx));
    }

    static CompanionCombatContext context(World world, Player owner, Creature body, Creature prey) {
        if (world == null || owner == null || owner.companion == null || owner.pet == null || body == null) {
            return null;
        }
        Companion companion = owner.companion;
        CompanionRole role = companion.role();
        RoleProfile profile = RoleProfileLoader.profile(role);
        Player snap = companion.snapshot();
        int mana = snap != null ? snap.getInt(UpdateFields.UNIT_FIELD_POWER1) : 0;
        boolean inCombat = body.inCombat || owner.inCombat
                || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_IN_COMBAT) != 0;
        GameMap map = world.map(body.mapId, owner.instanceId);
        int hostiles = CompanionHealPolicy.countNearbyHostiles(body, owner,
                map.nearbyCreatures(body, CompanionHealPolicy.HOSTILE_SCAN_YARDS));
        List<Player> mates = owner.group != null ? owner.group.members : List.of();
        List<CompanionCombatContext.BarSpell> enabled = enabledSpells(world, owner, prey);
        return new CompanionCombatContext(world, owner, body, prey, role, profile, mana, inCombat,
                hostiles, mates, enabled, companion.requestedSpellId(), companion.requestedSpellTarget());
    }

    private static List<CompanionCombatContext.BarSpell> enabledSpells(World world, Player owner, Creature prey) {
        List<CompanionCombatContext.BarSpell> out = new ArrayList<>();
        Player snap = owner.companion.snapshot();
        long nowMs = world.nowMs();
        int ordered = prey != null && owner.companion.requestedSpellTarget() == prey.guid
                ? owner.companion.requestedSpellId() : 0;
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int packed = owner.pet.actionBar[i];
            int act = (packed >>> 24) & 0xFF;
            int spellId = packed & 0xFFFFFF;
            if (spellId == 0 || act != PetHandler.ACT_ENABLED && spellId != ordered || !owner.pet.spells.contains(spellId)) {
                continue;
            }
            // Auto Shot 75 is the hunter ranged swing, not a pet-bar nuke.
            if (AutoShot.isAutoShot(spellId)) {
                continue;
            }
            SpellInfo sp = world.spells.catalog.info(spellId);
            if (sp == null) {
                continue;
            }
            if (world.spells.rules.shieldStops(snap, sp)
                    || !CompanionForms.fits(world, snap, owner.companion.worldBody(), spellId)) {
                continue;
            }
            if (!SpellPowerCost.hasPower(snap, sp)) {
                if (sp.powerType() == 0 && owner.companion != null) {
                    owner.companion.manaShortAtMs = nowMs; // cannot pay a mana cost: CompanionCallouts
                }
                continue;
            }
            // Spell::CheckCast SPELL_FAILED_NOT_READY: RecoveryTime + category of the represented character, the same
            // SpellCooldowns map SpellEngine.cast checks for players. GCD stays Companion.castCooldownMs.
            int category = world.spells.categories.category(spellId);
            if (snap != null && !snap.cooldowns.isSpellReady(spellId, category, nowMs)) {
                continue;
            }
            // Silenced, pacified or locked out of the school.
            if (NpcCastCheck.prevented(world, owner.companion.worldBody(), spellId)) {
                continue;
            }
            out.add(new CompanionCombatContext.BarSpell(spellId, sp, tagsOf(world, spellId, sp)));
        }
        return out;
    }

    private static Set<AbilityTag> tagsOf(World world, int spellId, SpellInfo sp) {
        // Hellfire burns the one who casts it: only what is meant for an enemy counts beyond the first effect.
        boolean meantForEnemy = !world.spells.rules.auraTargets.known(spellId)
                || world.spells.rules.auraTargets.harmful(spellId);
        Set<AbilityTag> tags = CompanionAbilityTags.tags(sp,
                meantForEnemy ? world.spells.catalog.extraEffectsOf(spellId) : null);
        if (meantForEnemy && world.spells.rules.channeled(spellId)) {
            // Mind Flay takes the time of a Mind Blast, so it is no curse to keep up.
            tags.remove(AbilityTag.PERIODIC_DAMAGE);
            if (CompanionChannel.hurts(world, sp)) {
                tags.add(AbilityTag.SCHOOL_DAMAGE);
            }
        }
        if (DummySpells.attacks(spellId)) {
            tags.add(AbilityTag.WEAPON_DAMAGE);
        }
        if (DummySpells.healOf(spellId) != 0) {
            tags.add(AbilityTag.HEAL);
        }
        if (world.spells.rules.onlyOnTheWeak(spellId)) {
            tags.add(AbilityTag.ON_THE_WEAK);
        }
        return tags;
    }

    /** Whether something on the bar hurts an enemy without an order, ready or not. */
    public static boolean attacks(World world, Player owner) {
        Set<AbilityTag> hurts = Set.copyOf(RoleProfileLoader.profile(owner.companion.role()).damagePriority());
        return enabledOnBar(owner).anyMatch(id -> {
            SpellInfo sp = world.spells.catalog.info(id);
            return sp != null && (Judgement.isJudgement(id) || !Collections.disjoint(tagsOf(world, id, sp), hurts));
        });
    }

    /** How far the longest heal on the bar goes, ready or not; 0 without one. */
    public static float healReach(World world, Player owner) {
        CompanionCombatContext ctx = context(world, owner, owner.companion.worldBody(), null);
        return (float) enabledOnBar(owner).mapToObj(id -> new CompanionCombatContext.BarSpell(id, world.spells.catalog.info(id)))
                .filter(bs -> bs.spell() != null && !Collections.disjoint(tagsOf(world, bs.spellId(), bs.spell()), HEALS))
                .mapToDouble(bs -> HealChoice.reach(ctx, bs)).max().orElse(0);
    }

    /** Who needs a heal that this healer can pay for, but stands out of its sight or its range. */
    public static Optional<Unit> friendOutOfReach(World world, Player owner, Creature body, float within) {
        CompanionCombatContext ctx = context(world, owner, body, null);
        return ctx == null || RoleStrategies.bestHeal(ctx).isPresent() ? Optional.empty()
                : RoleStrategies.woundedFarAway(ctx, within);
    }

    private static IntStream enabledOnBar(Player owner) {
        return IntStream.range(PetHandlerBar.SPELL_SLOT_START, PetHandlerBar.SPELL_SLOT_END)
                .map(i -> owner.pet.actionBar[i]).filter(packed -> (packed >>> 24 & 0xFF) == PetHandler.ACT_ENABLED)
                .map(packed -> packed & 0xFFFFFF).filter(id -> id != 0 && owner.pet.spells.contains(id));
    }
}
