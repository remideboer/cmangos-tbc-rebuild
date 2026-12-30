package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.CombatPackets;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellMeleeProcs;
import org.tbc.world.spell.Unlocking;
import org.tbc.world.spell.Gathering;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.ChargeMove;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.SpellHits;
import org.tbc.world.world.EngageService;
import org.tbc.world.world.World;

/**
 * The player starts or stops to attack, draws a weapon, sits down, or casts a spell: checks what the client asks and
 * hands it to the fight or to the spell engine (CMaNGOS CombatHandler, SpellHandler).
 *
 * <p>Changes when: the client starts an attack or a cast in another way. The swings that follow are in
 * {@link PlayerCombatTick}, the spells in {@link SpellEngine}.
 * <p>Works with: {@link Combat} (may this one be attacked), {@link EngageService} (starts the fight for both sides),
 * {@link SpellCastTargets} (reads the target of a cast), {@link SpellEngine} (casts), {@link ChargeMove} (moves who
 * charges).
 */
public final class CombatHandler {
    private static final int MAX_SHEATH_STATE = 3;

    private CombatHandler() {}

    public static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_ATTACKSWING, CombatHandler::attackSwing)
                .register(Opcodes.CMSG_ATTACKSTOP, CombatHandler::attackStop)
                .register(Opcodes.CMSG_SETSHEATHED, CombatHandler::setSheathed)
                .register(Opcodes.CMSG_STANDSTATECHANGE, CombatHandler::standStateChange)
                .register(Opcodes.CMSG_CAST_SPELL, CombatHandler::castSpell);
    }

    public static void attackSwing(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 8) {
            return;
        }
        long guid = in.getU64();
        Player target = world.maps.playerByGuid(guid);
        if (target != null) {
            handlePlayerAttack(s, world, target);
            return;
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        Creature c = map.creatures.get(guid);
        if (c == null || !c.alive()) {
            s.send(Opcodes.SMSG_ATTACKSWING_DEADTARGET, new byte[0]);
            return;
        }
        // Unit::Attack: not from a mount.
        if (player.mounted || !Relations.canAttackNow(player, c, world.factions)) {
            s.send(Opcodes.SMSG_ATTACKSTOP, CombatPackets.encodeAttackStop(player.guid, c.guid, !player.alive()));
            return;
        }
        if (!MeleeReach.canReachWithMeleeAttack(player, c)) {
            beginPlayerAutoAttack(s, world, c);
            s.send(Opcodes.SMSG_ATTACKSWING_NOTINRANGE, new byte[0]);
            return;
        }
        if (!MeleeReach.hasMeleeFacing(player, c)) {
            beginPlayerAutoAttack(s, world, c);
            PlayerCombatTick.sendSwingError(s, Combat.SWING_ERROR_BAD_FACING);
            PlayerCombatTick.retrySwingIn(s.player(), world, Combat.SWING_ERROR_RETRY_MS);
            return;
        }
        if (!c.inCombat) {
            EngageService.playerStarts(world, c, player);
        } else {
            byte[] stopMove = world.combat.startAttack(player, c, world.nowMs());
            if (stopMove != null) {
                for (Player pl : map.nearbyPlayers(c, GameMap.VISIBILITY)) {
                    if (pl.session != null) {
                        pl.session.send(Opcodes.SMSG_MONSTER_MOVE, stopMove);
                    }
                }
            }
            beginPlayerAutoAttack(s, world, c);
        }
        // Unit::Attack only — AttackerStateUpdate runs from UpdateMeleeAttackingState (session tick).
        armMeleeSwingReady(s, world);
        player.lastSwingError = Combat.SWING_ERROR_NONE;
    }

    /** CMaNGOS Unit::Attack + SendMeleeAttackStart — player auto-attack without creature AttackStart. */
    private static void beginPlayerAutoAttack(WorldSession s, World world, Creature c) {
        Player player = s.player();
        byte[] start = Combat.beginPlayerAttack(player, c.guid);
        s.send(Opcodes.SMSG_ATTACKSTART, start);
        GameMap map = world.map(player.mapId, player.instanceId);
        for (Player pl : map.nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                pl.session.send(Opcodes.SMSG_ATTACKSTART, start);
            }
        }
    }

    /** CMaNGOS m_attackTimer[BASE]=0 ready; offhand starts at half speed. */
    private static void armMeleeSwingReady(WorldSession s, World world) {
        Player player = s.player();
        player.lastMeleeMs = 0L;
        int off = PlayerCombatTick.swingDelayMs(s.player(), true);
        player.lastOffhandMeleeMs = world.nowMs() - off / 2;
    }

    private static void handlePlayerAttack(WorldSession s, World world, Player target) {
        Player player = s.player();
        if (!target.alive()) {
            s.send(Opcodes.SMSG_ATTACKSWING_DEADTARGET, new byte[0]);
            return;
        }
        if (player.duel.duelOpponent != target) {
            return;
        }
        if (!MeleeReach.canReachWithMeleeAttack(player, target)) {
            s.send(Opcodes.SMSG_ATTACKSWING_NOTINRANGE, new byte[0]);
            return;
        }
        if (!MeleeReach.hasMeleeFacing(player, target)) {
            PlayerCombatTick.sendSwingError(s, Combat.SWING_ERROR_BAD_FACING);
            PlayerCombatTick.retrySwingIn(s.player(), world, Combat.SWING_ERROR_RETRY_MS);
            return;
        }
        if (!player.inCombat) {
            player.inCombat = true;
            player.victim = target.guid;
            target.inCombat = true;
            if (target.victim == 0) {
                target.victim = player.guid;
            }
            player.setGuid(UpdateFields.UNIT_FIELD_TARGET, target.guid);
            byte[] start = CombatPackets.encodeAttackStart(player.guid, target.guid);
            s.send(Opcodes.SMSG_ATTACKSTART, start);
            if (target.session != null) {
                target.session.send(Opcodes.SMSG_ATTACKSTART, start);
            }
        } else {
            player.victim = target.guid;
            player.setGuid(UpdateFields.UNIT_FIELD_TARGET, target.guid);
        }
        armMeleeSwingReady(s, world);
        player.lastSwingError = Combat.SWING_ERROR_NONE;
    }

    public static void attackStop(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        long victim = player.victim;
        boolean dead = !player.alive();
        world.combat.attackStop(player);
        s.send(Opcodes.SMSG_ATTACKSTOP, CombatPackets.encodeAttackStop(player.guid, victim, dead));
    }

    public static void setSheathed(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int sheath = in.getU32();
        if (sheath >= MAX_SHEATH_STATE) {
            return;
        }
        int bytes2 = player.getInt(UpdateFields.UNIT_FIELD_BYTES_2);
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_2, (bytes2 & ~0xFF) | (sheath & 0xFF));
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(player, UpdateFields.UNIT_FIELD_BYTES_2));
        s.send(upd.opcode(), upd.payload());
        for (Player o : world.map(player.mapId, player.instanceId).nearbyPlayers(player, GameMap.VISIBILITY)) {
            if (o != player && o.session != null) {
                o.session.send(upd.opcode(), upd.payload());
            }
        }
    }

    public static void standStateChange(WorldSession s, World world, WowBuffer in) {
        if (in.remaining() < 4) {
            return;
        }
        int anim = in.getU32();
        switch (anim) {
            case Posture.UNIT_STAND_STATE_STAND,
                    Posture.UNIT_STAND_STATE_SIT,
                    Posture.UNIT_STAND_STATE_SLEEP,
                    Posture.UNIT_STAND_STATE_KNEEL -> s.player().posture.applyStandState(anim);
            default -> {
            }
        }
    }

    public static void castSpell(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (player == null || in.remaining() < 4) {
            return;
        }
        int spellId = in.getU32();
        int castCount = in.remaining() > 0 ? in.getU8() : 0;
        // SoR buff tooltip reads $MW/$mw/$MWS from item proto at cast — refresh before aura applies.
        if (SpellMeleeProcs.isSealOfRighteousness(spellId)) {
            LoginBurst.pushWeaponClientStats(s, player, world);
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        byte[] rest = in.remainingBytes();
        SpellCastTargets targets = SpellCastTargets.read(new WowBuffer(rest));
        if (Gathering.refuses(world, player, map, spellId, castCount, targets, s::send)) {
            return;
        }
        Unit unit = world.spells.rules.scriptTargets.aim(map, player, world.spells.catalog.info(spellId),
                SpellEngine.resolve(player, map, targets.unitGuid));
        int hpBefore = unit == null ? 0 : unit.health();
        boolean wasAlive = unit != null && unit.alive();
        float fromX = player.x;
        float fromY = player.y;
        world.spells.cast(player, map, world.nowMs(), spellId, castCount, new WowBuffer(rest), s::send,
                () -> {
                    Unlocking.finished(world, map, player, targets, spellId, s::send);
                    afterSpellLanded(s, world, spellId, unit, hpBefore, wasAlive, fromX, fromY);
                });
    }

    /** Spell::EffectCharge: a charge at an enemy starts the auto-attack. The first swing waits for the arrival. */
    private static void chargeAttack(WorldSession s, World world, Creature foe, int travelMs) {
        Player player = s.player();
        if (!foe.alive() || !Relations.canAttackNow(player, foe, world.factions)) {
            return;
        }
        if (foe.inCombat) {
            world.combat.setInCombatWith(player, foe);
            beginPlayerAutoAttack(s, world, foe);
        } else {
            EngageService.playerStarts(world, foe, player);
        }
        player.lastMeleeMs = world.nowMs() + travelMs - PlayerCombatTick.swingDelayMs(s.player(), false);
        player.lastOffhandMeleeMs = world.nowMs() + travelMs - PlayerCombatTick.swingDelayMs(s.player(), true) / 2;
        player.lastSwingError = Combat.SWING_ERROR_NONE;
    }

    /** Runs when the effects land (instant now, timed casts from Spell::update): kill path, EventAI spell hit. */
    private static void afterSpellLanded(WorldSession s, World world, int spellId, Unit unit, int hpBefore,
                                         boolean wasAlive, float fromX, float fromY) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        if (unit instanceof Creature foe && ChargeMove.isCharge(world.spells.catalog.info(spellId))) {
            chargeAttack(s, world, foe, ChargeMove.travelMs(Math.hypot(player.x - fromX, player.y - fromY)));
        }
        if (unit instanceof Creature hit) {
            SpellHits.struck(world, world.map(player.mapId, player.instanceId), player, hit,
                    wasAlive ? world.spells.rules.healthBefore(hit, hpBefore) : 0, spellId);
        }
    }
}
