package org.tbc.world.combat;

import org.tbc.world.spell.SpellInfo;

import java.util.function.BiConsumer;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.content.catalog.ItemCatalog;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.CastSight;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.WandShot;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.MeleeHitService;
import org.tbc.world.world.World;

/**
 * The shots that a player with a bow, gun or crossbow keeps firing at a target between 5 and 35 yards: when the next
 * one is due, whether it can be fired, and what it costs in ammunition. The spell is Auto Shot (75), in CMaNGOS
 * {@code CURRENT_AUTOREPEAT_SPELL}.
 *
 * <p>Changes when: the rhythm or the conditions of a repeated shot change. What a shot does is up to
 * {@code RangedWeapon}.
 * <p>Works with: {@link RangedGear} (weapon and ammunition), {@code RangedRepeat} (the clock), {@code WandShot} (the
 * same for a wand), {@code CompanionBehavior} (lets a companion shoot).
 */
public final class AutoShot {
    public static final int SPELL_ID = 75;
    public static final float MIN_RANGE = 5f;
    public static final float MAX_RANGE = 35f;
    /** Companion hold so they stop short of the target and keep shooting. */
    public static final float HOLD_RANGE = 30f;
    public static final int ITEM_CLASS_PROJECTILE = 6;
    /** ItemSubclass.h ITEM_SUBCLASS_WEAPON_BOW / GUN / CROSSBOW. */
    public static final int SUBCLASS_BOW = 2;
    public static final int SUBCLASS_GUN = 3;
    public static final int SUBCLASS_CROSSBOW = 18;
    /** ItemSubclass.h ITEM_SUBCLASS_ARROW / BULLET. */
    public static final int SUBCLASS_ARROW = 2;
    public static final int SUBCLASS_BULLET = 3;
    private static final int CAST_FLAG_AMMO = 0x20;
    /** SpellRange.dbc 4, the range of Shoot. */
    private static final float WAND_RANGE = 30f;
    /** Object.h movementFlagsIgnoreFlyingMask. */
    private static final int NO_SHOT_WHILE = MovementInfo.MOVEFLAG_MASK_MOVING_OR_TURN
            & ~(MovementInfo.MOVEFLAG_TURN_LEFT | MovementInfo.MOVEFLAG_TURN_RIGHT);
    /** Unit.h SHEATH_STATE_* — UNIT_FIELD_BYTES_2 byte 0. */
    public static final int SHEATH_UNARMED = 0;
    public static final int SHEATH_MELEE = 1;
    public static final int SHEATH_RANGED = 2;
    /**
     * SharedDefines EMOTE_STATE_READYBOW / EMOTE_STATE_READYRIFLE. The 8606 client draws its ranged
     * combat stance only for the local player (unit+0x102c flag 0x200, set by its own CMSG_CAST);
     * a creature shooter holds the stance through UNIT_NPC_EMOTESTATE instead.
     */
    public static final int EMOTE_STATE_READYBOW = 376;
    public static final int EMOTE_STATE_READYRIFLE = 214;
    /** {@link #switchRange} is not steering this swing. */
    public static final int RANGE_NONE = 0;
    /** Creature is in melee reach: swing, do not shoot. */
    public static final int RANGE_MELEE = 1;
    /** Auto Shot stays the attack. {@code victim} stays on the target so companions assist. */
    public static final int RANGE_SHOT = 2;

    private AutoShot() {
    }

    public static boolean isAutoShot(int spellId) {
        return spellId == SPELL_ID;
    }

    /** SPELL_ATTR_USES_RANGED_SLOT with SPELL_ATTR_EX2_AUTO_REPEAT. */
    private static boolean repeats(int spellId) {
        return isAutoShot(spellId) || spellId == WandShot.SPELL_ID;
    }

