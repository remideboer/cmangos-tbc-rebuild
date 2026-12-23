package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.dbscript.GoScripts;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.Gathering;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.ChargeMove;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

/**
 * Attack swing / stop, sheath, stand state, and cast entry (CMaNGOS CombatHandler /
 * SpellHandler attack+cast path). Session tick still owns UpdateMeleeAttackingState timers.
 */
public final class CombatHandler {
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
        Player target = world.playerByGuid(guid);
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
        if (!Relations.canAttackNow(player, c, world.factions)) {
            s.send(Opcodes.SMSG_ATTACKSTOP, world.combat.encodeAttackStop(player.guid, c.guid, !player.alive()));
            return;
        }
        if (player.distance2d(c) > Combat.meleeRange(player, c, Combat.meleeLeeway(player, c))) {
            beginPlayerAutoAttack(s, world, c);
            s.send(Opcodes.SMSG_ATTACKSWING_NOTINRANGE, new byte[0]);
            return;
        }
        if (!Combat.hasMeleeFacing(player, c)) {
            beginPlayerAutoAttack(s, world, c);
            s.sendSwingError(Combat.SWING_ERROR_BAD_FACING);
            s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
            return;
        }
        if (!c.inCombat) {
            world.engage(c, player);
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
        int off = s.swingDelayMs(true);
        player.lastOffhandMeleeMs = world.nowMs() - off / 2;
    }

    private static void handlePlayerAttack(WorldSession s, World world, Player target) {
        Player player = s.player();
        if (!target.alive()) {
            s.send(Opcodes.SMSG_ATTACKSWING_DEADTARGET, new byte[0]);
            return;
        }
        if (player.duelOpponent != target) {
            return;
        }
        if (player.distance2d(target) > Combat.meleeRange(player, target, Combat.meleeLeeway(player, target))) {
            s.send(Opcodes.SMSG_ATTACKSWING_NOTINRANGE, new byte[0]);
            return;
        }
        if (!Combat.hasMeleeFacing(player, target)) {
            s.sendSwingError(Combat.SWING_ERROR_BAD_FACING);
            s.retrySwingIn(world, Combat.SWING_ERROR_RETRY_MS);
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
            byte[] start = world.combat.encodeAttackStart(player.guid, target.guid);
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
        s.send(Opcodes.SMSG_ATTACKSTOP, world.combat.encodeAttackStop(player.guid, victim, dead));
    }

    public static void setSheathed(WorldSession s, World world, WowBuffer in) {
        Player player = s.player();
        if (in.remaining() < 4) {
            return;
        }
        int sheath = in.getU32();
        if (sheath >= WorldSession.MAX_SHEATH_STATE) {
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
            case Unit.UNIT_STAND_STATE_STAND,
                    Unit.UNIT_STAND_STATE_SIT,
                    Unit.UNIT_STAND_STATE_SLEEP,
                    Unit.UNIT_STAND_STATE_KNEEL -> s.player().applyStandState(anim);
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
        if (SpellEngine.isSealOfRighteousness(spellId)) {
            LoginBurst.pushWeaponClientStats(s, player, world);
        }
        GameMap map = world.map(player.mapId, player.instanceId);
        byte[] rest = in.remainingBytes();
        SpellCastTargets targets = SpellCastTargets.read(new WowBuffer(rest));
        if (Gathering.cast(world, player, map, spellId, castCount, targets, s::send)) {
            return;
        }
        Unit unit = SpellEngine.resolve(player, map, targets.unitGuid);
        int hpBefore = unit == null ? 0 : unit.health();
        boolean wasAlive = unit != null && unit.alive();
        float fromX = player.x;
        float fromY = player.y;
        world.spells.cast(player, map, world.nowMs(), spellId, castCount, new WowBuffer(rest), s::send,
                () -> {
                    GoScripts.unlocked(world, map, player, targets.gameObjectGuid, spellId);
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
            world.engage(foe, player);
        }
        player.lastMeleeMs = world.nowMs() + travelMs - s.swingDelayMs(false);
        player.lastOffhandMeleeMs = world.nowMs() + travelMs - s.swingDelayMs(true) / 2;
        player.lastSwingError = Combat.SWING_ERROR_NONE;
    }

    /** Unit::AttackedBy: an ability that misses still starts the fight. */
    private static void avoided(World world, Player player, Creature target) {
        if (target.alive() && !target.inCombat && !target.evading) {
            world.engage(target, player);
        }
    }

    /** Runs when the effects land (instant now, timed casts from Spell::update): kill path, EventAI spell hit. */
    private static void afterSpellLanded(WorldSession s, World world, int spellId, Unit unit, int hpBefore,
                                         boolean wasAlive, float fromX, float fromY) {
        Player player = s.player();
        if (player == null) {
            return;
        }
        if (unit instanceof Creature foe && ChargeMove.isCharge(world.spells.info(spellId))) {
            chargeAttack(s, world, foe, ChargeMove.travelMs(Math.hypot(player.x - fromX, player.y - fromY)));
        }
        world.content.spellCastCredit(player, world.map(player.mapId, player.instanceId), spellId, s::send);
        if (unit instanceof Creature dead && wasAlive && !dead.alive()) {
            world.onCreatureKilledBySpell(player, dead);
        }
        if (unit instanceof Creature hit && wasAlive) {
            int dealt = Math.max(0, hpBefore - hit.health());
            world.onCreatureAttackedBySpell(player, hit, dealt);
            if (dealt == 0 && MeleeAbility.strikes(world.spells, spellId)) {
                avoided(world, player, hit);
                return;
            }
        }
        if (!(unit instanceof Creature cr) || cr.eventAi == null) {
            return;
        }
        var sp = world.spells.info(spellId);
        if (sp != null && sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE
                && unit.health() == hpBefore) {
            return;
        }
        int school = sp == null ? 0 : sp.school();
        cr.eventAi.onSpellHit(cr, player, spellId, school, (caster, t, id) -> {
            SpellCastTargets tgt = new SpellCastTargets();
            s.send(Opcodes.SMSG_SPELL_START, world.spells.encodeStart(caster.guid, id, 1, tgt));
            s.send(Opcodes.SMSG_SPELL_GO, world.spells.encodeGo(
                    caster.guid, t == null ? caster.guid : t.guid, id, world.nowMs(), tgt));
        });
    }
}
