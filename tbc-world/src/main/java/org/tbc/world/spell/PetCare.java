package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Experience;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.BattlegroundMaps;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.DoubleSupplier;

/**
 * What the beast of a hunter asks for: food, and time to trust its owner, which gives it points for more spells
 * (CMaNGOS Pet.cpp).
 *
 * <p>Changes when: feeding, loyalty or training points work in another way.
 * <p>Works with: {@link HunterTame} (a new beast), {@code PetExperience} (kills), {@link PetSpells} (what the points
 * buy), {@code StableHandler} (forgetting), {@link Pet} (what it keeps up).
 */
public final class PetCare {
    private static final Logger log = LoggerFactory.getLogger(PetCare.class);
    /** AFFECTING_COMBAT is 0 on the wire, so "go ahead" is something else here. */
    private static final int GO = -1;
    private static final int SPELL_FAILED_AFFECTING_COMBAT = 0x00;
    private static final int SPELL_FAILED_FOOD_LOWLEVEL = 0x21;
    private static final int SPELL_FAILED_NO_PET = 0x4F;
    private static final int SPELL_FAILED_TARGETS_DEAD = 0x68;
    static final int SPELL_FAILED_TRAINING_POINTS = 0x7E;
    private static final int SPELL_FAILED_WRONG_PET_FOOD = 0x82;
    private static final int FEED_PET = 6991;
    private static final int MEAL = 1539;
    private static final int FAMILY_FOOD = 7;
    private static final int FAMILY_NAME = 8;
    private static final int ABILITY_SPELL = 2;
    private static final int ABILITY_POINTS = 14;

    /** HAPPINESS_LEVEL_SIZE: below one of these it is unhappy, below two content, and happy above. */
    public static final int MOOD = 333_000;
    private static final int HUNGER_MS = 7_500;
    private static final int TRUST_MS = 12_000;
    private static final int BEST_FRIEND = 6;
    private static final int SECOND_CHANCE = 500;
    /** LevelUpLoyalty and LevelStartLoyalty. */
    private static final int[] TRUST_UP = {5_500, 11_500, 17_000, 23_500, 31_000, 39_500};
    private static final int[] TRUST_START = {2_000, 4_500, 7_000, 10_000, 13_500, 17_500};
    private static final int LOYALTY_SHIFT = 8;

    private static final int SILVER = 100;
    private static final int GOLD = 10_000;
    private static final long DAY_SEC = 86_400;

    /** What a step made of it. */
    public enum Mood { SAME, CHANGED, ANGRY, GONE }

    private record Food(int kind, int level) {
    }

    private final Map<Integer, Food> foods = new HashMap<>();
    private final Map<Integer, Integer> diets = new HashMap<>();
    private final Map<Integer, String> families = new HashMap<>();
    private final Map<Integer, Integer> points = new HashMap<>();

    private DoubleSupplier roll;

    /** For what a beast does when it has enough of its hunter, and for what the hunter learns from it. */
    public void roll(DoubleSupplier roll) {
        this.roll = roll;
    }

    double roll(SpellEngine e) {
        return (roll == null ? e.missRoll : roll).getAsDouble();
    }

    /** {@code kind}: item_template.FoodType, from 1 for meat. */
    public void putFood(int item, int kind, int level) {
        foods.put(item, new Food(kind, level));
    }

    /** {@code kinds}: a bit for each kind of food, the first for meat. */
    public void putDiet(int family, int kinds) {
        diets.put(family, kinds);
    }

    public void putFamily(int family, String name) {
        families.put(family, name);
    }

    /** Pet::CreateBaseAtCreature: a tamed beast is called after its family ("Cat") until its hunter names it. */
    String firstName(CreatureTemplate t, Creature beast) {
        String family = t == null ? "" : families.getOrDefault(t.family(), "");
        return family.isEmpty() ? beast.name == null ? "" : beast.name : family;
    }

    public void putPoints(int spell, int cost) {
        points.merge(spell, cost, Math::max);
    }