    /**
     * Arm the repeat and tell the client the toggle landed. The seeded 1-point school hit is not applied.
     * @return true when this cast was Auto Shot or the Shoot of a wand
     */
    public static boolean begin(SpellEngine engine, Player caster, GameMap map, SpellInfo sp,
            int castCount, SpellCastTargets targets, BiConsumer<Integer, byte[]> send, Runnable onFinished) {
        if (engine == null || caster == null || sp == null || !repeats(sp.id())) {
            return false;
        }
        if (engine.hasAutoRepeat(caster.guid) && caster.repeat.spell() == sp.id()) {
            return true;
        }
        boolean wand = !isAutoShot(sp.id());
        if (wand) {
            engine.cancelCast(caster, 0);
            engine.rules.channels.interrupt(engine, caster);
        }
        caster.repeat.begin(sp.id());
        engine.armAutoRepeat(caster.guid);
        long guid = targets == null ? 0L : targets.unitGuid;
        caster.autoShotTarget = guid;
        if (guid != 0L && !wand) {
            caster.victim = guid;
            caster.setGuid(UpdateFields.UNIT_FIELD_TARGET, guid);
        }
        setSheath(map, caster, SHEATH_RANGED, send);
        if (guid != 0L) {
            SpellCastTargets shot = targets == null ? new SpellCastTargets() : targets;
            int[] ammo = RangedGear.ammoVisual(engine.objectMgr(), caster);
            byte[] start = encodeShotStart(caster.guid, sp.id(), castCount, shot, ammo[0], ammo[1]);
            fanSpell(map, caster, send, Opcodes.SMSG_SPELL_START, start);
        }
        if (onFinished != null) {
            onFinished.run();
        }
        return true;
    }

    /** CMSG_CANCEL_AUTO_REPEAT_SPELL / ammo gone: drop the repeat and sheathe. */
    public static void stop(World world, Player gear, Unit from, BiConsumer<Integer, byte[]> send) {
        if (world == null || gear == null) {
            return;
        }
        world.spells.interruptAutoRepeat(gear.guid);
        gear.autoShotTarget = 0L;
        gear.rangedMeleeSwing = false;
        if (from instanceof Creature shooter) {
            shooter.rangedAutoShot = false;
            setReadyStance(mapOf(world, gear, shooter), shooter, 0, send);
        }
        Unit body = from == null ? gear : from;
        int restore = body instanceof Creature ? SHEATH_MELEE : SHEATH_UNARMED;
        GameMap map = mapOf(world, gear, body);
        setSheath(map, body, restore, send);
    }

    /** Ready-stance emote for the ranged weapon: bow → READYBOW, gun / crossbow → READYRIFLE, else 0. */
    public static int readyStanceEmote(World world, Player gear) {
        Item weapon = RangedGear.shooter(items(world), gear);
        if (weapon == null) {
            return 0;
        }
        int sub = weapon.subClass;
        if (sub == 0 && world != null && world.objectMgr != null) {
            ItemTemplate t = world.objectMgr.item(weapon.entry);
            sub = t == null ? 0 : t.subClass;
        }
        return sub == SUBCLASS_BOW ? EMOTE_STATE_READYBOW : EMOTE_STATE_READYRIFLE;
    }

    /** Set UNIT_NPC_EMOTESTATE on a creature shooter and publish it; no packet when unchanged. */
    public static void setReadyStance(World world, Creature unit, int emote, BiConsumer<Integer, byte[]> send) {
        if (world == null || unit == null) {
            return;
        }
        setReadyStance(world.mapOf(unit), unit, emote, send);
    }

