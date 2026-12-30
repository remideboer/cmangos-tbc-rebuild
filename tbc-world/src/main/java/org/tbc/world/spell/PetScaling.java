package org.tbc.world.spell;

import java.util.Arrays;
import java.util.Map;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

/**
 * What a pet gets from its owner: the spells "Hunter Pet Scaling" (34902 to 34904) and "Warlock Pet Scaling" (34947,
 * 34956 to 34958) with the amounts of ScalingAuras.cpp. It follows the gear, buffs and talents of the owner.
 *
 * <p>Changes when: a pet has to get another share of its owner.
 * <p>Works with: {@code StockPets} (refreshes it), {@link PetStats} (what the pet is without its owner),
 * {@link PlayerSummons} (which summons get a share).
 */
public final class PetScaling {
    private static final int FIRE = 1 << 2;
    private static final int SHADOW = 1 << 5;
    private static final int MAGIC = 126;
    private static final int STAMINA = 2;
    private static final int INTELLECT = 3;
    private static final int SCHOOLS = 7;
    /** What its health and mana were counted from, in {@code Pet.fromOwner}. */
    private static final int STAMINA_MORE = 4 + SCHOOLS;
    private static final int INTELLECT_MORE = STAMINA_MORE + 1;
    /** Schools 0 (armor), 2 to 6; a pet gets no holy resistance. */
    private static final int HOLY = 1;
    /** Set bonuses for the pets of a hunter and of a warlock. */
    private static final int HUNTER_SET = 38297;
    private static final int WARLOCK_SET = 37386;

    /**
     * What a pet that stays for a while has of its owner: a share of the spell damage of one school (0 = the best of
     * fire and shadow) as attack power and as spell damage. The school counts from 1 for holy.
     */
    private record Share(float stamina, int school, float power, float damage) {
    }

    private static final Map<Integer, Share> SHARES = Map.of(
            PlayerSummons.WATER_ELEMENTAL, new Share(0.3f, 4, 0f, 0.4f),
            PlayerSummons.SHADOWFIEND, new Share(0.3f, 5, 0.65f, 0f),
            PlayerSummons.TREANT, new Share(0.15f, 3, 0.5f, 0f),
            PlayerSummons.FIRE_ELEMENTAL, new Share(0.3f, 3, 0.57f, 0.65f),
            PlayerSummons.EARTH_ELEMENTAL, new Share(0.3f, 3, 0.5f, 0.65f),
            PlayerSummons.INFERNAL, new Share(0.3f, 0, 0.57f, 0.15f));

    /** The fields that change with it, for the client. */
    private static final int[] FIELDS = {UpdateFields.UNIT_FIELD_HEALTH, UpdateFields.UNIT_FIELD_MAXHEALTH,
        UpdateFields.UNIT_FIELD_POWER1, UpdateFields.UNIT_FIELD_MAXPOWER1, UpdateFields.UNIT_FIELD_STAT0 + STAMINA,
        UpdateFields.UNIT_FIELD_STAT0 + INTELLECT, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS,
        UpdateFields.UNIT_FIELD_MINDAMAGE, UpdateFields.UNIT_FIELD_MAXDAMAGE, UpdateFields.UNIT_FIELD_RESISTANCES,
        UpdateFields.UNIT_FIELD_RESISTANCES + 2, UpdateFields.UNIT_FIELD_RESISTANCES + 3,
        UpdateFields.UNIT_FIELD_RESISTANCES + 4, UpdateFields.UNIT_FIELD_RESISTANCES + 5,
        UpdateFields.UNIT_FIELD_RESISTANCES + 6};

    private PetScaling() {
    }

