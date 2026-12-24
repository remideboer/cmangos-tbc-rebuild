package org.tbc.world.combat;

import java.util.Map;
import java.util.function.BiConsumer;

import org.tbc.common.WowBuffer;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.MeleeAbility;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Broadcaster;
import org.tbc.world.world.World;

/**
 * Spell 75 Auto Shot. CMaNGOS {@code CURRENT_AUTOREPEAT_SPELL}: a ranged swing while a bow,
 * gun, or crossbow has compatible ammo and the target is between 5 and 35 yards.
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
    /** ItemPrototype.h INVTYPE_AMMO. Spell GO projectile visual. */
    private static final int INVTYPE_AMMO = 24;
    /** CMaNGOS WriteAmmoToPacket fallbacks when the ammo template has no display. */
    private static final int AMMO_DISPLAY_ARROW = 5996;
    private static final int AMMO_DISPLAY_BULLET = 5998;
    private static final int CAST_FLAG_AMMO = 0x20;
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

    /**
     * Arm the repeat and tell the client the toggle landed. The seeded 1-point school hit is not applied.
     * @return true when this cast was Auto Shot
     */
    public static boolean begin(SpellEngine engine, Player caster, GameMap map, SpellEngine.SpellInfo sp,
            int castCount, SpellCastTargets targets, BiConsumer<Integer, byte[]> send, Runnable onFinished) {
        if (engine == null || caster == null || sp == null || !isAutoShot(sp.id())) {
            return false;
        }
        engine.armAutoRepeat(caster.guid);
        long guid = targets == null ? 0L : targets.unitGuid;
        caster.autoShotTarget = guid;
        caster.lastRangedMs = 0L;
        if (guid != 0L) {
            caster.victim = guid;
            caster.setGuid(UpdateFields.UNIT_FIELD_TARGET, guid);
        }
        setSheath(map, caster, SHEATH_RANGED, send);
        if (guid != 0L) {
            SpellCastTargets shot = targets == null ? new SpellCastTargets() : targets;
            int[] ammo = ammoVisual((World) null, caster);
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
        Item weapon = rangedWeapon(world, gear);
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
        Player player = world.playerByGuid(guid);
        if (player != null && player.alive()) {
            return player;
        }
        return null;
    }

    /** Holds a bow, gun or crossbow, with or without ammunition. */
    public static boolean shootsAmmo(World world, Player gear) {
        return rangedWeapon(world, gear) != null;
    }

    /** Bow, gun, or crossbow plus at least one matching arrow or bullet. */
    public static boolean canShoot(World world, Player gear) {
        return rangedWeapon(world, gear) != null && ammoStack(world, gear) != null;
    }

    /**
     * A hunter companion keeps arrows or bullets in a bag without {@code PLAYER_AMMO_ID}.
     * Point the ammo slot at a stack that matches the ranged weapon.
     */
    public static void equipCarriedAmmo(World world, Player gear) {
        if (gear == null || rangedWeapon(world, gear) == null || ammoStack(world, gear) != null) {
            return;
        }
        int wantSub = ammoSubclass(world, rangedWeapon(world, gear));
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
     * One ranged swing when auto-repeat is armed. No weapon or no ammo clears the repeat.
     * Outside 5–35 yards the repeat stays and nothing is spent.
     */
    public static boolean tick(World world, Player gear, Unit from, Unit target, Player credit,
            BiConsumer<Integer, byte[]> send) {
        if (world == null || gear == null || !world.spells.hasAutoRepeat(gear.guid)) {
            return false;
        }
        if (!canShoot(world, gear)) {
            stop(world, gear, from, send);
            return false;
        }
        if (target == null) {
            target = resolveTarget(world, gear);
        }
        if (target == null || !target.alive() || !inBand(from, target)) {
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
        if (!canShoot(world, gear) || !inBand(from, target) || !timerReady(gear, world.nowMs())) {
            return false;
        }
        if (from instanceof Creature shooter) {
            // Before the pull: the creature's AttackStart must not put the shooter in melee.
            shooter.rangedAutoShot = true;
        }
        Item weapon = rangedWeapon(world, gear);
        int damage = Armor.reduce(from, target, weaponDamage(world, gear, weapon));
        boolean crit = MeleeAbility.rangedCrit(world.spells, gear, target);
        damage = crit ? CritRules.damage(from, target, damage, 2f, CritRules.Blow.RANGED, 1) : damage;
        int before = target.health();
        int dealt = Math.min(before, damage);
        target.setHealth(before - dealt);
        gear.lastRangedMs = world.nowMs();
        consumeOneAmmo(world, gear, send);
        if (target instanceof Creature creature && credit != null) {
            if (creature.alive() && dealt > 0) {
                pull(world, from, creature, credit, dealt);
            } else if (!creature.alive()) {
                world.onCreatureKilled(credit, creature);
            }
        }
        setSheath(world, from, SHEATH_RANGED, send);
        publishShot(world, gear, from, target, dealt, crit, send);
        if (crit) {
            gear.reactives.landedCrit(world.nowMs());
        }
        if (!canShoot(world, gear)) {
            stop(world, gear, from, send);
        }
        return true;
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
        if (Combat.canReachWithMeleeAttack(hunter, creature)) {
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
            byte[] stop = world.combat.encodeAttackStop(hunter.guid, creature.guid, false);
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
    private static void publishShot(World world, Player gear, Unit from, Unit target, int dealt, boolean crit,
            BiConsumer<Integer, byte[]> send) {
        SpellEngine.SpellInfo shot = world.spells.info(SPELL_ID);
        if (shot == null) {
            return;
        }
        GameMap map = world.map(gear.mapId, gear.instanceId);
        BiConsumer<Integer, byte[]> fan = Broadcaster.messageToSetSink(map, from, target, GameMap.VISIBILITY, send);
        SpellCastTargets targets = new SpellCastTargets();
        targets.mask = SpellCastTargets.UNIT;
        targets.unitGuid = target.guid;
        int[] ammo = ammoVisual(world, gear);
        fan.accept(Opcodes.SMSG_SPELL_START,
                encodeShotStart(from.guid, shot.id(), 0, targets, ammo[0], ammo[1]));
        fan.accept(Opcodes.SMSG_SPELL_GO, encodeShotGo(from.guid, target.guid, shot.id(), world.nowMs(), targets,
                ammo[0], ammo[1]));
        fan.accept(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG,
                MeleeAbility.encodeDamageLog(target.guid, from.guid, shot, dealt, crit));
        var hp = UpdateBuilder.maybeCompress(UpdateBuilder.values(target, UpdateFields.UNIT_FIELD_HEALTH));
        fan.accept(hp.opcode(), hp.payload());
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

    private static byte[] encodeShotGo(long caster, long target, int spellId, long nowMs, SpellCastTargets targets,
            int ammoDisplay, int ammoInvType) {
        WowBuffer b = new WowBuffer(96);
        b.putPackedGuid(caster);
        b.putPackedGuid(caster);
        b.putU32(spellId);
        b.putU16(SpellEngine.CAST_FLAG_UNKNOWN9 | CAST_FLAG_AMMO);
        b.putU32((int) nowMs);
        b.putU8(1);
        b.putU64(target);
        b.putU8(0);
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

    private static int[] ammoVisual(World world, Player gear) {
        Item stack = ammoStack(world, gear);
        int display = stack != null && ammoSubclass(world, rangedWeapon(world, gear)) == SUBCLASS_BULLET
                ? AMMO_DISPLAY_BULLET : AMMO_DISPLAY_ARROW;
        int inv = INVTYPE_AMMO;
        if (stack != null && world != null && world.objectMgr != null) {
            ItemTemplate t = world.objectMgr.item(stack.entry);
            if (t != null) {
                if (t.displayId != 0) {
                    display = t.displayId;
                }
                if (t.inventoryType != 0) {
                    inv = t.inventoryType;
                }
            }
        }
        return new int[]{display, inv};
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

    /** Player::CalculateMinMaxDamage(RANGED_ATTACK): the weapon, and per second of its speed the arrow and attack power. */
    private static int weaponDamage(World world, Player gear, Item weapon) {
        float min = weapon.dmgMin;
        float max = weapon.dmgMax;
        if (max <= 0f && world.objectMgr != null) {
            ItemTemplate t = world.objectMgr.item(weapon.entry);
            if (t != null) {
                min = t.dmgMin[0];
                max = t.dmgMax[0];
            }
        }
        float seconds = (weapon.delay > 0 ? weapon.delay : 2000) / 1000f;
        float perSecond = gear.totalRangedAttackPowerValue() / 14f;
        ItemTemplate ammo = world.objectMgr == null ? null
                : world.objectMgr.item(gear.getInt(UpdateFields.PLAYER_AMMO_ID));
        if (ammo != null) {
            perSecond += (ammo.dmgMin[0] + ammo.dmgMax[0]) / 2f;
        }
        int avg = Math.round((min + Math.max(min, max)) / 2f + perSecond * seconds)
                + gear.gear.weaponDamage(Player.EQUIPMENT_SLOT_RANGED);
        return Math.max(1, avg);
    }

    /**
     * Ammo the character carries for its bow / gun / crossbow: all stacks of {@code PLAYER_AMMO_ID}.
     * -1 = no such ranged weapon (not a ranged character); 0 = out of ammo.
     */
    public static int ammoCount(World world, Player gear) {
        Item weapon = rangedWeapon(world, gear);
        if (weapon == null) {
            return -1;
        }
        // Every carried arrow / bullet that fits the weapon: PLAYER_AMMO_ID names one entry, but the
        // quiver often holds several kinds, and a stale or unset id must not read as empty.
        int wantSub = ammoSubclass(world, weapon);
        int n = 0;
        for (Item it : gear.items.values()) {
            if (it == null || it.count <= 0 || (it.bag == 0 && it.slot == Player.EQUIPMENT_SLOT_RANGED)) {
                continue;
            }
            if (isProjectile(world, it, wantSub)) {
                n += it.count;
            }
        }
        return n;
    }

    private static boolean isProjectile(World world, Item it, int wantSub) {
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
        return clazz == ITEM_CLASS_PROJECTILE && sub == wantSub;
    }

    private static Item rangedWeapon(World world, Player gear) {
        if (gear == null) {
            return null;
        }
        Item weapon = gear.itemAt(0, Player.EQUIPMENT_SLOT_RANGED);
        if (weapon == null) {
            return null;
        }
        int clazz = weapon.itemClass;
        int sub = weapon.subClass;
        if (world != null && world.objectMgr != null) {
            ItemTemplate t = world.objectMgr.item(weapon.entry);
            if (t != null) {
                if (clazz == 0) {
                    clazz = t.itemClass;
                }
                if (sub == 0) {
                    sub = t.subClass;
                }
            }
        }
        if (clazz != Player.ITEM_CLASS_WEAPON) {
            return null;
        }
        if (sub != SUBCLASS_BOW && sub != SUBCLASS_GUN && sub != SUBCLASS_CROSSBOW) {
            return null;
        }
        return weapon;
    }

    private static Item ammoStack(World world, Player gear) {
        int ammoId = gear.getInt(UpdateFields.PLAYER_AMMO_ID);
        if (ammoId <= 0) {
            return null;
        }
        Item weapon = rangedWeapon(world, gear);
        if (weapon == null) {
            return null;
        }
        int wantSub = ammoSubclass(world, weapon);
        for (Item it : gear.items.values()) {
            if (it == null || it.entry != ammoId || it.count <= 0) {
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
            if (clazz == ITEM_CLASS_PROJECTILE && sub == wantSub) {
                return it;
            }
        }
        return null;
    }

    private static int ammoSubclass(World world, Item weapon) {
        int sub = weapon.subClass;
        if (sub == 0 && world != null && world.objectMgr != null) {
            ItemTemplate t = world.objectMgr.item(weapon.entry);
            if (t != null) {
                sub = t.subClass;
            }
        }
        return sub == SUBCLASS_GUN ? SUBCLASS_BULLET : SUBCLASS_ARROW;
    }

    private static void consumeOneAmmo(World world, Player gear, BiConsumer<Integer, byte[]> send) {
        Item stack = ammoStack(world, gear);
        if (stack == null) {
            return;
        }
        stack.count--;
        if (stack.count <= 0) {
            Integer key = null;
            for (Map.Entry<Integer, Item> e : gear.items.entrySet()) {
                if (e.getValue() == stack) {
                    key = e.getKey();
                    break;
                }
            }
            if (key != null) {
                gear.items.remove(key);
            }
            publishAmmoGone(gear, stack, send);
            return;
        }
        if (send != null) {
            var upd = UpdateBuilder.maybeCompress(
                    UpdateBuilder.valuesItem(stack, UpdateFields.ITEM_FIELD_STACK_COUNT));
            send.accept(upd.opcode(), upd.payload());
        }
    }

    /** Bag icon drops by one. The last round clears the slot the client is showing. */
    private static void publishAmmoGone(Player gear, Item stack, BiConsumer<Integer, byte[]> send) {
        if (send == null) {
            return;
        }
        WowBuffer gone = new WowBuffer(8);
        gone.putU64(UpdateBuilder.itemGuid(stack));
        send.accept(Opcodes.SMSG_DESTROY_OBJECT, gone.array());
        if (stack.bag == 0) {
            int field = UpdateFields.PLAYER_FIELD_INV_SLOT_HEAD + stack.slot * 2;
            gear.setGuid(field, 0L);
            var slot = UpdateBuilder.maybeCompress(UpdateBuilder.values(gear, field, field + 1));
            send.accept(slot.opcode(), slot.payload());
            return;
        }
        Item holder = gear.itemAt(0, stack.bag);
        if (holder == null) {
            return;
        }
        int field = UpdateFields.CONTAINER_FIELD_SLOT_1 + stack.slot * 2;
        var slot = UpdateBuilder.maybeCompress(UpdateBuilder.valuesItemGuid(holder, field, 0L));
        send.accept(slot.opcode(), slot.payload());
    }
}
