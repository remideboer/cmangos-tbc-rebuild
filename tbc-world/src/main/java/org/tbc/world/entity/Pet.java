package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

/**
 * The pet of a player, apart from its body: name, level, spells, bar, orders, loyalty and hunger. It outlives the
 * body, so that a pet that is dismissed or stabled comes back as it was.
 *
 * <p>Changes when: the server has to remember something new about a pet.
 * <p>Works with: {@link Player} (owns it), {@link Creature} (its visible body, see {@link #bindBody}),
 * {@code PetPersist} (saves it), {@code PetScaling} (gives it a part of the stats of its owner).
 */
public final class Pet {
    /** Pet.h PetType */
    public static final int SUMMON_PET = 0;
    public static final int HUNTER_PET = 1;
    public static final int GUARDIAN_PET = 3;
    public static final int MINI_PET = 4;
    /** Pet::CreateBaseAtCreature. */
    public static final int START_LOYALTY_POINTS = 1_000;
    /** ReactStates and CommandStates that a pet can choose by itself. */
    public static final int REACT_PASSIVE = 0;
    public static final int REACT_AGGRESSIVE = 2;
    public static final int COMMAND_STAY = 0;
    private static final int POWER_FOCUS = 2;
    private static final int MAX_POWER_OFFSET = UpdateFields.UNIT_FIELD_MAXPOWER1 - UpdateFields.UNIT_FIELD_POWER1;
    /** ObjectMgr.h MAX_PET_NAME; World.cpp MinPetName default. */
    public static final int MAX_PET_NAME = 12;
    public static final int MIN_PET_NAME = 2;
    /** Pet.h PetNameInvalidReason */
    public static final int PET_NAME_SUCCESS = 0;
    public static final int PET_NAME_TOO_SHORT = 3;
    public static final int PET_NAME_TOO_LONG = 4;
    /** Unit.h UNIT_CAN_BE_RENAMED on UNIT_BYTES_2_OFFSET_PET_FLAGS. */
    public static final int UNIT_CAN_BE_RENAMED = 0x01;
    /** Unit.h UNIT_CAN_BE_ABANDONED on UNIT_BYTES_2_OFFSET_PET_FLAGS. */
    public static final int UNIT_CAN_BE_ABANDONED = 0x02;
    public static final int UNIT_BYTES_2_OFFSET_PET_FLAGS = 2;

    public long guid;
    public int entry;
    public String name = "";
    public int level = 1;
    public int slot;
    public int happiness = 1;
    public int petType = SUMMON_PET;
    public boolean canRename;
    /** LoyaltyLevel, from 1 (rebellious) to 6 (best friend), and how far it is towards the next, see PetCare. */
    public int loyalty = 1;
    public int loyaltyPoints = START_LOYALTY_POINTS;
    /** The experience that it still has to see before it goes to the next level of loyalty. */
    public int loyaltyXp;
    /** What is left for new spells. Less than 0: a beast that knew more than it had points for. */
    public int trainingPoints;
    /** Copper paid the last time that it forgot its spells, and when, in unix seconds. */
    public int unlearnCost;
    public long unlearnSec;
    public int hungerMs;
    public int trustMs;
    public int nameTimestamp;
    public final int[] actionBar = new int[10];
    public boolean summoned;
    /** It stood beside its owner at the last logout, so it is there again after login. */
    public boolean returns;
    /** Health and mana or focus of the last time it stood in the world; health 0 = never yet, it comes in full. */
    public int savedHealth;
    public int savedPower;
    /** Experience of a beast towards its next level. */
    public int experience;
    /** CharmInfo command/react state encoded in SMSG_PET_SPELLS. */
    public int commandState = 1;
    public int reactState = 1;
    /** Follow command is actively recalling the pet from combat. */
    public boolean retreating;
    /** Current melee victim (0 = not attacking). */
    public long victim;
    /**
     * Last prey copied from the character being played. When {@link #victim} differs, that victim
     * is an attack order and is not replaced by the played character's new target.
     */
    public long assistVictim;
    /**
     * Owner victim ignored after Stop attacking. Cleared when the owner switches or drops
     * that target, so assist does not resume the same mob on the next tick.
     */
    public long holdAssistGuid;
    public boolean alive = true;
    /** The spell it was told to cast and is still too far away for; 0 = none. */
    public int opener;
    /** World time from which it can cast again, for all spells and per spell. */
    public long globalUntilMs;
    public final java.util.Map<Integer, Long> readyAt = new java.util.HashMap<>();
    public final java.util.List<Integer> spells = new java.util.ArrayList<>();
    /** What its body got from its owner, see PetScaling. */
    public int[] fromOwner = new int[13];
    /** Stamina and intellect of its level, without anything on top. */
    public int[] born = new int[2];
    /** The passive spells of its kind and what they are worth, see PetPassives; and the body that has them. */
    public java.util.Map<Integer, java.util.List<org.tbc.world.spell.SpellEngine.SpellInfo>> passives = java.util.Map.of();
    public Unit passivesOn;
    /** Soul Link was cast on it; it lasts until another pet comes. */
    public boolean soulLinked;
    /** The auras it has from the talents of its owner, each with what the amount was counted from. */
    public final java.util.Map<Integer, Integer> talents = new java.util.HashMap<>();
    /** Its body has just come back with {@link #savedHealth}. */
    public boolean restored;
    /** World time at which it leaves; 0 = it stays. */
    public long untilMs;
    /** It leaves at the next step. */
    public boolean over;
    /** The totem that called it, and with which it goes; 0 = none. */
    public long totem;
    /** A creature of the world that its owner took control of, see world.Enslaved: it is no pet and dies as a creature. */
    public boolean enslaved;
    /** An {@link #enslaved} creature that the player also moves, by Mind Control: it does only what it is told. */
    public boolean possessed;
    /** The spells that it comes with have been cast. */
    public boolean arrived;
    private Unit body;