    public void load(Path dataDir) {
        Path dbc = dataDir == null ? null : dataDir.resolve("dbc");
        Path families = dbc == null ? null : dbc.resolve("CreatureFamily.dbc");
        Path abilities = dbc == null ? null : dbc.resolve("SkillLineAbility.dbc");
        if (dbc == null || !Files.isRegularFile(families) || !Files.isRegularFile(abilities)) {
            log.warn("CreatureFamily.dbc or SkillLineAbility.dbc not found: the beast of a hunter eats nothing");
            return;
        }
        try {
            DbcFile kinds = DbcFile.load(families);
            for (int[] row : kinds.records) {
                putDiet(row[0], row[FAMILY_FOOD]);
                putFamily(row[0], kinds.str(row[FAMILY_NAME]));
            }
            for (int[] row : DbcFile.load(abilities).records) {
                if (row[ABILITY_POINTS] > 0) {
                    putPoints(row[ABILITY_SPELL], row[ABILITY_POINTS]);
                }
            }
        } catch (Exception e) {
            log.warn("diets and training points of pets not loaded: {}", e.getMessage());
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT entry, FoodType, ItemLevel FROM item_template WHERE FoodType > 0")) {
            while (rs.next()) {
                putFood(rs.getInt(1), rs.getInt(2), rs.getInt(3));
            }
        } catch (SQLException e) {
            log.warn("food for pets not loaded: {}", e.getMessage());
        }
    }

    /** Spell::CheckCast for Feed Pet. True: the player hears why not. */
    boolean refuse(SpellEngine e, Player owner, SpellInfo sp, SpellCastTargets targets, int castCount,
            BiConsumer<Integer, byte[]> send) {
        int error = sp.effect() == SpellEngine.EFFECT_FEED_PET ? castError(e, owner, targets) : GO;
        if (error != GO) {
            e.sendFail(send, sp.id(), error, castCount);
        }
        return error != GO;
    }

    private int castError(SpellEngine e, Player owner, SpellCastTargets targets) {
        Item item = WeaponEnchants.carried(owner, targets.itemGuid);
        Creature body = PetSpells.bodyOf(owner);
        if (item == null) {
            return SpellEngine.SPELL_FAILED_BAD_TARGETS;
        }
        if (body == null) {
            return SPELL_FAILED_NO_PET;
        }
        if (!body.alive()) {
            return SPELL_FAILED_TARGETS_DEAD;
        }
        if (!eats(e, body, item.entry)) {
            return SPELL_FAILED_WRONG_PET_FOOD;
        }
        return worth(body, item.entry) == 0 ? SPELL_FAILED_FOOD_LOWLEVEL
                : body.inCombat ? SPELL_FAILED_AFFECTING_COMBAT : GO;
    }

    /** Pet::HaveInDiet. */
    private boolean eats(SpellEngine e, Creature body, int item) {
        Food food = foods.get(item);
        CreatureTemplate t = e.objectMgr() == null ? null : e.objectMgr().creature(body.entry);
        return food != null && t != null && (diets.getOrDefault(t.family(), 0) >> food.kind - 1 & 1) != 0;
    }

    /** Pet::GetCurrentFoodBenefitLevel: happiness for each two seconds of the meal. */
    private int worth(Creature body, int item) {
        Food food = foods.get(item);
        int below = food == null ? Integer.MAX_VALUE : body.level - food.level;
        return below <= 5 ? 35_000 : below <= 10 ? 17_000 : below <= 14 ? 8_000 : 0;
    }

