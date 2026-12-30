package org.tbc.world.world;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.PlayerSummons;
import org.tbc.world.spell.SpellCastPackets;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.effects.UnitEffects;

import java.util.List;
import java.util.Map;

/**
 * Pet::Update for what stays with a player for a while, and the scripts of npcs_special.cpp for the elementals and the
 * snakes. Walking and hitting is in {@link StockPets}.
 *
 * <p>Changes when: a summoned helper of a player behaves in another way, or a new kind comes.
 * <p>Works with: {@link PlayerSummons} (who is out, and for how long), {@link StockPets} (walks and hits),
 * {@link EngageService} (starts its fight), {@link NpcCastBar} and {@link NpcCastCheck} (its spells).
 */
public final class PlayerGuardians {
    private static final int SHADOWFORM = 34429;
    private static final int MANA_LEECH = 34650;
    private static final float MANA_PER_DAMAGE = 2.5f;
    private static final int IMMOLATION = 19483;
    private static final int INFERNO_EFFECT = 22703;
    private static final int FIRE_SHIELD = 13377;
    private static final int FIRE_NOVA = 12470;
    private static final int FIRE_BLAST = 13339;
    private static final int ANGERED_EARTH = 36213;
    private static final int CRIPPLING_POISON = 25809;
    private static final int MIND_NUMBING_POISON = 25810;
    private static final int SNAKE_BITE_MS = 3_000;
    private static final float SNAKE_POISON_CHANCE = 100f / 3;
    private static final float HALF = 50f;

    /** {@code within} 0: on its enemy; else on everyone around it, once its enemy is that near. */
    private record Habit(int spell, int everyMs, int firstMs, float within) {
    }

    private static final Map<Integer, List<Integer>> ARRIVES_WITH = Map.of(
            PlayerSummons.SHADOWFIEND, List.of(SHADOWFORM),
            PlayerSummons.INFERNAL, List.of(INFERNO_EFFECT, IMMOLATION),
            PlayerSummons.FIRE_ELEMENTAL, List.of(FIRE_SHIELD));
    private static final Map<Integer, List<Habit>> HABITS = Map.of(
            PlayerSummons.FIRE_ELEMENTAL,
            List.of(new Habit(FIRE_NOVA, 15_000, 0, 10f), new Habit(FIRE_BLAST, 15_000, 3_000, 0f)),
            PlayerSummons.EARTH_ELEMENTAL, List.of(new Habit(ANGERED_EARTH, 15_000, 0, 15f)));

    private PlayerGuardians() {
    }

    /** Whose body this is: the pet with a bar or one of the others; null for a companion. */
    static Pet of(Player owner, Creature body) {
        Pet pet = owner.controlledPet();
        if (pet != null && pet.guid == body.guid) {
            return pet;
        }
        return owner.guardians.stream().filter(g -> g.guid == body.guid).findFirst().orElse(null);
    }

    /** Who had enough of it: the time is up, its owner died or left, or something killed it. */
    public static void attend(World world, Player owner) {
        if (owner == null) {
            return;
        }
        long now = world.nowMs();
        Pet pet = owner.controlledPet();
        if (pet != null && pet.untilMs > 0 && (now >= pet.untilMs || !owner.alive())) {
            Creature body = StockPets.bodyOf(owner);
            StockPets.dismiss(world, owner);
            if (body != null && body.entry == PlayerSummons.INFERNAL && owner.alive()) {
                breaksFree(world, owner, body);
            }
        }
        if (owner.guardians.isEmpty()) {
            return;
        }
        GameMap here = world.map(owner.mapId, owner.instanceId);
        for (Pet g : List.copyOf(owner.guardians)) {
            Creature body = here.creatures.get(g.guid);
            boolean far = body == null || body.distance2d(owner) > GameMap.VISIBILITY;
            if (g.over || g.untilMs > 0 && now >= g.untilMs || !owner.alive() || far || !body.alive()
                    || g.totem != 0 && !here.creatures.containsKey(g.totem)) {
                gone(world, owner, g);
            }
        }
    }

    static void leaveWorld(World world, Player owner) {
        List.copyOf(owner.guardians).forEach(g -> gone(world, owner, g));
    }

    private static void gone(World world, Player owner, Pet g) {
        owner.guardians.remove(g);
        for (GameMap map : world.maps.all()) {
            Creature body = map.creatures.get(g.guid);
            if (body != null) {
                StockPets.vanish(map, body);
                return;
            }
        }
    }