    /**
     * Makes up the difference with what the pet already had; the changed fields, or none when nothing did.
     * {@code talents}: its passive spells are worth something else since the last time.
     */
    public static int[] refresh(Player owner, Pet pet, Creature body, boolean talents) {
        int[] due = due(owner, pet);
        int[] had = pet.fromOwner;
        boolean restored = pet.restored;
        pet.restored = false;
        // Pet::UpdateMaxHealth and UpdateMaxPower count all that is on top of the stats of its level, also a buff or what
        // it was taught.
        due[STAMINA_MORE] = more(pet, body, STAMINA, due[0], had[0]);
        due[INTELLECT_MORE] = more(pet, body, INTELLECT, due[3], had[3]);
        if (!talents && Arrays.equals(due, had)) {
            return new int[0];
        }
        boolean first = Arrays.stream(had).allMatch(v -> v == 0);
        pet.fromOwner = due;
        add(body, UpdateFields.UNIT_FIELD_STAT0 + STAMINA, due[0] - had[0]);
        add(body, UpdateFields.UNIT_FIELD_STAT0 + INTELLECT, due[3] - had[3]);
        boolean whole = first && body.health() == body.maxHealth();
        add(body, UpdateFields.UNIT_FIELD_MAXHEALTH, health(due[STAMINA_MORE]) - health(had[STAMINA_MORE]));
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, Math.max(1, body.maxHealth()));
        body.setHealth(Math.min(body.maxHealth(), restored ? pet.savedHealth : whole ? body.maxHealth() : body.health()));
        if (pet.petType != Pet.HUNTER_PET) {
            int full = body.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
            int most = full + mana(due[INTELLECT_MORE]) - mana(had[INTELLECT_MORE]);
            int left = restored ? pet.savedPower : first && body.power() == full ? most : body.power();
            body.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, most);
            body.setPower(Math.min(most, left));
        }
        int power = due[1] - had[1];
        add(body, UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS, power);
        float harder = due[1] / 14f - had[1] / 14f;
        body.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, body.getFloat(UpdateFields.UNIT_FIELD_MINDAMAGE) + harder);
        body.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, body.getFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE) + harder);
        body.damageDone.applyFlatSpellDamageDoneMod(MAGIC, had[2], false);
        body.damageDone.applyFlatSpellDamageDoneMod(MAGIC, due[2], true);
        for (int school = 0; school < SCHOOLS; school++) {
            add(body, UpdateFields.UNIT_FIELD_RESISTANCES + school, due[4 + school] - had[4 + school]);
        }
        return FIELDS.clone();
    }

    /** The body goes back to the plain values of a level. */
    static void clear(Pet pet, Creature body) {
        body.damageDone.applyFlatSpellDamageDoneMod(MAGIC, pet.fromOwner[2], false);
        body.setInt(UpdateFields.UNIT_FIELD_ATTACK_POWER_MODS, 0);
        for (int school = HOLY + 1; school < SCHOOLS; school++) {
            add(body, UpdateFields.UNIT_FIELD_RESISTANCES + school, -pet.fromOwner[4 + school]);
        }
        pet.fromOwner = new int[pet.fromOwner.length];
        pet.restored = false;
    }

    /** The mana that a demon gets back every five seconds, also while it casts. */
    public static int manaPerFive(Player owner, Pet pet) {
        return pet.petType != Pet.SUMMON_PET || pet.untilMs > 0 ? 0
                : (int) (owner.getFloat(UpdateFields.PLAYER_FIELD_MOD_MANA_REGEN) * 0.5f * 5f);
    }

    /** Stamina, attack power, spell damage, intellect, and the resistances from armor on. */
    private static int[] due(Player owner, Pet pet) {
        boolean beast = pet.petType == Pet.HUNTER_PET;
        int[] due = new int[INTELLECT_MORE + 1];
        Share share = SHARES.get(pet.entry);
        if (share == null && (pet.petType == Pet.GUARDIAN_PET || pet.petType == Pet.MINI_PET)) {
            return due;
        }
        due[0] = (int) (owner.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA) * 0.3f);
        if (beast) {
            float ranged = owner.totalRangedAttackPowerValue();
            due[1] = (int) (ranged * 0.25f);
            due[2] = (int) (ranged * 0.125f);
        } else if (share != null) {
            int spells = Math.max(0, share.school > 0 ? owner.spellBaseDamageBonusDone(1 << share.school)
                    : Math.max(owner.spellBaseDamageBonusDone(FIRE), owner.spellBaseDamageBonusDone(SHADOW)));
            due[0] = (int) (owner.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA) * share.stamina);
            due[1] = (int) (spells * share.power);
            due[2] = (int) (spells * share.damage);
        } else {
            int spells = Math.max(0, Math.max(owner.spellBaseDamageBonusDone(FIRE), owner.spellBaseDamageBonusDone(SHADOW)));
            due[1] = (int) (spells * 0.57f);
            due[2] = (int) (spells * 0.15f);
            // CMaNGOS takes the stamina of the warlock for this too.
            due[3] = due[0];
        }
        due[4] = (int) (owner.getInt(UpdateFields.UNIT_FIELD_RESISTANCES) * 0.35f);
        for (int school = HOLY + 1; school < SCHOOLS; school++) {
            due[4 + school] = (int) (owner.getInt(UpdateFields.UNIT_FIELD_RESISTANCES + school) * 0.4f)
                    + (!beast && (share == null || share.school == 0) && owner.hasAura(WARLOCK_SET) ? 130 : 0);
        }
        if (beast && owner.hasAura(HUNTER_SET)) {
            due[0] += 52;
            due[1] += 70;
            due[4] += 490;
        }
        return due;
    }

    /** Without a row for its level only what the owner gives counts. */
    private static int more(Pet pet, Creature body, int stat, int fromOwner, int had) {
        int born = pet.born[stat - STAMINA];
        return born == 0 ? fromOwner : body.getInt(UpdateFields.UNIT_FIELD_STAT0 + stat) + fromOwner - had - born;
    }

    /** Pet::UpdateMaxHealth. */
    private static int health(int stamina) {
        return Math.max((stamina - 20) * 10, 0) + Math.min(20, stamina);
    }

    /** Pet::UpdateMaxPower. */
    private static int mana(int intellect) {
        return Math.max((intellect - 20) * 15 + 20, 0);
    }

    private static void add(Creature body, int field, int amount) {
        body.applied.scaled.add(body, field, amount);
    }
}