    /** A demon that is summoned again comes in full, with the spells, bar, stance and name it had. */
    public static Pet again(Pet last) {
        Pet pet = new Pet();
        if (last != null) {
            pet.name = last.name;
            pet.reactState = last.reactState;
            pet.spells.addAll(last.spells);
            System.arraycopy(last.actionBar, 0, pet.actionBar, 0, pet.actionBar.length);
        }
        return pet;
    }

    /** Map unit for pet auras / VALUES (pets are not continent creatures). */
    public Unit asUnit() {
        if (body == null) {
            body = new Unit(UpdateFields.UNIT_END, Unit.TYPEID_UNIT);
        }
        body.guid = guid;
        return body;
    }

    /** Before its body leaves the world: a hurt pet does not come back in full. */
    public void remember() {
        if (body != null) {
            savedHealth = body.health();
            savedPower = body.getInt(powerField());
            if (petType == HUNTER_PET && body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER5) > 0) {
                happiness = body.getInt(UpdateFields.UNIT_FIELD_POWER5);
            }
        }
    }

    /** The counterpart of {@link #remember}, on a body that has the values of its level. */
    public void restore() {
        if (body != null && savedHealth > 0) {
            body.setHealth(Math.min(body.maxHealth(), savedHealth));
            restored = true;
            body.setInt(powerField(), Math.min(body.getInt(powerField() + MAX_POWER_OFFSET), savedPower));
        }
    }

    private int powerField() {
        return UpdateFields.UNIT_FIELD_POWER1 + (petType == HUNTER_PET ? POWER_FOCUS : 0);
    }

    /** Bind a live map Creature (or Unit) so combat/AI share the visible body. */
    public void bindBody(Unit u) {
        if (u != body) {
            fromOwner = new int[fromOwner.length];
        }
        body = u;
        if (u != null) {
            u.guid = guid;
        }
    }

    /** ObjectMgr.cpp CheckPetName — length only (strict names off). */
    public static int checkName(String name) {
        int n = name.length();
        if (n > MAX_PET_NAME) {
            return PET_NAME_TOO_LONG;
        }
        if (n < MIN_PET_NAME) {
            return PET_NAME_TOO_SHORT;
        }
        return PET_NAME_SUCCESS;
    }

    /** UNIT_FIELD_BYTES_2 with pet flags in byte 2. */
    public int unitBytes2() {
        int flags = canRename ? UNIT_CAN_BE_RENAMED : 0;
        if (petType == HUNTER_PET) {
            flags |= UNIT_CAN_BE_ABANDONED;
        }
        return flags << (8 * UNIT_BYTES_2_OFFSET_PET_FLAGS);
    }

    /** CMaNGOS Pet::learnSpell. Fire Shield 2949 teaches 2947. */
    public void learnSpell(int spellId) {
        if (spellId <= 0 || spells.contains(spellId)) {
            return;
        }
        spells.add(spellId);
    }
}