    /** The control over an Infernal ends: a new enemy stands where it stood. */
    private static void breaksFree(World world, Player owner, Creature was) {
        GameMap map = world.map(owner.mapId, owner.instanceId);
        SpellInfo by = world.spells.catalog.info(was.getInt(UpdateFields.UNIT_CREATED_BY_SPELL));
        Creature wild = world.objectMgr.spawnCreature(was.entry, map.mapId, was.x, was.y, was.z, was.o, world.scripts);
        wild.temporarySummon = true;
        map.add(wild);
        map.scriptStage.summoned(wild, by == null ? 0 : by.durationMs());
        world.updateObjectVisibility(wild);
        EngageService.creatureStarts(world, wild, owner);
    }

    /** What it does besides hitting. */
    static void act(World world, GameMap map, Pet pet, Creature body, Creature foe) {
        if (!body.guardian) {
            return;
        }
        long now = world.nowMs();
        if (!pet.arrived) {
            pet.arrived = true;
            for (int spell : ARRIVES_WITH.getOrDefault(body.entry, List.of())) {
                if (world.spells.catalog.info(spell) != null) {
                    world.sendEventAiCast(map, body, body, spell);
                }
            }
        }
        if (foe == null || body.casting != null) {
            return;
        }
        for (Habit habit : HABITS.getOrDefault(body.entry, List.of())) {
            long ready = pet.readyAt.computeIfAbsent(habit.spell, k -> now + habit.firstMs);
            if (now >= ready && world.spells.catalog.info(habit.spell) != null && near(world, body, foe, habit)) {
                pet.readyAt.put(habit.spell, now + habit.everyMs);
                cast(world, map, body, habit.within > 0 ? body : foe, habit.spell);
                return;
            }
        }
        if (PlayerSummons.SNAKES.contains(body.entry)) {
            bite(world, map, pet, body, foe, now);
        }
    }

    private static boolean near(World world, Creature body, Creature foe, Habit habit) {
        return habit.within > 0 ? body.distance2d(foe) <= habit.within
                : NpcCastCheck.reaches(world, body, foe, habit.spell)
                        && world.surfaces().lineOfSight().canEngage(body, foe);
    }

    private static void cast(World world, GameMap map, Creature body, Unit at, int spell) {
        SpellInfo sp = world.spells.catalog.info(spell);
        if (sp.castTimeMs() > 0) {
            CrowdControl.stand(world, map, body);
            body.motion.moveIdle();
            NpcCastBar.start(world, map, body, at, spell, sp.castTimeMs());
        } else {
            world.sendEventAiCast(map, body, at, spell);
        }
    }

    /** npc_snakesAI: now and then the bite is poisonous. */
    private static void bite(World world, GameMap map, Pet pet, Creature body, Creature foe, long now) {
        long ready = pet.readyAt.computeIfAbsent(CRIPPLING_POISON, k -> now + SNAKE_BITE_MS);
        if (now < ready) {
            return;
        }
        pet.readyAt.put(CRIPPLING_POISON, now + SNAKE_BITE_MS);
        var roll = world.spells.missRoll;
        if (roll.getAsDouble() * 100 < SNAKE_POISON_CHANCE) {
            int spell = roll.getAsDouble() * 100 < HALF ? MIND_NUMBING_POISON : CRIPPLING_POISON;
            if (world.spells.catalog.info(spell) != null && near(world, body, foe, new Habit(spell, 0, 0, 0f))) {
                world.sendEventAiCast(map, body, foe, spell);
            }
        }
    }

    /** Mana Leech: the blows of a Shadowfiend give mana to its priest. */
    static void struck(World world, GameMap map, Player owner, Creature body, int damage) {
        if (body.entry != PlayerSummons.SHADOWFIEND || !owner.alive()) {
            return;
        }
        int before = owner.getInt(UpdateFields.UNIT_FIELD_POWER1);
        UnitEffects.energize(owner, (int) (damage * MANA_PER_DAMAGE), Player.POWER_MANA);
        int gained = owner.getInt(UpdateFields.UNIT_FIELD_POWER1) - before;
        if (gained > 0) {
            var send = Broadcaster.messageToSetSink(map, body, owner, GameMap.VISIBILITY);
            send.accept(Opcodes.SMSG_SPELLENERGIZELOG, SpellCastPackets.encodeEnergizeLog(owner.guid, body.guid, MANA_LEECH,
                    Player.POWER_MANA, gained));
            var bar = UpdateBuilder.maybeCompress(UpdateBuilder.values(owner, UpdateFields.UNIT_FIELD_POWER1));
            send.accept(bar.opcode(), bar.payload());
        }
    }
}
