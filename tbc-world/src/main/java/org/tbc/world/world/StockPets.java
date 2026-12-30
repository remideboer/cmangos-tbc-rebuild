package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.MotionMaster;
import org.tbc.world.combat.Combat;
import org.tbc.world.combat.Helpless;
import org.tbc.world.combat.MeleeReach;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.KeepingStep;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Speeds;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.PetCare;
import org.tbc.world.spell.PetScaling;
import org.tbc.world.spell.PetSpells;
import org.tbc.world.session.PetHandler;
import org.tbc.world.spell.PetBodies;
import org.tbc.world.spell.PlayerSummons;
import org.tbc.world.spell.SpellCastTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * PetAI::UpdateAI for the demon of a warlock and the beast of a hunter: it follows, picks its enemy by its stance,
 * walks up to it, and casts what stands on automatic. Companions have an AI of their own.
 *
 * <p>Changes when: a pet follows, chooses its enemy or casts by itself in another way.
 * <p>Works with: {@link Pet} (its stance, orders and spells), {@link PetCombat} (carries out blows and spells),
 * {@link MotionMaster} (moves it), {@link Relations} (whom it may attack), {@link PetCare} (the mood of a beast).
 */
public final class StockPets {
    private static final float FOLLOW_DISTANCE = 1.5f;
    /** A pet that was called back fights again once it is this near. PET_FOLLOW_DIST * 2. */
    private static final float BACK = 2f;
    private static final float HELP_RANGE = 50f;
    private static final float SIGHT = 20f;
    /** The imp and the Water Elemental fight from a distance and never with their hands. */
    private static final Set<Integer> CASTERS = Set.of(416, PlayerSummons.WATER_ELEMENTAL);
    private static final float CASTER_DISTANCE = 25f;
    private static final int POWER_MANA = 0;
    private static final int POWER_FOCUS = 2;
    private static final int REGEN_MS = 2_000;
    private static final int MANA_PAUSE_MS = 5_000;
    private static final int FOCUS_PER_REGEN = 12;
    private static final float HEALTH_PER_REGEN = 0.13f;
    private static final int CLASS_WARLOCK = 9;
    private static final int STAT_INTELLECT = 3;
    private static final int STAT_SPIRIT = 4;
    /** Spell::CheckCast: the pet is stunned, confused or feared. */
    private static final int SPELL_FAILED_STUNNED = 0x67;

    private StockPets() {
    }

    static void tick(World world, GameMap map, Player owner, Pet pet, Creature body, int diff) {
        pet.alive = true;
        if (pet.petType == Pet.SUMMON_PET && body.level != owner.level) {
            world.spells.rules.pets.apply(world.spells, body, pet, owner.level);
            Broadcaster.fields(map, body, UpdateFields.UNIT_FIELD_LEVEL, UpdateFields.UNIT_FIELD_MAXHEALTH,
                    UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_POWER1);
        }
        int[] changed = PetScaling.refresh(owner, pet, body,
                world.spells.rules.petPassives.refresh(world.spells, owner, pet, body));
        if (changed.length > 0) {
            Broadcaster.fields(map, body, changed);
        }
        regenerate(world, map, owner, pet, body, diff);
        if (pet.petType == Pet.HUNTER_PET && feels(world, map, owner, pet, body, world.spells.rules.petCare.step(
                world.spells, owner, pet, body, diff))) {
            return;
        }
        if (pet.retreating && body.distance2d(owner) <= BACK) {
            pet.retreating = false;
        }
        Creature foe = foe(world, map, owner, pet, body);
        body.inCombat = foe != null;
        body.victim = foe == null ? 0 : foe.guid;
        if (casting(world, map, owner, pet, body)) {
            return;
        }
        PlayerGuardians.act(world, map, pet, body, foe);
        if (foe != null && body.casting == null) {
            use(world, map, owner, pet, body, foe);
        }
        // CMaNGOS PossessedAI: a creature that the player moves does not choose anything itself.
        boolean steered = owner.charms.steers(body.guid);
        if (body.casting == null && !pet.retreating && !steered) {
            help(world, map, owner, pet, body);
        }
        if (!steered) {
            walk(world, map, owner, pet, body, foe, diff);
        }
        body.meleeCooldownMs = Math.max(0, body.meleeCooldownMs - diff);
        if (foe != null && body.casting == null && !CASTERS.contains(body.entry) && body.meleeCooldownMs == 0) {
            if (MeleeReach.canReachWithMeleeAttack(body, foe) && MeleeReach.hasMeleeFacing(body, foe)) {
                PetCombat.melee(world, owner, pet, foe);
            } else {
                body.meleeCooldownMs = Combat.SWING_ERROR_RETRY_MS;
            }
        }
    }

