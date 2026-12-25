package org.tbc.world.entity;

import org.tbc.world.net.wow8606.UpdateFields;

public final class Pet {
    /** Pet.h PetType */
    public static final int SUMMON_PET = 0;
    public static final int HUNTER_PET = 1;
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
    public int nameTimestamp;
    public final int[] actionBar = new int[10];
    public boolean summoned;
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
    private Unit body;

    /** Map unit for pet auras / VALUES (pets are not continent creatures). */
    public Unit asUnit() {
        if (body == null) {
            body = new Unit(UpdateFields.UNIT_END, Unit.TYPEID_UNIT);
        }
        body.guid = guid;
        return body;
    }

    /** Bind a live map Creature (or Unit) so combat/AI share the visible body. */
    public void bindBody(Unit u) {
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
