package org.tbc.world.spell;

import org.tbc.world.ai.FactorySelector;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ObjectMgr;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.PetEffects;
import org.tbc.world.spell.effects.SummonEffects;
import org.tbc.world.world.World;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * Makes the creature on the map that stands for a pet, guardian or totem, with a number of its own and the marks of
 * its owner, so that the client can show and target it (CMaNGOS Pet::SetOwnerGuid, Totem::Create).
 *
 * <p>Changes when: such a creature has to be made or marked in another way.
 * <p>Works with: {@code PetEffects}, {@link PlayerSummons} and {@link HunterTame} (summon with it), {@link Pet} (what
 * the creature stands for), {@link Guid} (its number), {@link FactorySelector} (its AI).
 */
public final class PetBodies {
    /** Stay above typical spawn lows so a summon GUID does not replace a continent creature. */
    private static final AtomicInteger PET_IDS = new AtomicInteger(10_000);
    private static final int MAX_SUMMONS = 10;
    /** Who leaves an NPC alone, leaves its pet alone too, and the other way round. */
    private static final int SHARED_FLAGS = Unit.UNIT_FLAG_IMMUNE_TO_PLAYER | Unit.UNIT_FLAG_IMMUNE_TO_NPC
            | Unit.UNIT_FLAG_PVP;
    private static final float SUMMON_DISTANCE = 2f;
    private static final float FOLLOW_DISTANCE = 1.5f;
    private static final AtomicInteger CREATURE_LOWS = new AtomicInteger(0x00F00000);

    private PetBodies() {
    }

    public static long nextPetGuid() {
        int petId = PET_IDS.getAndIncrement();
        return Guid.pet(petId, petId);
    }

    public static long nextCreatureGuid() {
        return Guid.HIGH_CREATURE | (CREATURE_LOWS.getAndIncrement() & 0xFFFFFFL);
    }

    /** Player::LoadPet: the pet that was out at the last logout. */
    public static void comeBack(SpellEngine engine, Player owner) {
        Pet pet = owner.ownPet();
        pet.returns = false;
        if (pet.petType == Pet.HUNTER_PET) {
            HunterTame.resummon(engine, owner);
        } else {
            placeWarlockPet(engine, owner, pet);
        }
    }

    /** PET_FOLLOW_ANGLE: at the left hand of its owner, not inside. */
    static void beside(Creature body, Player owner) {
        body.relocate(owner.x - FOLLOW_DISTANCE * (float) Math.sin(owner.o),
                owner.y + FOLLOW_DISTANCE * (float) Math.cos(owner.o), owner.z, owner.o);
    }

    public static void placeWarlockPet(SpellEngine engine, Player owner, Pet pet) {
        GameMap map = engine.effectMap;
        if (map == null || owner == null || pet == null) {
            return;
        }
        pet.level = owner.level;
        if (pet.untilMs == 0) {
            owner.demons.put(pet.entry, pet);
        }
        engine.rules.petSpells.born(engine, pet);
        placeControlled(map, engine.wiring().objectMgr(), null, owner, pet);
        Creature body = map.creatures.get(pet.guid);
        engine.rules.pets.apply(engine, body, pet, owner.level);
        pet.restore();
        engine.rules.petSpells.passives(engine, pet, pet.spells);
        beside(body, owner);
        map.reindex(body, owner.x, owner.y);
        engine.wiring().visibilityUpdater().accept(body);
        HunterTame.assignCurrent(owner, pet, owner.session == null ? null : owner.session::send);
    }

    /** Slice 18 dummy / command-summoned pet: HIGH_PET body with owner fields. */
    public static void placeControlled(World world, Player owner, Pet pet) {
        if (world == null || owner == null || pet == null) {
            return;
        }
        GameMap map = world.map(owner.mapId, owner.instanceId);
        placeControlled(map, world.objectMgr, world::updateObjectVisibility, owner, pet);
    }