    /** Effect 101: one of the food is gone, and the pet eats for a while as long as nothing disturbs it. */
    public void feed(SpellEngine e, Unit caster, Item food, int meal, long nowMs) {
        if (!(caster instanceof Player owner) || food == null || food.count <= 0) {
            return;
        }
        Creature body = PetSpells.bodyOf(owner);
        SpellInfo eating = e.catalog.info(meal);
        if (body == null || !body.alive() || eating == null || worth(body, food.entry) == 0) {
            return;
        }
        if (owner.session != null) {
            WowBuffer b = new WowBuffer(32);
            b.putPackedGuid(owner.guid);
            b.putU32(FEED_PET);
            b.putU32(1);
            b.putU32(SpellEngine.EFFECT_FEED_PET);
            b.putU32(1);
            b.putU32(food.entry);
            owner.session.send(Opcodes.SMSG_SPELLLOGEXECUTE, b.array());
        }
        int worth = worth(body, food.entry);
        SpellReagents.takeOne(owner, food, owner.session == null ? null : owner.session::send);
        e.rules.triggered.cast(e, owner, body, eating, nowMs);
        body.scriptedAuraAmounts.put(meal, worth);
    }

    /** Pet::GetHappinessDamageMod: what its blows are worth. */
    public static float strength(Creature body) {
        int happiness = body.getInt(UpdateFields.UNIT_FIELD_POWER5);
        return happiness >= MOOD * 2 ? 1.25f : happiness >= MOOD ? 1f : 0.75f;
    }

    /** What the client shows of it: how loyal it is, and the points that it has left. */
    public static void show(Pet pet, Creature body) {
        body.setInt(UpdateFields.UNIT_FIELD_BYTES_1, body.getInt(UpdateFields.UNIT_FIELD_BYTES_1) & ~(0xFF << LOYALTY_SHIFT)
                | pet.loyalty << LOYALTY_SHIFT);
        // Pet::GetDispTP: the client turns it around again.
        body.setInt(UpdateFields.UNIT_TRAINING_POINTS,
                pet.trainingPoints < 0 ? -pet.trainingPoints : -(pet.trainingPoints + 1));
    }

    /** Pet::RegenerateAll: it gets hungry, and trusts its owner more or less by how it feels. */
    public Mood step(SpellEngine e, Player owner, Pet pet, Creature body, int diff) {
        Mood mood = Mood.SAME;
        if (body.inCombat && body.hasAura(MEAL)) {
            AuraRemoval.drop(e, body, MEAL, owner.session == null ? null : owner.session::send);
        }
        pet.hungerMs += diff;
        if (pet.hungerMs >= HUNGER_MS) {
            pet.hungerMs -= HUNGER_MS;
            int less = (140 >> pet.loyalty) * 125;
            happier(body, -(body.inCombat ? less * 3 / 2 : less));
            mood = Mood.CHANGED;
        }
        pet.trustMs += diff;
        if (pet.trustMs >= TRUST_MS) {
            pet.trustMs -= TRUST_MS;
            int happiness = body.getInt(UpdateFields.UNIT_FIELD_POWER5);
            Mood trust = trust(e, owner, pet, body, happiness >= MOOD * 2 ? 20 : happiness >= MOOD ? 10 : -20);
            mood = trust == Mood.SAME ? mood : trust;
        }
        return mood;
    }

    /** Pet::SetDeathState outside of a battleground. */
    public static void died(Creature body) {
        if (!BattlegroundMaps.isBattlegroundOrArena(body.mapId)) {
            happier(body, -MOOD);
        }
    }