    /** Shows what changed between a beast and its hunter. True: it left. */
    static boolean feels(World world, GameMap map, Player owner, Pet pet, Creature body, PetCare.Mood mood) {
        body.mood = PetCare.strength(body);
        if (mood == PetCare.Mood.GONE) {
            Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_BROKEN, new byte[0]);
            gone(world, owner, body);
            return true;
        }
        if (mood == PetCare.Mood.ANGRY) {
            Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_SPELLS, PetHandler.encodeBarPublic(pet));
        }
        if (mood != PetCare.Mood.SAME) {
            Broadcaster.fields(map, body, UpdateFields.UNIT_FIELD_POWER5, UpdateFields.UNIT_FIELD_BYTES_1,
                    UpdateFields.UNIT_TRAINING_POINTS);
        }
        return false;
    }

    /** What it fights: the enemy it was sent to, else by stance the one of its owner, or whoever comes near. */
    private static Creature foe(World world, GameMap map, Player owner, Pet pet, Creature body) {
        Creature now = map.creatures.get(pet.victim);
        if (now != null && now.alive() && !now.evading && Relations.canAttack(body, now, world.factions)) {
            return now;
        }
        pet.victim = 0;
        pet.opener = 0;
        if (pet.retreating || pet.reactState == PetHandler.REACT_PASSIVE || owner.charms.steers(body.guid)) {
            return null;
        }
        Creature next = null;
        if (pet.commandState != PetHandler.COMMAND_STAY && owner.inCombat) {
            next = map.creatures.get(owner.victim);
        }
        if (next == null || !next.alive() || next.evading || !Relations.canAttack(body, next, world.factions)) {
            next = map.nearbyCreatures(body, HELP_RANGE).stream()
                    .filter(c -> c.alive() && !c.evading && !c.playsDead && c.inCombat && (c.victim == body.guid
                            || c.victim == owner.guid && pet.commandState != PetHandler.COMMAND_STAY))
                    .min(Comparator.comparingDouble(body::distance2d)).orElse(null);
        }
        if (next == null && pet.reactState == PetHandler.REACT_AGGRESSIVE) {
            next = map.nearbyCreatures(body, SIGHT).stream()
                    .filter(c -> c.alive() && Relations.canAttackOnSight(body, c, world.factions)
                            && world.surfaces().lineOfSight().canEngage(body, c))
                    .min(Comparator.comparingDouble(body::distance2d)).orElse(null);
        }
        pet.victim = next == null ? 0 : next.guid;
        return next;
    }

    private static void walk(World world, GameMap map, Player owner, Pet pet, Creature body, Creature foe, int diff) {
        boolean stays = foe == null && pet.commandState == PetHandler.COMMAND_STAY;
        Unit to = stays || body.casting != null ? null : foe != null ? foe : owner;
        MotionMaster motion = body.motion;
        if (to == null) {
            if (motion.type() == MotionMaster.CHASE) {
                CrowdControl.stand(world, map, body);
                motion.moveIdle();
            }
            return;
        }
        if (motion.type() != MotionMaster.CHASE || motion.target() != to) {
            motion.moveChase(to, to == owner ? FOLLOW_DISTANCE : CASTERS.contains(body.entry) ? CASTER_DISTANCE : -1f);
        }
        body.speeds.walkSpeed(owner.speeds.walkSpeed());
        body.keepsUpWith = to == owner ? owner.runSpeed() : 0f;
        motion.chaseSpeed(to == owner && KeepingStep.moves(owner)
                ? KeepingStep.speed(owner, KeepingStep.pace(owner), (float) body.distance2d(owner) - FOLLOW_DISTANCE)
                : Speeds.BASE_RUN_SPEED);
        float x = body.x;
        float y = body.y;
        motion.bindNavigation(world.pathFinder(), world.surfaces().lineOfSight());
        byte[] spline = motion.update(body, diff, world.surfaces());
        map.reindex(body, x, y);
        if (spline != null) {
            Broadcaster.nearby(map, body, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, spline);
        }
    }

    /** The spell it was told to cast first, then what stands on automatic. */
    private static void use(World world, GameMap map, Player owner, Pet pet, Creature body, Creature foe) {
        if (pet.opener != 0) {
            int result = check(world, body, foe, pet, pet.opener);
            if (result != SpellEngine.SPELL_FAILED_OUT_OF_RANGE) {
                int spell = pet.opener;
                pet.opener = 0;
                if (result == 0) {
                    start(world, map, owner, pet, body, SpellCastTargets.unit(foe.guid), spell);
                }
            }
            return;
        }
        for (int packed : pet.actionBar) {
            int spell = packed & 0xFFFFFF;
            if (packed >>> 24 == PetHandler.ACT_ENABLED && pet.spells.contains(spell) && forEnemies(world, spell)
                    && !foe.hasAura(spell) && check(world, body, foe, pet, spell) == 0) {
                start(world, map, owner, pet, body, SpellCastTargets.unit(foe.guid), spell);
                return;
            }
        }
    }

    /** PetAI::PickSpellWithTarget: a buff on automatic goes to itself, its owner and the group of its owner. */
    private static void help(World world, GameMap map, Player owner, Pet pet, Creature body) {
        for (int packed : pet.actionBar) {
            int spell = packed & 0xFFFFFF;
            if (packed >>> 24 != PetHandler.ACT_ENABLED || !pet.spells.contains(spell) || !isBuff(world, spell)
                    || body.inCombat && world.spells.rules.auraTargets.onlyInPeace(spell)) {
                continue;
            }
            for (Unit friend : world.spells.rules.auraTargets.onlyCaster(spell) ? List.of(body) : friends(owner, body)) {
                if (friend.alive() && !friend.hasAura(spell)
                        && world.spells.rules.stacking.improves(world.spells, body, friend, world.spells.catalog.info(spell))
                        && check(world, body, friend, pet, spell) == 0) {
                    start(world, map, owner, pet, body, friend == body ? new SpellCastTargets()
                            : SpellCastTargets.unit(friend.guid), spell);
                    return;
                }
            }
        }
    }

    private static List<Unit> friends(Player owner, Creature body) {
        List<Unit> found = new ArrayList<>(List.of(body, owner));
        if (owner.group != null) {
            owner.group.members.stream().filter(member -> member != owner && member.mapId == owner.mapId)
                    .forEach(found::add);
        }
        return found;
    }

    private static boolean isBuff(World world, int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        return sp != null && (sp.effect() == SpellEngine.EFFECT_APPLY_AURA
                || sp.effect() == SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY) && world.spells.rules.auraTargets.positive(spell);
    }

    private static boolean forEnemies(World world, int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        return sp != null && (sp.effect() == SpellEngine.EFFECT_SCHOOL_DAMAGE || sp.effect() == SpellEngine.EFFECT_THREAT
                || !world.spells.rules.auraTargets.positive(spell));
    }

    /** A spell on the bar of the pet, clicked by its owner: at once, or as soon as it is near enough. A refusal is shown. */
    public static void order(World world, Player owner, Creature body, int spell, SpellCastTargets targets) {
        GameMap map = world.map(owner.mapId, owner.instanceId);
        Pet pet = owner.pet;
        Unit target = targets.unitGuid == 0 ? body : world.maps.unitByGuid(map, targets.unitGuid);
        if (target == null) {
            return;
        }
        int result = check(world, body, target, pet, spell);
        if (!pet.possessed && target instanceof Creature foe && foe != body && Relations.canAttackNow(body, foe, world.factions)) {
            pet.retreating = false;
            pet.victim = foe.guid;
            if (result == SpellEngine.SPELL_FAILED_OUT_OF_RANGE) {
                pet.opener = spell;
                return;
            }
        }
        if (result == 0) {
            start(world, map, owner, pet, body, targets, spell);
        } else {
            WowBuffer b = new WowBuffer(5);
            b.putU32(spell);
            b.putU8(result);
            Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_CAST_FAILED, b.array());
        }
    }

    private static int check(World world, Creature body, Unit target, Pet pet, int spell) {
        if (Helpless.is(body)) {
            return SPELL_FAILED_STUNNED;
        }
        if (body.casting != null || world.nowMs() < Math.max(pet.globalUntilMs, pet.readyAt.getOrDefault(spell, 0L))) {
            return SpellEngine.SPELL_FAILED_NOT_READY;
        }
        SpellInfo sp = world.spells.catalog.info(spell);
        if (cost(world, body, sp) > body.getInt(UpdateFields.UNIT_FIELD_POWER1 + sp.powerType())) {
            return SpellEngine.SPELL_FAILED_NO_POWER;
        }
        if (NpcCastCheck.prevented(world, body, spell)) {
            return SpellEngine.SPELL_FAILED_INTERRUPTED;
        }
        return target == body || NpcCastCheck.reaches(world, body, target, spell)
                && world.surfaces().lineOfSight().canEngage(body, target) ? 0 : SpellEngine.SPELL_FAILED_OUT_OF_RANGE;
    }

    private static int cost(World world, Creature body, SpellInfo sp) {
        int all = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + sp.powerType());
        return all <= 0 ? 0 : world.spells.rules.npc.manaCost(sp, body.level, all);
    }

    private static void start(World world, GameMap map, Player owner, Pet pet, Creature body, SpellCastTargets targets,
            int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        pet.globalUntilMs = world.nowMs() + sp.gcdMs();
        if (sp.castTimeMs() <= 0) {
            finish(world, map, owner, pet, body, targets, spell, true);
            return;
        }
        CrowdControl.stand(world, map, body);
        body.motion.moveIdle();
        NpcCastBar.start(world, map, body, targets.unitGuid == 0 ? null : world.maps.unitByGuid(map, targets.unitGuid), spell,
                sp.castTimeMs());
    }

    /** @return true while it stands behind its cast bar */
    private static boolean casting(World world, GameMap map, Player owner, Pet pet, Creature body) {
        Creature.Casting cast = body.casting;
        if (cast == null) {
            body.castInterrupted = false;
            return false;
        }
        Unit target = cast.target() == 0 ? body : world.maps.unitByGuid(map, cast.target());
        boolean broken = body.castInterrupted || target == null || !target.alive() || pet.retreating
                || NpcCastCheck.prevented(world, body, cast.spell());
        body.castInterrupted = false;
        if (broken) {
            NpcCastBar.stop(world, map, body);
            return false;
        }
        if (world.nowMs() < cast.untilMs()) {
            return true;
        }
        if (NpcCastCheck.finish(world, body, target, cast.spell()) != EventAi.CastResult.OK) {
            NpcCastBar.stop(world, map, body);
            return false;
        }
        body.casting = null;
        finish(world, map, owner, pet, body, target == body ? new SpellCastTargets()
                : SpellCastTargets.unit(target.guid), cast.spell(), false);
        return false;
    }

    private static void finish(World world, GameMap map, Player owner, Pet pet, Creature body, SpellCastTargets targets,
            int spell, boolean instant) {
        SpellInfo sp = world.spells.catalog.info(spell);
        if (!isBuff(world, spell)) {
            world.spells.rules.petSpells.attacks(world.spells, body, (op, payload) -> Broadcaster.nearby(map, body,
                    GameMap.VISIBILITY, op, payload));
        }
        world.spells.rules.petSpells.used(world.spells, owner, pet, spell);
        int field = UpdateFields.UNIT_FIELD_POWER1 + sp.powerType();
        int cost = cost(world, body, sp);
        if (cost > 0) {
            body.setInt(field, Math.max(0, body.getInt(field) - cost));
            body.manaPauseMs = MANA_PAUSE_MS;
            Broadcaster.fields(map, body, field);
        }
        // Growl and Torment have no cooldown of their own, only the one of their category.
        int recovery = Math.max(sp.recoveryMs(), world.spells.categories.categoryRecoveryMs(spell));
        if (recovery > 0) {
            pet.readyAt.put(spell, world.nowMs() + recovery);
            WowBuffer b = new WowBuffer(17);
            b.putU64(body.guid);
            b.putU8(0);
            b.putU32(spell);
            b.putU32(recovery);
            if (pet == owner.pet) {
                Broadcaster.toPlayer(owner, Opcodes.SMSG_SPELL_COOLDOWN, b.array());
            }
        }
        if (body.guardian && world.spells.rules.area.covers(spell)) {
            CreatureCasts.aimed(world, map, body, body, spell, targets);
        } else if (instant) {
            PetCombat.cast(world, owner, pet, spell, targets);
        } else {
            PetCombat.land(world, owner, pet, spell, targets);
        }
    }

    /** Creature::RegenerateHealth and RegeneratePower for a pet. */
    private static void regenerate(World world, GameMap map, Player owner, Pet pet, Creature body, int diff) {
        body.manaPauseMs = Math.max(0, body.manaPauseMs - diff);
        body.manaRegenMs += diff;
        if (body.manaRegenMs < REGEN_MS) {
            return;
        }
        body.manaRegenMs -= REGEN_MS;
        int health = body.health();
        if (!body.inCombat && health < body.maxHealth()) {
            body.setHealth(Math.min(body.maxHealth(), health + (int) (body.maxHealth() * HEALTH_PER_REGEN)));
            Broadcaster.fields(map, body, UpdateFields.UNIT_FIELD_HEALTH);
        }
        int intellect = body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_INTELLECT);
        int mana = body.manaPauseMs > 0 ? 0 : (int) (Math.sqrt(intellect) * world.objectMgr.levelStats.manaRegenPerSpirit(
                CLASS_WARLOCK, body.level, body.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAT_SPIRIT)) * REGEN_MS / 5_000);
        gain(map, body, POWER_MANA, mana + PetScaling.manaPerFive(owner, pet) * REGEN_MS / 5_000);
        gain(map, body, POWER_FOCUS, (int) (FOCUS_PER_REGEN * body.regeneration.powerRegenPctMultiplier(POWER_FOCUS)));
    }

    private static void gain(GameMap map, Creature body, int power, int amount) {
        int field = UpdateFields.UNIT_FIELD_POWER1 + power;
        int now = body.getInt(field);
        int all = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1 + power);
        if (amount > 0 && now < all) {
            body.setInt(field, Math.min(all, now + amount));
            Broadcaster.fields(map, body, field);
        }
    }

    /**
     * What its own update cannot see. Its owner went to another map to another copy of the same dungeon, or out of
     * sight: it comes along, as it does after login. It died: a demon is gone at once, a beast waits to be revived.
     */
    public static void attend(World world, Player owner) {
        if (owner != null) {
            Enslaved.attend(world, owner);
            if (owner.pet != null && owner.pet.enslaved) {
                return;
            }
        }
        Pet pet = owner == null ? null : owner.ownPet();
        if (pet != null && pet.returns && owner.alive() && !owner.teleportPending) {
            world.spells.bindEffectMap(world.map(owner.mapId, owner.instanceId));
            PetBodies.comeBack(world.spells, owner);
        }
        Creature body = bodyOf(owner);
        if (body == null || owner.teleportPending) {
            return;
        }
        if (!body.alive()) {
            if (pet.alive && pet.petType == Pet.HUNTER_PET) {
                PetCare.died(body);
                Broadcaster.fields(world.map(owner.mapId, owner.instanceId), body, UpdateFields.UNIT_FIELD_POWER5);
            }
            pet.alive = false;
            pet.victim = 0;
            body.casting = null;
            if (pet.petType != Pet.HUNTER_PET) {
                gone(world, owner, body);
            }
            return;
        }
        GameMap here = world.map(owner.mapId, owner.instanceId);
        if (here.creatures.get(body.guid) == body) {
            if (body.distance2d(owner) > GameMap.VISIBILITY && !owner.charms.steers(body.guid)) {
                place(world, here, here, owner, body);
            }
            return;
        }
        for (GameMap there : world.maps.all()) {
            if (there.creatures.get(body.guid) == body) {
                place(world, there, here, owner, body);
                return;
            }
        }
    }

    /** Logging out: it does not stay behind. */
    public static void leaveWorld(World world, Player owner) {
        PlayerGuardians.leaveWorld(world, owner);
        if (owner.pet != null && owner.pet.enslaved) {
            Enslaved.free(world, owner);
        }
        putAway(world, owner);
    }

    /**
     * A creature under control takes the place on the bar: the own beast or demon waits until that is over.
     */
    static void stepAside(World world, Player owner) {
        Pet pet = owner.pet;
        if (pet == null || pet.untilMs > 0 || pet.petType != Pet.HUNTER_PET && !owner.demons.containsValue(pet)) {
            return;
        }
        putAway(world, owner);
        owner.waitingPet = pet;
        owner.pet = null;
    }

    /** Its body leaves the world, and it is there again when its owner comes back. */
    public static void putAway(World world, Player owner) {
        Creature body = bodyOf(owner);
        if (body == null) {
            return;
        }
        for (GameMap map : world.maps.all()) {
            if (map.creatures.get(body.guid) == body) {
                vanish(map, body);
                Pet pet = owner.controlledPet();
                pet.remember();
                pet.returns = body.alive() && pet.untilMs == 0;
                pet.summoned = false;
                return;
            }
        }
    }

    static Creature bodyOf(Player owner) {
        return PetSpells.bodyOf(owner);
    }

    private static void place(World world, GameMap from, GameMap to, Player owner, Creature body) {
        vanish(from, body);
        owner.controlledPet().victim = 0;
        body.casting = null;
        body.motion.moveIdle();
        body.mapId = owner.mapId;
        body.relocate(owner.x, owner.y, owner.z, owner.o);
        to.add(body);
        world.updateObjectVisibility(body);
    }

    static void vanish(GameMap map, Creature body) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(body.guid);
        for (Player p : map.players.values()) {
            if (p.session != null) {
                p.session.destroyObject(body.guid, b.array());
            }
        }
        map.remove(body);
    }

    /** A companion comes: a creature under control goes free, the own pet stays. */
    public static void letGo(World world, Player owner) {
        if (owner.pet != null && owner.pet.enslaved) {
            Enslaved.free(world, owner);
        }
    }

    /** The Dismiss button of a demon, or a beast that its hunter abandons. */
    public static void dismiss(World world, Player owner) {
        if (owner.pet != null && owner.pet.enslaved) {
            Enslaved.free(world, owner);
            return;
        }
        Creature body = bodyOf(owner);
        if (body != null) {
            gone(world, owner, body);
        }
    }

    /** Pet::Unsummon of a demon that died or is sent away. */
    private static void gone(World world, Player owner, Creature body) {
        world.maps.all().stream().filter(m -> m.creatures.get(body.guid) == body).toList().forEach(m -> vanish(m, body));
        owner.setOwnPet(null);
        owner.setGuid(UpdateFields.UNIT_FIELD_SUMMON, 0);
        owner.setControllingPet(false);
        Broadcaster.toPlayer(owner, Opcodes.SMSG_PET_SPELLS, new byte[8]);
        Broadcaster.ownValues(owner, UpdateFields.UNIT_FIELD_SUMMON, UpdateFields.UNIT_FIELD_SUMMON + 1,
                UpdateFields.PLAYER_FIELD_BYTES);
    }
}