    private static void placeControlled(GameMap map, ObjectMgr mgr, Consumer<Unit> visibility,
            Player owner, Pet pet) {
        if (map == null || owner == null || pet == null) {
            return;
        }
        if (pet.guid == 0) {
            pet.guid = nextPetGuid();
        }
        if (map.creatures.containsKey(pet.guid)) {
            Creature existing = map.creatures.get(pet.guid);
            if (existing.playerControlledPet || existing.pet) {
                pet.bindBody(existing);
                return;
            }
            pet.guid = nextPetGuid();
        }
        Creature body = body(map, mgr, owner, pet);
        owner.setGuid(UpdateFields.UNIT_FIELD_SUMMON, pet.guid);
        if (visibility != null) {
            visibility.accept(body);
        }
    }

    /** A body in the world that belongs to {@code owner}. The clients have not seen it yet. */
    static Creature body(GameMap map, ObjectMgr mgr, Player owner, Pet pet) {
        if (pet.guid == 0) {
            pet.guid = nextPetGuid();
        }
        named(mgr, pet);
        Creature body = new Creature();
        body.guid = pet.guid;
        body.pet = true;
        body.playerControlledPet = true;
        applyEntry(mgr, body, pet.entry, pet.name, owner.faction, Math.max(1, pet.level > 0 ? pet.level : owner.level));
        body.mapId = owner.mapId;
        body.relocate(owner.x, owner.y, owner.z, owner.o);
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner.guid);
        body.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, owner.guid);
        body.setInt(UpdateFields.UNIT_FIELD_PETNUMBER, Guid.petNumber(pet.guid));
        body.setInt(UpdateFields.UNIT_FIELD_PET_NAME_TIMESTAMP, pet.nameTimestamp);
        body.setInt(UpdateFields.UNIT_FIELD_FLAGS,
                body.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        FactorySelector.selectAI(body, null);
        map.add(body);
        pet.bindBody(body);
        return body;
    }

    /**
     * A demon that comes for the first time gets a name that it keeps. The client asks on and on for the name of a pet
     * that has none. It remembers names by pet number, and those start anew with the server: hence the new time.
     */
    static void named(ObjectMgr mgr, Pet pet) {
        if (pet.name == null || pet.name.isEmpty()) {
            CreatureTemplate t = mgr == null ? null : mgr.creature(pet.entry);
            String kind = t == null || t.name() == null || t.name().isEmpty() ? "Pet" : t.name();
            pet.name = mgr == null ? kind : mgr.models.petNames.pick(pet.entry, kind);
        }
        pet.nameTimestamp = (int) (System.currentTimeMillis() / 1000L);
    }

    /**
     * Effect 28. A player and a companion get a guardian; an NPC gets creatures of their own template and faction,
     * as many as the effect says, for the duration of the spell. A pet and a guardian take the side and the level of
     * their summoner. Anybody can have a totem.
     */
    public static void summon(SpellEngine engine, Unit caster, Unit target, SpellInfo sp, long nowMs) {
        GameMap map = engine.effectMap;
        boolean npc = caster instanceof Creature c && !c.playerControlledPet && !c.pet;
        if (caster != null && engine.rules.totems.summon(engine, caster, sp, nowMs)) {
            return;
        }
        if (!npc && caster != null && PlayerSummons.summon(engine, caster, target, sp, nowMs)) {
            return;
        }
        if (!npc || map == null || sp.misc() <= 0) {
            SummonEffects.summon(engine, caster, sp.misc());
            return;
        }
        SummonProperties kinds = engine.rules.summons;
        boolean pet = kinds.pet(sp.id(), sp.misc());
        if (pet && map.scriptStage.summonsOf((Creature) caster).stream().anyMatch(c -> c.entry == sp.misc() && c.alive())) {
            return;
        }
        boolean ofItsLevel = pet || sp.effect() == SpellEngine.EFFECT_SUMMON_PET;
        boolean guardian = ofItsLevel || kinds.guardian(sp.id(), sp.misc());
        creatures(engine, map, caster, sp, pet ? 1 : Math.min(MAX_SUMMONS, Math.max(1, sp.minDmg())), guardian, body -> {
            if (guardian) {
                engine.rules.summonLevels.apply(body, caster, sp, ofItsLevel);
                body.setInt(UpdateFields.UNIT_FIELD_FLAGS, body.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                        | caster.getInt(UpdateFields.UNIT_FIELD_FLAGS) & SHARED_FLAGS);
            }
            if (guardian || kinds.sides(sp.id(), sp.misc())) {
                body.setFaction(caster.faction);
                body.templateFaction = caster.faction;
            }
        });
    }

    /** Creatures of their own template around {@code caster}, for the duration of the spell. */
    static void creatures(SpellEngine engine, GameMap map, Unit caster, SpellInfo sp, int count,
            boolean guardian) {
        creatures(engine, map, caster, sp, count, guardian, body -> { });
    }

    /** {@code dress} has the last word on a body before anybody sees it. */
    private static void creatures(SpellEngine engine, GameMap map, Unit caster, SpellInfo sp, int count,
            boolean guardian, Consumer<Creature> dress) {
        for (int i = 0; i < count; i++) {
            double angle = caster.o + Math.PI * (i + 0.5) * 2 / count;
            Creature body = engine.wiring().objectMgr().spawnCreature(sp.misc(), map.mapId,
                    caster.x + SUMMON_DISTANCE * (float) Math.cos(angle),
                    caster.y + SUMMON_DISTANCE * (float) Math.sin(angle), caster.z, caster.o, null);
            body.temporarySummon = true;
            body.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, caster.guid);
            if (guardian) {
                body.guardian = true;
                body.setFaction(caster.faction);
            }
            dress.accept(body);
            map.add(body);
            map.scriptStage.summoned(body, Math.max(0, sp.durationMs()));
            caster.setLastSummon(body);
            engine.wiring().visibilityUpdater().accept(body);
        }
    }

    /** Effect 56. The pet of an NPC is a creature of its own that fights beside it; count and lifetime as in effect 28. */
    public static void summonPet(SpellEngine engine, Unit caster, SpellInfo sp) {
        if (caster instanceof Creature c && !c.playerControlledPet && !c.pet) {
            summon(engine, caster, null, sp, 0L);
        } else {
            PetEffects.summonPet(engine, caster, sp.misc());
        }
    }

    public static void placeGuardian(SpellEngine engine, Unit caster, Creature summoned) {
        GameMap map = engine.effectMap;
        if (map == null || caster == null || summoned == null) {
            return;
        }
        summoned.temporarySummon = true;
        applyEntry(engine.wiring().objectMgr(), summoned, summoned.entry, "Guardian", caster.faction,
                Math.max(1, caster.level));
        org.tbc.world.content.CreatureTemplateFields.applySummon(engine.wiring().objectMgr(), summoned, caster);
        summoned.mapId = caster.mapId;
        summoned.relocate(caster.x, caster.y, caster.z, caster.o);
        summoned.lastRefreshX = summoned.x;
        summoned.lastRefreshY = summoned.y;
        summoned.setGuid(UpdateFields.UNIT_FIELD_CREATEDBY, caster.guid);
        if (caster instanceof Player) {
            summoned.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, 0);
        }
        summoned.ai = new org.tbc.world.ai.GuardianAI();
        if (!map.creatures.containsKey(summoned.guid)) {
            map.add(summoned);
        }
        engine.wiring().visibilityUpdater().accept(summoned);
    }

    private static void applyEntry(ObjectMgr mgr, Creature body, int entry, String name, int faction, int level) {
        int display = 4;
        int hp = Math.max(1, level * 40);
        CreatureTemplate t = mgr == null ? null : mgr.creature(entry);
        if (t != null) {
            display = t.display();
        }
        body.applyTemplate(entry, name, display, faction, hp, level);
        if (mgr != null) {
            body.takeClass(mgr.models.unitClasses.getOrDefault(entry, 0));
        }
        body.setHealth(hp);
    }
}
