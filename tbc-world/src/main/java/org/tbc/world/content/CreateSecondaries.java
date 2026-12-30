package org.tbc.world.content;

import org.tbc.world.Deviation;
import org.tbc.world.entity.Player;
import org.tbc.world.training.TravelDonkey;

/**
 * Create-time Cooking / First Aid / Fishing / Riding skills and apprentice spellbook entries.
 * Every class including Hero ({@link ObjectMgr#grantCreateSecondaries}). {@link Deviation#STARTING_PROFESSIONS}.
 */
public final class CreateSecondaries {
    public static final int SKILL_RIDING = 762;
    public static final int SPELL_APPRENTICE_COOKING = 2550;
    public static final int SPELL_APPRENTICE_FIRST_AID = 3273;
    public static final int SPELL_APPRENTICE_FISHING = 7620;
    public static final int SPELL_APPRENTICE_RIDING = 33388;
    /** Basic Campfire — granted with Cooking (Spell.dbc 818). */
    public static final int SPELL_BASIC_CAMPFIRE = 818;
    /** Starter cooking recipes (historic spell_learn_spell for 2550). */
    public static final int SPELL_CHARRED_WOLF_MEAT = 2538;
    public static final int SPELL_ROASTED_BOAR_MEAT = 2540;
    public static final int SPELL_HERB_BAKED_EGG = 8604;
    /** Starter first-aid recipe (historic spell_learn_spell for 3273). */
    public static final int SPELL_LINEN_BANDAGE = 3275;
    /** Goldshire Lion's Pride Inn cooking trainer. */
    public static final int NPC_TOMAS = 1430;
    /** Cooked Crab Claw — Tomas recipe (not create-granted). */
    public static final int SPELL_COOKED_CRAB_CLAW = 2545;
    public static final int TRAINER_SPELL_COOKED_CRAB_CLAW_COST = 100;
    /** Lion's Pride kitchen Cozy Fire (SPELL_FOCUS focus 4 / radius 8, displayId 199). */
    public static final int GO_COZY_FIRE = 22775;
    /** Basic Campfire GO (SPELL_FOCUS focus 4 / radius 10, displayId 192) — spell 818 misc. */
    public static final int GO_BASIC_CAMPFIRE = 29784;
    /** Kitchen hearth coords (live DB guid 26810 near Tomas). */
    public static final float LIONS_PRIDE_HEARTH_X = -9469.2f;
    public static final float LIONS_PRIDE_HEARTH_Y = -6.83f;
    public static final float LIONS_PRIDE_HEARTH_Z = 57.44f;
    /** Apprentice skill step from Spell.dbc SPELL_EFFECT_SKILL base points. */
    public static final int APPRENTICE_STEP = 1;

    private CreateSecondaries() {}

    public static void grant(Player p) {
        if (p == null) {
            return;
        }
        if (Deviation.STARTING_PROFESSIONS.on()) {
            professions(p);
        }
        TravelDonkey.grant(p);
    }

    /** What a new character does not get when {@link Deviation#STARTING_PROFESSIONS} is off, also not from the database. */
    static boolean withheld(int skill) {
        return !Deviation.STARTING_PROFESSIONS.on() && (skill == Content.SKILL_FIRST_AID || skill == Content.SKILL_COOKING
                || skill == Content.SKILL_FISHING || skill == SKILL_RIDING || skill == Content.SKILL_SKINNING);
    }

    /** The spells of the race and class, for a character that is being made. */
    public static void spellsOfClass(Player p, java.util.List<Integer> spells) {
        for (int spell : spells) {
            if (Deviation.STARTING_PROFESSIONS.on() || !isCreateSecondarySpell(spell)) {
                p.spells.add(spell);
            }
        }
    }

    private static void professions(Player p) {
        skill(p, Content.SKILL_FIRST_AID, 1, 75);
        skill(p, Content.SKILL_COOKING, 1, 75);
        skill(p, Content.SKILL_FISHING, 1, 75);
        skill(p, SKILL_RIDING, 75, 75);
        spell(p, SPELL_APPRENTICE_FIRST_AID);
        spell(p, SPELL_APPRENTICE_COOKING);
        spell(p, SPELL_BASIC_CAMPFIRE);
        spell(p, SPELL_APPRENTICE_FISHING);
        spell(p, SPELL_APPRENTICE_RIDING);
        spell(p, SPELL_CHARRED_WOLF_MEAT);
        spell(p, SPELL_ROASTED_BOAR_MEAT);
        spell(p, SPELL_HERB_BAKED_EGG);
        spell(p, SPELL_LINEN_BANDAGE);
    }

    private static void skill(Player p, int id, int value, int max) {
        if (p.skills.skillValue(id) < 1) {
            p.skills.learnSkill(id, value, max, APPRENTICE_STEP);
        } else if (p.skills.skillStep(id) > SkillRanks.MAX_STEP) {
            // playercreateinfo_skills of TBC-DB has Riding with step 300, which left a rider at 1 of 5.
            p.skills.learnSkill(id, value, max, APPRENTICE_STEP);
        } else if (p.skills.skillStep(id) < APPRENTICE_STEP) {
            p.skills.learnSkill(id, p.skills.skillValue(id), Math.max(p.skills.skillMax(id), max), APPRENTICE_STEP);
        }
    }

    private static void spell(Player p, int spellId) {
        if (!p.spells.contains(spellId)) {
            p.spells.add(spellId);
        }
    }

    /** True for create-granted profession/riding apprentices and starter recipes. */
    public static boolean isCreateSecondarySpell(int spellId) {
        return spellId == SPELL_APPRENTICE_COOKING
                || spellId == SPELL_APPRENTICE_FIRST_AID
                || spellId == SPELL_BASIC_CAMPFIRE
                || spellId == SPELL_APPRENTICE_FISHING
                || spellId == SPELL_APPRENTICE_RIDING
                || spellId == SPELL_CHARRED_WOLF_MEAT
                || spellId == SPELL_ROASTED_BOAR_MEAT
                || spellId == SPELL_HERB_BAKED_EGG
                || spellId == SPELL_LINEN_BANDAGE
                || spellId == TravelDonkey.SPELL;
    }
}
