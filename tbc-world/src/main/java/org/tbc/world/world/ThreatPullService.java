package org.tbc.world.world;

import org.tbc.world.combat.Combat;
import org.tbc.world.combat.Helpless;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.companion.CompanionRetreat;
import org.tbc.world.companion.CompanionSwing;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.combat.Relations;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

/**
 * What damage does besides hurting: the creature hates the attacker, belongs to whoever hit it first, may turn, and
 * the companions of the attacker join in (CMaNGOS Unit::AttackedBy).
 *
 * <p>Changes when: it changes how a hit draws a creature, or when companions help.
 * <p>Works with: {@link org.tbc.world.combat.MeleeReach} (whether a blow can reach), {@link EngageService} (starts the fight),
 * {@code CompanionSwing} and {@link CompanionBlows} (the swing of a companion), {@link Relations} (friend or
 * enemy).
 */
public final class ThreatPullService {
    private ThreatPullService() {}

    /** Lets swings and spells of this world raise threat by the rules of its spells. */
    static void wire(World world) {
        world.combat.threat = world.spells.rules.damageThreat;
        world.spells.rules.healThreat.assist = (healer, healed, threat) ->
                HealAssist.assist(world, healer, healed, threat);
        world.spells.rules.damageThreat.hate = (dealer, target, threat, fights) ->
                hate(world, dealer, target, threat, fights);
        world.spells.rules.traps.ofCompanion = (map, owner, prey, sp, at) ->
                CreatureCasts.area(world, map, owner, prey, sp, at);
    }

    private static void hate(World world, Unit dealer, Creature c, float threat, boolean fights) {
        if (threat <= 0f || !c.alive() || c.evading || !fights && !c.inCombat) {
            return;
        }
        if (fights && dealer instanceof Player p) {
            attacked(world, p, c, threat, 0);
            return;
        }
        Player owner = dealer instanceof Creature body
                ? world.maps.playerByGuid(body.masterGuid()) : null;
        c.threatManager.add(dealer, threat, owner);
        c.threat += threat;
        if (fights) {
            pullOrRetarget(world, dealer, c, owner);
        } else {
            c.victim = c.threatManager.nextVictim(c, dealer);
        }
    }

    /** ATTACK_DISPLAY_DELAY: the two weapons do not strike in the same moment. */
    private static final int BETWEEN_HANDS_MS = 200;

    /**
     * Companion pet assist swing — gated by range/facing/timer; threat on the companion body
     * (CMaNGOS pet threat), not credited to the owner unless the owner also hit.
     */
    public static void companionAssistMelee(World world, Player owner, Creature body, Creature prey) {
        if (owner == null || body == null || prey == null || !prey.alive() || !body.alive()) {
            return;
        }
        boolean main = body.meleeCooldownMs <= 0;
        boolean off = body.offhandCooldownMs <= 0 && dualWields(body.representedCharacter);
        if (!main && !off || Helpless.cannotStrike(body)) {
            return;
        }
        if (!MeleeReach.canReachWithMeleeAttack(body, prey) || !MeleeReach.hasMeleeFacing(body, prey)) {
            body.meleeCooldownMs = Math.max(body.meleeCooldownMs, Combat.SWING_ERROR_RETRY_MS);
            body.offhandCooldownMs = Math.max(body.offhandCooldownMs, Combat.SWING_ERROR_RETRY_MS);
            return;
        }
        if (main) {
            body.meleeCooldownMs = swingMs(body, Unit.BASE_ATTACK);
            body.offhandCooldownMs = Math.max(body.offhandCooldownMs, BETWEEN_HANDS_MS);
            assistSwing(world, owner, body, prey, false);
        } else {
            body.offhandCooldownMs = swingMs(body, Unit.OFF_ATTACK);
            assistSwing(world, owner, body, prey, true);
        }
        CompanionBlows.extraAttacks(body, prey, () -> assistSwing(world, owner, body, prey, false));
    }