    private static void happier(Creature body, int by) {
        body.setInt(UpdateFields.UNIT_FIELD_POWER5, Math.max(0, Math.min(
                body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER5), body.getInt(UpdateFields.UNIT_FIELD_POWER5) + by)));
    }

    /** Pet::KillLoyaltyBonus, after a kill that was worth {@code xp}. */
    public Mood killed(SpellEngine e, Player owner, Pet pet, Creature body, int xp) {
        pet.loyaltyXp = Math.max(0, pet.loyaltyXp - xp);
        return trust(e, owner, pet, body, (100 - body.level) / 10 + 6 - pet.loyalty);
    }

    /** Pet::ModifyLoyalty. */
    private Mood trust(SpellEngine e, Player owner, Pet pet, Creature body, int by) {
        int most = TRUST_UP[pet.loyalty - 1];
        if (pet.loyalty >= BEST_FRIEND && pet.loyaltyPoints + by > most) {
            return Mood.SAME;
        }
        pet.loyaltyPoints += by;
        if (pet.loyaltyPoints < 0) {
            if (pet.loyalty == 1) {
                return desert(e, pet);
            }
            pet.trainingPoints -= pet.level;
            pet.loyalty--;
        } else if (pet.loyaltyPoints > most && pet.loyaltyXp <= 0) {
            pet.trainingPoints += pet.level;
            pet.loyalty++;
        } else {
            return Mood.SAME;
        }
        pet.loyaltyPoints = TRUST_START[pet.loyalty - 1];
        pet.loyaltyXp = needed(e, owner, pet);
        show(pet, body);
        return Mood.CHANGED;
    }

    /** It had enough of its owner: it leaves, attacks what it sees, or does nothing any more. */
    private static Mood desert(SpellEngine e, Pet pet) {
        pet.loyaltyPoints = SECOND_CHANCE;
        int choice = (int) (e.rules.petCare.roll(e) * 3);
        if (choice == 0) {
            return Mood.GONE;
        }
        pet.reactState = choice == 1 ? Pet.REACT_AGGRESSIVE : Pet.REACT_PASSIVE;
        if (choice != 1) {
            pet.commandState = Pet.COMMAND_STAY;
            pet.victim = 0;
        }
        return Mood.ANGRY;
    }

    /** Pet::SetRequiredXpForNextLoyaltyLevel: the experience that it wants to see before it trusts its owner more. */
    static int needed(SpellEngine e, Player owner, Pet pet) {
        return pet.loyalty >= BEST_FRIEND || e.objectMgr() == null ? 0
                : e.objectMgr().levelStats.xpForLevel(Math.min(owner.level, Experience.MAX_LEVEL - 1)) / 20;
    }

    /** A beast that was just tamed: what it can do already is paid from points that it does not have yet. */
    void tamed(SpellEngine e, Player owner, Pet pet) {
        pet.loyaltyXp = needed(e, owner, pet);
        pet.trainingPoints = -pet.spells.stream().mapToInt(spell -> points.getOrDefault(spell, 0)).sum();
    }

    /** Pet::GetTPForSpell: a next rank costs only what it is more than the last. */
    int cost(SkillLineAbility ranks, Pet pet, int spell) {
        int all = points.getOrDefault(spell, 0);
        return all == 0 ? 0 : all - pet.spells.stream().filter(known -> known == spell
                || SpellBook.isLaterRank(ranks, known, spell) || SpellBook.isLaterRank(ranks, spell, known))
                .mapToInt(known -> points.getOrDefault(known, 0)).max().orElse(0);
    }

    /** Pet::HasTPForSpell. A demon learns without. */
    boolean affords(SkillLineAbility ranks, Pet pet, int spell) {
        int cost = pet.petType == Pet.HUNTER_PET ? cost(ranks, pet, spell) : 0;
        return cost == 0 || cost > 0 && cost <= pet.trainingPoints;
    }

    /** Pet::resetTalentsCost: 10 and 50 silver, 1 gold and one more each time up to 10; after a day from the start. */
    public static int unlearnCost(Pet pet, long nowSec) {
        if (pet.unlearnCost < 10 * SILVER || nowSec - pet.unlearnSec >= DAY_SEC) {
            return 10 * SILVER;
        }
        return pet.unlearnCost < 50 * SILVER ? 50 * SILVER : pet.unlearnCost < GOLD ? GOLD
                : Math.min(10 * GOLD, pet.unlearnCost + GOLD);
    }

    /** The beast that can forget its spells at a pet trainer, or null. */
    public static Pet unlearner(Player owner) {
        Creature body = PetSpells.bodyOf(owner);
        Pet pet = owner.controlledPet();
        return body == null || !body.alive() || pet.petType != Pet.HUNTER_PET || pet.spells.isEmpty() ? null : pet;
    }
}