    private static void setReadyStance(GameMap map, Creature unit, int emote, BiConsumer<Integer, byte[]> send) {
        if (unit.getInt(UpdateFields.UNIT_NPC_EMOTESTATE) == emote) {
            return;
        }
        unit.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, emote);
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, UpdateFields.UNIT_NPC_EMOTESTATE));
        if (send != null) {
            send.accept(upd.opcode(), upd.payload());
        }
        if (map != null) {
            Broadcaster.nearby(map, unit, GameMap.VISIBILITY, upd.opcode(), upd.payload());
        }
    }

    /** Draw or sheathe one unit and publish UNIT_FIELD_BYTES_2. */
    public static void setSheath(World world, Unit unit, int sheath, BiConsumer<Integer, byte[]> send) {
        if (world == null || unit == null) {
            return;
        }
        GameMap map = world.mapOf(unit);
        setSheath(map, unit, sheath, send);
    }

    /**
     * Current selection, else the guid the cast armed, else the melee victim.
     * Auto Shot does not require a melee swing.
     */
    public static Unit resolveTarget(World world, Player gear) {
        if (world == null || gear == null) {
            return null;
        }
        long guid = gear.selection != 0L ? gear.selection : gear.autoShotTarget;
        if (guid == 0L) {
            guid = gear.victim;
        }
        if (guid == 0L) {
            return null;
        }
        GameMap map = world.map(gear.mapId, gear.instanceId);
        Creature creature = map.creatures.get(guid);
        if (creature != null && creature.alive()) {
            return creature;
        }
        Player player = world.maps.playerByGuid(guid);
        if (player != null && player.alive()) {
            return player;
        }
        return null;
    }

    /** Holds a bow, gun or crossbow, with or without ammunition. */
    public static boolean shootsAmmo(World world, Player gear) {
        return RangedGear.shooter(items(world), gear) != null;
    }

    /** Bow, gun, or crossbow plus at least one matching arrow or bullet. */
    public static boolean canShoot(World world, Player gear) {
        return RangedGear.shooter(items(world), gear) != null && RangedGear.ammoStack(items(world), gear) != null;
    }

    /**
     * A hunter companion keeps arrows or bullets in a bag without {@code PLAYER_AMMO_ID}.
     * Point the ammo slot at a stack that matches the ranged weapon.
     */
    public static void equipCarriedAmmo(World world, Player gear) {
        if (gear == null || RangedGear.shooter(items(world), gear) == null || RangedGear.ammoStack(items(world), gear) != null) {
            return;
        }
        int wantSub = RangedGear.ammoSubclass(items(world), RangedGear.shooter(items(world), gear));
        Item best = null;
        for (Item it : gear.items.values()) {
            if (it == null || it.count <= 0) {
                continue;
            }
            if (it.bag == 0 && it.slot == Player.EQUIPMENT_SLOT_RANGED) {
                continue;
            }
            int sub = it.subClass;
            int clazz = it.itemClass;
            if (world != null && world.objectMgr != null) {
                ItemTemplate t = world.objectMgr.item(it.entry);
                if (t != null) {
                    if (clazz == 0) {
                        clazz = t.itemClass;
                    }
                    if (sub == 0) {
                        sub = t.subClass;
                    }
                }
            }
            if (clazz == ITEM_CLASS_PROJECTILE && sub == wantSub && (best == null || it.count > best.count)) {
                best = it;
            }
        }
        if (best != null) {
            gear.setInt(UpdateFields.PLAYER_AMMO_ID, best.entry);
        }
    }

    public static boolean inBand(Unit from, Unit target) {
        if (from == null || target == null) {
            return false;
        }
        double dist = from.distance2d(target);
        return dist >= MIN_RANGE && dist <= MAX_RANGE;
    }

    /**
     * Unit::_UpdateAutoRepeatSpell for a player: no shot while walking or casting, half a second to raise the weapon
     * again, and the end of it without somebody to shoot at.
     */
    public static void repeat(World world, Player shooter, BiConsumer<Integer, byte[]> send) {
        if (!world.spells.hasAutoRepeat(shooter.guid)) {
            return;
        }
        if (Helpless.is(shooter)) {
            // Unit::CastStop when the stun, the fear or the confusion begins.
            cancel(world, shooter, send);
            return;
        }
        boolean wand = !isAutoShot(shooter.repeat.spell()) && shooter.repeat.spell() != 0;
        boolean walking = (shooter.movement.moveFlags & NO_SHOT_WHILE) != 0;
        if (walking || world.spells.busy(shooter)) {
            shooter.repeat.lower();
            if (wand) {
                cancel(world, shooter, send);
            }
            return;
        }
        if (!shooter.repeat.raised(world.nowMs()) || !timerReady(shooter, world.nowMs())) {
            return;
        }
        Unit target = resolveTarget(world, shooter);
        if (!shooter.alive() || target == null
                || target != shooter.duel.duelOpponent && !Relations.canAttack(shooter, target, world.factions)) {
            cancel(world, shooter, send);
            return;
        }
        if (!wand) {
            tick(world, shooter, shooter, target, shooter, send);
            return;
        }
        int error = !RangedGear.holdsWand(items(world), shooter) ? RangedGear.SPELL_FAILED_EQUIPPED_ITEM
                : shooter.distance2d(target) > WAND_RANGE ? SpellEngine.SPELL_FAILED_OUT_OF_RANGE
                : world.spells.rules.sight.shot(shooter, target) ? 0 : CastSight.SPELL_FAILED_LINE_OF_SIGHT;
        if (error != 0) {
            world.spells.sendFail(send, WandShot.SPELL_ID, error, 0);
            cancel(world, shooter, send);
            return;
        }
        shoot(world, shooter, shooter, target, shooter, send, true);
    }

    /** Unit::InterruptSpell(CURRENT_AUTOREPEAT_SPELL) by the server: the button on the bar stops flashing. */
    private static void cancel(World world, Player shooter, BiConsumer<Integer, byte[]> send) {
        stop(world, shooter, shooter, send);
        send.accept(Opcodes.SMSG_CANCEL_AUTO_REPEAT, new byte[0]);
    }

    /**
     * One ranged swing when auto-repeat is armed. No weapon or no ammo clears the repeat.
     * Outside 5–35 yards or behind a wall the repeat stays and nothing is spent.
     */
    public static boolean tick(World world, Player gear, Unit from, Unit target, Player credit,
            BiConsumer<Integer, byte[]> send) {
        if (world == null || gear == null || !world.spells.hasAutoRepeat(gear.guid)) {
            return false;
        }
        if (!canShoot(world, gear)) {
            world.spells.sendFail(send, SPELL_ID, RangedGear.castError(items(world), gear, false), 0);
            cancel(world, gear, send);
            return false;
        }
        if (target == null) {
            target = resolveTarget(world, gear);
        }
        if (target == null || !target.alive() || !inBand(from, target)
                || !world.spells.rules.sight.shot(from, target)) {
            return false;
        }
        return fire(world, gear, from, target, credit, send);
    }

    /** Companion shot: same weapon, ammo, and range rules, without a player toggle. */
    public static boolean fire(World world, Player gear, Unit from, Unit target, Player credit,
            BiConsumer<Integer, byte[]> send) {
        if (world == null || gear == null || from == null || target == null || !target.alive()) {
            return false;
        }
        if (!canShoot(world, gear) || !inBand(from, target) || !world.spells.rules.sight.shot(from, target)
                || !timerReady(gear, world.nowMs())) {
            return false;
        }
        shoot(world, gear, from, target, credit, send, false);
        if (!canShoot(world, gear) && from instanceof Creature) {
            stop(world, gear, from, send);
        }
        return true;
    }

    private static void shoot(World world, Player gear, Unit from, Unit target, Player credit,
            BiConsumer<Integer, byte[]> send, boolean wand) {
        if (from instanceof Creature shooter) {
            // Before the pull: the creature's AttackStart must not put the shooter in melee.
            shooter.rangedAutoShot = true;
        }
        if (world.objectMgr != null) {
            world.objectMgr.syncEquippedWeaponAttack(gear);
        }
        SpellInfo shot = world.spells.catalog.info(wand ? WandShot.SPELL_ID : SPELL_ID);
        MeleeAbility.Hit hit;
        if (wand) {
            shot = WandShot.of(shot, gear);
            hit = WandShot.strike(world.spells, gear, target, shot);
        } else {
            hit = MeleeAbility.autoShot(world.spells, gear, from, target);
            RangedGear.spend(items(world), gear, send);
        }
        gear.lastRangedMs = world.nowMs();
        if (target instanceof Creature creature && credit != null) {
            if (!creature.alive()) {
                world.onCreatureKilled(credit, creature);
            } else if (hit.damage() > 0) {
                pull(world, from, creature, credit, hit.damage());
            } else {
                world.pullOrRetarget(from, creature, credit);
            }
        }
        if (from == gear) {
            world.combat.shotTrains(gear);
            MeleeHitService.sendDirtySkillValues(gear);
        }
        setSheath(world, from, SHEATH_RANGED, send);
        publishShot(world, gear, from, target, shot, hit, send);
        if (hit.crit()) {
            gear.reactives.landedCrit(world.nowMs());
        }
        if (from instanceof Creature shooter && target instanceof Creature creature) {
            org.tbc.world.world.CompanionBlows.answers(world, world.map(from.mapId, gear.instanceId), shooter, creature,
                    org.tbc.world.spell.Procs.strike(world.spells, from, target, shot, hit, false));
        }
        if (from == gear && target instanceof Creature creature && creature.alive()) {
            org.tbc.world.map.GameMap map = world.map(gear.mapId, gear.instanceId);
            org.tbc.world.spell.Procs.Blow blow =
                    org.tbc.world.spell.Procs.strike(world.spells, gear, target, shot, hit, false);
            MeleeHitService.bySpell(world, map, gear, creature,
                    () -> world.spells.rules.procs.fire(world.spells, map, blow, world.nowMs()));
            if (!creature.alive()) {
                world.onCreatureKilled(gear, creature);
            }
        }
    }

    /**
     * Armed hunter with ammo: melee while the creature is in melee reach, Auto Shot once it steps out.
     * @return {@link #RANGE_MELEE} when this tick should swing, {@link #RANGE_SHOT} when Auto Shot
     * stays the attack and {@code victim} remains the creature companions copy
     */
    public static int switchRange(World world, Player hunter, BiConsumer<Integer, byte[]> send) {
        if (world == null || hunter == null || !world.spells.hasAutoRepeat(hunter.guid) || !canShoot(world, hunter)) {
            return RANGE_NONE;
        }
        Unit target = resolveTarget(world, hunter);
        if (!(target instanceof Creature creature) || !creature.alive()) {
            return RANGE_NONE;
        }
        if (MeleeReach.canReachWithMeleeAttack(hunter, creature)) {
            if (!hunter.rangedMeleeSwing || hunter.victim != creature.guid) {
                byte[] start = Combat.beginPlayerAttack(hunter, creature.guid);
                hunter.autoShotTarget = creature.guid;
                hunter.lastMeleeMs = 0L;
                hunter.rangedMeleeSwing = true;
                setSheath(world, hunter, SHEATH_MELEE, send);
                fan(world, hunter, creature, send).accept(Opcodes.SMSG_ATTACKSTART, start);
            }
            return RANGE_MELEE;
        }
        if (hunter.rangedMeleeSwing) {
            byte[] stop = CombatPackets.encodeAttackStop(hunter.guid, creature.guid, false);
            fan(world, hunter, creature, send).accept(Opcodes.SMSG_ATTACKSTOP, stop);
        }
        if (hunter.victim != creature.guid) {
            hunter.victim = creature.guid;
            hunter.setGuid(UpdateFields.UNIT_FIELD_TARGET, creature.guid);
            hunter.autoShotTarget = creature.guid;
        }
        hunter.rangedMeleeSwing = false;
        setSheath(world, hunter, SHEATH_RANGED, send);
        return RANGE_SHOT;
    }

    /** Shot or swing both put the attacker on the threat list so the creature fights back. */
    private static void pull(World world, Unit from, Creature creature, Player credit, int dealt) {
        if (from instanceof Player player) {
            world.onCreatureAttackedBySpell(player, creature, dealt, 0);
            return;
        }
        float threat = world.combat.threat.swing(from, dealt, 0);
        creature.threatManager.add(from, threat, credit);
        creature.threat += threat;
        world.pullOrRetarget(from, creature, credit);
    }

    private static BiConsumer<Integer, byte[]> fan(World world, Unit from, Unit target,
            BiConsumer<Integer, byte[]> send) {
        GameMap map = from instanceof Player player
                ? world.map(player.mapId, player.instanceId)
                : world.map(0, 0);
        return Broadcaster.messageToSetSink(map, from, target, GameMap.VISIBILITY, send);
    }

    /** Projectile GO, damage log, and health, to the shooter and anyone nearby. */
    private static void publishShot(World world, Player gear, Unit from, Unit target,
            SpellInfo shot, MeleeAbility.Hit hit, BiConsumer<Integer, byte[]> send) {
        if (shot == null) {
            return;
        }
        GameMap map = world.map(gear.mapId, gear.instanceId);
        BiConsumer<Integer, byte[]> fan = Broadcaster.messageToSetSink(map, from, target, GameMap.VISIBILITY, send);
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = target.guid;
        int[] ammo = RangedGear.ammoVisual(items(world), gear);
        fan.accept(Opcodes.SMSG_SPELL_START,
                encodeShotStart(from.guid, shot.id(), 0, targets, ammo[0], ammo[1]));
        targets.ammo = ammo;
        fan.accept(Opcodes.SMSG_SPELL_GO, MeleeAbility.encodeGo(from.guid, target.guid, shot.id(), world.nowMs(), targets,
                hit));
        MeleeAbility.publish(from.guid, target, shot, hit, fan);
    }

    private static byte[] encodeShotStart(long caster, int spellId, int castCount, SpellCastTargets targets,
            int ammoDisplay, int ammoInvType) {
        WowBuffer b = new WowBuffer(80);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU8(castCount);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN2 | CAST_FLAG_AMMO);
        b.putU32(0);
        targets.write(b);
        b.putU32(ammoDisplay);
        b.putU32(ammoInvType);
        return b.array();
    }

    private static void fanSpell(GameMap map, Unit from, BiConsumer<Integer, byte[]> send, int opcode,
            byte[] payload) {
        if (send != null) {
            send.accept(opcode, payload);
        }
        if (map != null) {
            Broadcaster.nearby(map, from, GameMap.VISIBILITY, opcode, payload);
        }
    }

    private static GameMap mapOf(World world, Player gear, Unit from) {
        return world.mapOf(gear != null ? gear : from);
    }

    private static void setSheath(GameMap map, Unit unit, int sheath, BiConsumer<Integer, byte[]> send) {
        if (unit == null) {
            return;
        }
        int bytes2 = unit.getInt(UpdateFields.UNIT_FIELD_BYTES_2);
        if ((bytes2 & 0xFF) == (sheath & 0xFF)) {
            return;
        }
        unit.setInt(UpdateFields.UNIT_FIELD_BYTES_2, (bytes2 & ~0xFF) | (sheath & 0xFF));
        var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, UpdateFields.UNIT_FIELD_BYTES_2));
        if (send != null) {
            send.accept(upd.opcode(), upd.payload());
        }
        if (map != null) {
            Broadcaster.nearby(map, unit, GameMap.VISIBILITY, upd.opcode(), upd.payload());
        }
    }

    private static boolean timerReady(Player gear, long nowMs) {
        if (gear.lastRangedMs == 0L) {
            return true;
        }
        int delay = gear.getInt(UpdateFields.UNIT_FIELD_RANGEDATTACKTIME);
        if (delay <= 0) {
            delay = 2000;
            Item weapon = gear.itemAt(0, Player.EQUIPMENT_SLOT_RANGED);
            if (weapon != null && weapon.delay > 0) {
                delay = weapon.delay;
            }
        }
        return gear.lastRangedMs + delay <= nowMs;
    }

    /**
     * Ammo the character carries for its bow / gun / crossbow: all stacks of {@code PLAYER_AMMO_ID}.
     * -1 = no such ranged weapon (not a ranged character); 0 = out of ammo.
     */
    public static int ammoCount(World world, Player gear) {
        Item weapon = RangedGear.shooter(items(world), gear);
        if (weapon == null) {
            return -1;
        }
        // Every carried arrow / bullet that fits the weapon: PLAYER_AMMO_ID names one entry, but the
        // quiver often holds several kinds, and a stale or unset id must not read as empty.
        int wantSub = RangedGear.ammoSubclass(items(world), weapon);
        int n = 0;
        for (Item it : gear.items.values()) {
            if (it == null || it.count <= 0 || (it.bag == 0 && it.slot == Player.EQUIPMENT_SLOT_RANGED)) {
                continue;
            }
            if (RangedGear.isProjectile(items(world), it, wantSub)) {
                n += it.count;
            }
        }
        return n;
    }

    private static ItemCatalog items(World world) {
        return world == null ? null : world.objectMgr;
    }
}