    private static int swingMs(Creature body, int hand) {
        int swing = body.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME + hand);
        return swing > 0 ? swing : 2000;
    }

    /** A druid in a form strikes with its claws only. */
    private static boolean dualWields(Player character) {
        return character != null && character.hasOffhandWeapon() && !character.attackTimes.claws();
    }

    private static void assistSwing(World world, Player owner, Creature body, Creature prey, boolean offhand) {
        GameMap hitMap = world.map(owner.mapId, owner.instanceId);
        boolean wasAlive = prey.alive();
        MeleeTable.Result r = world.combat.swing(body, prey, world.nowMs(),
                new CreatureCasts(world, hitMap), offhand);
        if (r.damage() > 0) {
            prey.threatManager.ensurePetOwner(owner, body);
        }
        if (r.damage() > 0 || (prey.alive() && !prey.evading && r.outcome() != MeleeTable.Outcome.EVADE)) {
            pullOrRetarget(world, body, prey, owner);
        }
        if (r.damage() > 0) {
            org.tbc.world.companion.CompanionSwing.awardAssistMeleeRage(world, owner, body, r.damage(),
                    r.outcome() == MeleeTable.Outcome.CRIT, offhand);
        }
        Player character = body.representedCharacter;
        int spell = character == null || offhand ? 0 : character.nextSwing.peekNextMeleeSpellId();
        org.tbc.world.companion.CompanionSwing.emitAssistSwingCleU(world, owner, body, prey, r, hitMap,
                    offhand);
        if (wasAlive && !prey.alive()) {
            org.tbc.world.companion.CompanionRetreat.leaveCombat(world, owner, body, prey.guid);
            world.onCreatureKilled(owner, prey);
        } else if (wasAlive) {
            CompanionBlows.swung(world, hitMap, owner, body, prey, r, spell, offhand);
        }
    }

    /**
     * Hostile damage from a companion body or player: tag loot to the owner, threat to the dealer,
     * and AttackStart the current highest-threat living unit.
     */
    public static void pullOrRetarget(World world, Unit attacker, Creature prey, Player tapper) {
        if (attacker == null || prey == null || !prey.alive() || prey.evading) {
            return;
        }
        if (prey.taggedBy == 0 && tapper != null) {
            prey.taggedBy = tapper.guid;
        }
        if (!prey.inCombat) {
            if (attacker instanceof Player p) {
                world.engage(prey, p);
            } else if (attacker instanceof Creature body) {
                world.engage(prey, body);
            }
            if (tapper != null && tapper.alive() && tapper != attacker) {
                world.combat.setInCombatWith(tapper, prey);
            }
            prey.lastHitMs = world.nowMs();
            prey.lastRefreshX = prey.x;
            prey.lastRefreshY = prey.y;
            return;
        }
        long top = prey.threatManager.nextVictim(prey, attacker);
        if (top != 0) {
            prey.victim = top;
            prey.setGuid(UpdateFields.UNIT_FIELD_TARGET, top);
        }
        if (tapper != null && tapper.alive()) {
            world.combat.setInCombatWith(tapper, prey);
        }
        prey.lastHitMs = world.nowMs();
        prey.lastRefreshX = prey.x;
        prey.lastRefreshY = prey.y;
    }

    /**
     * Unit::AttackedBy + HandleDamageDealt threat after a hostile spell lands.
     * Misses (no HP lost while still alive) do not pull; a killing blow still tags via spell kill path.
     */
    public static void onCreatureAttackedBySpell(World world, Player p, Creature c, int damage, int spellId) {
        if (p == null || c == null || !c.alive() || damage <= 0) {
            return;
        }
        SpellInfo sp = world.spells.catalog.info(spellId);
        attacked(world, p, c, world.combat.threat.of(p, damage, spellId, sp == null ? 1 : sp.school()), spellId);
    }

    /**
     * Unit::CasterHitTargetWithSpell: a hostile spell without direct damage (a root, a curse, a miss) starts the fight
     * too, without threat of its own.
     */
    public static void onHostileSpell(World world, Player p, Creature c, int spellId) {
        SpellInfo sp = world.spells.catalog.info(spellId);
        boolean landed = c.hasAura(spellId) || sp != null && sp.effect() == SpellEngine.EFFECT_PICKPOCKET;
        if (!c.alive() || c.evading || !Relations.canAttackNow(p, c, world.factions)
                || !world.spells.rules.startsFight(spellId, landed)) {
            return;
        }
        c.threatManager.add(p, 0f);
        if (c.inCombat) {
            world.combat.setInCombatWith(p, c);
        } else {
            EngageService.spellStarts(world, c, p);
        }
    }

    private static void attacked(World world, Player p, Creature c, float threat, int spellId) {
        c.threatManager.add(p, threat);
        c.threat += threat;
        if (c.taggedBy == 0) {
            c.taggedBy = p.guid;
        }
        if (!c.inCombat && !c.evading) {
            EngageService.abilityStarts(world, c, p, spellId);
            return;
        }
        world.combat.setInCombatWith(p, c);
        c.victim = c.threatManager.nextVictim(c, p);
        c.lastHitMs = world.nowMs();
        c.lastRefreshX = c.x;
        c.lastRefreshY = c.y;
    }
}
