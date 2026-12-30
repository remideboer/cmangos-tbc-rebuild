package org.tbc.world.world;

import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.Helpless;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.SchoolAbsorbs;
import org.tbc.world.spell.Procs;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellMeleeProcs;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * Carries out one swing between players, creatures and pets: rolls it, takes the health, tells the clients, and lets
 * both sides answer (CMaNGOS Unit::AttackerStateUpdate).
 *
 * <p>Changes when: a swing has another effect, or the client has to hear something else about it. The odds are in
 * {@link MeleeTable}.
 * <p>Works with: {@link MeleeTable} (rolls the swing), {@link SchoolAbsorbs} (shields that take damage), {@link Procs}
 * (auras that answer), {@link CreatureCasts} (AI that answers), {@link Broadcaster} (shows it).
 */
public final class MeleeHitService {
    private MeleeHitService() {}

    /**
     * Player auto-attack vs a player (duel). Unit::DealDamage clamps to 1 HP and DuelComplete(DUEL_WON).
     */
    public static void applyPlayerVsPlayer(World world, Player p, Player victim) {
        if (p == null || victim == null || !victim.alive() || Helpless.cannotStrike(p)) {
            return;
        }
        BiConsumer<Integer, byte[]> atkSend = Broadcaster.sinkOrNull(p);
        AuraRemoval.removeWithInterruptFlags(world.spells, p, SpellEngine.AURA_INTERRUPT_FLAG_ATTACKING, atkSend);
        int min = Math.round(p.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE));
        int max = Math.round(p.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE));
        MeleeTable.Result r = MeleeTable.roll(p, victim, min, max);
        int absorbed = SchoolAbsorbs.consume(victim, SchoolAbsorbs.schoolMaskOrNormal(0), r.damage());
        int left = SchoolAbsorbs.afterShares(p, victim, SchoolAbsorbs.schoolMaskOrNormal(0), r.damage() - absorbed);
        absorbed = r.damage() - left;
        r = r.after(left, absorbed);
        int before = victim.health();
        int dealt = r.damage();
        boolean duelEnded = false;
        if (dealt > 0) {
            BiConsumer<Integer, byte[]> vicSend = Broadcaster.sinkOrNull(victim);
            AuraRemoval.removeWithInterruptFlags(world.spells, victim, SpellEngine.AURA_INTERRUPT_FLAG_DAMAGE, vicSend);
            if (p.duel.duelOpponent == victim && dealt >= before - 1) {
                dealt = Math.max(0, before - 1);
                duelEnded = true;
            } else if (dealt > before) {
                dealt = before;
            }
            victim.setHealth(before - dealt);
            world.spells.rules.struck(world.spells, p, victim, dealt);
            if (dealt != r.damage()) {
                r = r.after(dealt, absorbed);
            }
        }
        byte[] log = CombatPackets.encodeAttack(p, victim, r);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(victim, UpdateFields.UNIT_FIELD_HEALTH));
        GameMap hitMap = world.map(p.mapId, p.instanceId);
        java.util.LinkedHashSet<Player> set = new java.util.LinkedHashSet<>();
        set.add(p);
        set.add(victim);
        set.addAll(hitMap.nearbyPlayers(p, GameMap.VISIBILITY));
        set.addAll(hitMap.nearbyPlayers(victim, GameMap.VISIBILITY));
        for (Player pl : set) {
            if (pl.session == null) {
                continue;
            }
            pl.session.send(Opcodes.SMSG_ATTACKERSTATEUPDATE, log);
            pl.session.send(hp.opcode(), hp.payload());
        }
        if (duelEnded) {
            DuelService.completeWon(world, world.combat, victim);
        }
    }

    public static void applyPlayerVsCreature(World world, Player p, Creature c, boolean offhand) {
        if (Helpless.cannotStrike(p)) {
            return;
        }
        GameMap hitMap = world.map(p.mapId, p.instanceId);
        // CMaNGOS AttackerStateUpdate → RemoveAurasWithInterruptFlags(ATTACKING) (Stealth 1784).
        BiConsumer<Integer, byte[]> send = Broadcaster.sinkOrNull(p);
        AuraRemoval.removeWithInterruptFlags(world.spells, p, SpellEngine.AURA_INTERRUPT_FLAG_ATTACKING, send);
        boolean nextMeleeSpell = !offhand && p.nextSwing.hasNextMeleeSpellQueued();
        int spellId = nextMeleeSpell ? p.nextSwing.peekNextMeleeSpellId() : 0;
        int castCount = nextMeleeSpell ? p.nextSwing.peekNextMeleeCastCount() : 0;
        MeleeTable.Result r = world.combat.swing(p, c, world.nowMs(),
                new CreatureCasts(world, hitMap), offhand);
        if (r.outcome() == MeleeTable.Outcome.DODGE) {
            p.reactives.targetDodged(c, world.nowMs());
        } else if (r.outcome() == MeleeTable.Outcome.CRIT) {
            p.reactives.landedCrit(world.nowMs());
        }
        if (c.alive() && !c.evading && r.outcome() != MeleeTable.Outcome.EVADE) {
            if (!c.inCombat) {
                world.engage(c, p);
            } else {
                world.combat.setInCombatWith(p, c);
            }
        }
        if (r.damage() > 0) {
            world.spells.rules.struck(world.spells, p, c, r.damage());
            if (!nextMeleeSpell) {
                // Unit::DealDamage: only a plain swing gives rage, not Heroic Strike or Cleave.
                p.rageGains.rewardRageFromHit(r.damage(), r.outcome() == MeleeTable.Outcome.CRIT, offhand);
            }
            if (p.session != null) {
                world.objectMgr.syncEquippedWeaponAttack(p);
                var atk = UpdateBuilder.maybeCompress(UpdateBuilder.values(p,
                        UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE,
                        UpdateFields.UNIT_FIELD_BASEATTACKTIME));
                p.session.send(atk.opcode(), atk.payload());
                SpellMeleeProcs.procMelee(world.spells, p, hitMap, c, false, p.session::send);
            }
            world.content.creatureHitCredit(p, hitMap, c, Broadcaster.sink(p));
        }
        if (p.session != null) {
            if (nextMeleeSpell && spellId != 0) {
                // CURRENT_MELEE_SPELL cast() — SPELL_GO + damage log; no white ATTACKERSTATEUPDATE.
                SpellMeleeProcs.finishNextMeleeSwing(world.spells, p, hitMap, c, spellId, castCount, r, world.nowMs(),
                        p.session::send);
            } else {
                // CMaNGOS Unit::SendAttackStateUpdate → SendMessageToSet(data, true): self + nearby.
                sendAttackerStateUpdate(world, p, p, c, CombatPackets.encodeAttack(p, c, r, false, offhand), hitMap);
            }
            sendDirtySkillValues(p);
            if (c.alive()) {
                var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(c, UpdateFields.UNIT_FIELD_HEALTH));
                sendCombatHpUpdate(world, p, p, c, hp.opcode(), hp.payload(), hitMap);
            }
            if (r.damage() > 0 || (nextMeleeSpell && spellId != 0)) {
                if (org.tbc.world.classless.ClasslessCharacterPolicy.isClassless(p)) {
                    var pwr = UpdateBuilder.maybeCompress(
                            UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_POWER2));
                    p.session.send(pwr.opcode(), pwr.payload());
                    org.tbc.world.classless.ClasslessPowerAddon.pushIfPowerFields(
                            p.session, new int[]{UpdateFields.UNIT_FIELD_POWER2});
                } else {
                    var pwr = UpdateBuilder.maybeCompress(
                            UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_POWER1 + p.powerType));
                    p.session.send(pwr.opcode(), pwr.payload());
                }
            }
            if (c.alive()) {
                MeleeTable.Result struck = r;
                bySpell(world, hitMap, p, c, () -> {
                    if (struck.damage() > 0) {
                        world.spells.rules.enchants.hit(world.spells, p, hitMap, c, offhand, world.nowMs(),
                                p.session::send);
                    }
                    answers(world, hitMap, Procs.swing(p, c, struck, offhand, world.spells.catalog.info(spellId)));
                });
                if (!p.alive()) {
                    // Seal of Blood takes health.
                    playerDied(world, hitMap, c, p);
                }
            }
            if (!c.alive()) {
                p.session.send(Opcodes.SMSG_ATTACKSTOP, CombatPackets.encodeAttackStop(p.guid, c.guid, false));
            }
        }
        if (!c.alive()) {
            world.onCreatureKilled(p, c);
        }
    }

    /** Buffs, talents and trinkets of both. */
    private static void answers(World world, GameMap map, Procs.Blow blow) {
        world.spells.rules.procs.fire(world.spells, map, blow, world.nowMs());
    }

    /**
     * Poison of the hand that hit, and what answers the blow. The damage counts as a spell: threat, or the death
     * bookkeeping of a spell kill.
     */
    public static void bySpell(World world, GameMap map, Player p, Creature c, Runnable harm) {
        int before = c.health();
        int settled = world.combat.threat.settled();
        harm.run();
        settled = world.combat.threat.settled() - settled;
        if (c.alive() && c.health() == before) {
            return;
        }
        if (c.alive()) {
            world.onCreatureAttackedBySpell(p, c, before - c.health() - settled, 0);
        } else {
            world.combat.creatureDied(c, p, world.nowMs(), new CreatureCasts(world, map));
        }
    }

    /** A swing ends stealth, whether it hits or not. */
    private static void attacks(World world, GameMap map, Creature c) {
        AuraRemoval.removeWithInterruptFlags(world.spells, c, SpellEngine.AURA_INTERRUPT_FLAG_ATTACKING,
                Broadcaster.nearbyAndSelfSink(map, c, GameMap.VISIBILITY));
    }

    public static void applyCreatureVsPlayer(World world, Creature c, Player p) {
        GameMap hitMap = world.map(p.mapId, p.instanceId);
        boolean wasAlive = p.alive();
        attacks(world, hitMap, c);
        MeleeTable.Result r = world.combat.swing(c, p, world.nowMs(),
                new CreatureCasts(world, hitMap));
        p.reactives.defended(r.outcome(), world.nowMs());
        // CMaNGOS DealDamage → RemoveAurasWithInterruptFlags(DAMAGE) on the victim.
        if (r.damage() > 0) {
            BiConsumer<Integer, byte[]> send = Broadcaster.sinkOrNull(p);
            AuraRemoval.removeWithInterruptFlags(world.spells, p, SpellEngine.AURA_INTERRUPT_FLAG_DAMAGE, send);
            world.spells.rules.struck(world.spells, c, p, r.damage());
        }
        // SendAttackStateUpdate + the victim's public UNIT_FIELD_HEALTH go SendMessageToSet (victim included).
        byte[] log = CombatPackets.encodeAttack(c, p, r);
        // Mana Shield pays with mana.
        var hp = UpdateBuilder.maybeCompress(r.absorbed() > 0
                ? UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_POWER1)
                : UpdateBuilder.values(p, UpdateFields.UNIT_FIELD_HEALTH));
        byte[] stop = p.alive() ? null : CombatPackets.encodeAttackStop(c.guid, p.guid, false);
        List<Player> set = new ArrayList<>(hitMap.nearbyPlayers(p, GameMap.VISIBILITY));
        set.add(p);
        for (Player pl : set) {
            if (pl.session == null) {
                continue;
            }
            pl.session.send(Opcodes.SMSG_ATTACKERSTATEUPDATE, log);
            pl.session.send(hp.opcode(), hp.payload());
            if (stop != null) {
                pl.session.send(Opcodes.SMSG_ATTACKSTOP, stop);
            }
        }
        sendDirtySkillValues(p);
        Dazing.struck(world, hitMap, c, p, r);
        if (p.alive() && p.session != null && c.alive()) {
            bySpell(world, hitMap, p, c, () -> answers(world, hitMap, Procs.swing(c, p, r, false, null)));
            if (!c.alive()) {
                world.onCreatureKilled(p, c);
            }
        }
        // Unit::Kill → SetDeathState(JUST_DIED) → Player::Update KillPlayer.
        // Creatures that hated the victim EnterEvadeMode / MoveTargetedHome (not idle on the corpse).
        if (wasAlive && !p.alive()) {
            playerDied(world, hitMap, c, p);
        }
    }

    /** The player lies down, once; whoever hated the player turns to the next one or goes home. */
    static void playerDied(World world, GameMap hitMap, Creature c, Player p) {
        if (p.session == null || p.laidDown) {
            return;
        }
        p.laidDown = true;
        DeathHandler.killPlayer(p.session, world);
        haterLoses(world, hitMap, c, p);
    }

    /** Player::Update: a death that no enemy reported, such as Divine Intervention or the price of a spell. */
    static void notice(World world, GameMap map, Player p) {
        boolean died = p.breathed && p.health() == 0 && !p.ghost;
        p.breathed = p.alive();
        if (died) {
            playerDied(world, map, null, p);
        }
    }

    /** Whoever hated the dead player turns to the next one or goes home; {@code c}, the killer, first. */
    static void haterLoses(World world, GameMap hitMap, Creature c, Player p) {
        EventAi.SpellCast sink = new CreatureCasts(world, hitMap);
        if (c != null) {
            NpcEvents.playerKilled(c, p, sink);
        }
        world.retargetOrEvadeAfterLostUnit(hitMap, c, p, sink);
        for (Creature other : hitMap.creatures.values()) {
            if (other == c || !other.alive()) {
                continue;
            }
            if (other.victim == p.guid || other.threatManager.threatOf(p) > 0f) {
                world.retargetOrEvadeAfterLostUnit(hitMap, other, p, sink);
            }
        }
    }

    /** Guard / faction NPC melee vs another creature. */
    public static void applyCreatureVsCreature(World world, Creature c, Creature foe) {
        GameMap hitMap = world.maps.mapContaining(c);
        boolean wasAlive = foe.alive();
        attacks(world, hitMap, c);
        MeleeTable.Result r = world.combat.swing(c, foe, world.nowMs(),
                new CreatureCasts(world, hitMap));
        byte[] log = CombatPackets.encodeAttack(c, foe, r);
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(foe, UpdateFields.UNIT_FIELD_HEALTH));
        // Include companion owners so the player sees pet combat log even out of nearby range.
        sendAttackerStateUpdate(world, null, c, foe, log, hitMap);
        if (foe.alive()) {
            sendCombatHpUpdate(world, null, c, foe, hp.opcode(), hp.payload(), hitMap);
        }
        if (r.damage() > 0) {
            TotemCombat.struck(world, hitMap, foe, c);
            world.spells.rules.struck(world.spells, c, foe, r.damage());
        }
        if (wasAlive && !foe.alive()) {
            world.onCreatureKilledByNpc(c, foe, hitMap);
        } else if (wasAlive) {
            Dazing.struck(world, hitMap, c, foe, r);
            CompanionBlows.defended(world, hitMap, c, foe, r);
        }
    }

    public static void sendDirtySkillValues(Player p) {
        if (p.session == null) {
            return;
        }
        List<Integer> fields = p.skills.takeDirtySkillFields();
        if (fields.isEmpty()) {
            return;
        }
        int[] arr = new int[fields.size()];
        for (int i = 0; i < fields.size(); i++) {
            arr[i] = fields.get(i);
        }
        var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, arr));
        p.session.send(pkt.opcode(), pkt.payload());
    }

    /** CMaNGOS SendAttackStateUpdate → SendMessageToSet (+ pet owner via Broadcaster). */
    static void sendAttackerStateUpdate(World world, Player self, Unit attacker, Unit victim, byte[] log,
                                        GameMap hitMap) {
        Broadcaster.messageToSet(hitMap, attacker != null ? attacker : self, victim, GameMap.VISIBILITY,
                Opcodes.SMSG_ATTACKERSTATEUPDATE, log, world.maps::playerByGuid);
    }

    static void sendCombatHpUpdate(World world, Player self, Unit attacker, Unit victim, int opcode, byte[] payload,
                                   GameMap hitMap) {
        Broadcaster.messageToSet(hitMap, attacker != null ? attacker : self, victim, GameMap.VISIBILITY,
                opcode, payload, world.maps::playerByGuid);
    }

    public static void creatureMeleeIfReady(World world, Creature c, Unit victim, int diff) {
        if (c.ai == null || !c.ai.meleeEnabled() || !c.strikes() || victim == null || !victim.alive() || !c.alive() || c.evading) {
            return;
        }
        if (c.extraAttacks() > 0 && org.tbc.world.combat.MeleeReach.canReachWithMeleeAttack(c, victim)) {
            c.useExtraAttacks(() -> {
                swing(world, c, victim);
                return victim.alive() && c.alive();
            });
        }
        c.meleeCooldownMs -= diff;
        if (c.meleeCooldownMs > 0) {
            return;
        }
        if (!org.tbc.world.combat.MeleeReach.canReachWithMeleeAttack(c, victim)) {
            c.meleeCooldownMs = org.tbc.world.combat.Combat.SWING_ERROR_RETRY_MS;
            return;
        }
        if (!org.tbc.world.combat.MeleeReach.hasMeleeFacing(c, victim)) {
            c.meleeCooldownMs = org.tbc.world.combat.Combat.SWING_ERROR_RETRY_MS;
            return;
        }
        int swing = c.getInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME);
        c.meleeCooldownMs = swing > 0 ? swing : 2000;
        swing(world, c, victim);
    }

    private static void swing(World world, Creature c, Unit victim) {
        if (victim instanceof Player p) {
            applyCreatureVsPlayer(world, c, p);
        } else if (victim instanceof Creature foe) {
            applyCreatureVsCreature(world, c, foe);
        }
    }
}
