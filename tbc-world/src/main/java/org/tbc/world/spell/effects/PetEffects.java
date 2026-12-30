package org.tbc.world.spell.effects;

import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.HunterTame;
import org.tbc.world.spell.SpellEngine;

import static org.tbc.world.spell.SpellEngine.EFFECT_CREATE_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_DISMISS_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_FEED_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_LEARN_PET_SPELL;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_DEAD_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_PET;
import static org.tbc.world.spell.SpellEngine.EFFECT_TAME_CREATURE;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.spell.PetBodies;

/**
 * Effects on the pet of a hunter or warlock: taming, calling, dismissing, reviving, feeding and teaching.
 *
 * <p>Changes when: a spell effect does something else with a pet.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link HunterTame} (the beast of a hunter),
 * {@link PetBodies} (puts a pet on the map), {@code PetCare} (food).
 */
public final class PetEffects {

    private PetEffects() {
    }

    static void register(EffectTable t) {
        t.register(EFFECT_SUMMON_DEAD_PET, (e, caster, target, sp, now) -> {
            summonDeadPet(e, caster, sp.minDmg());
            return 0;
        });
        t.register(EFFECT_CREATE_PET, (e, caster, target, sp, now) -> {
            createTamedPet(target, sp.misc());
            return 0;
        });
        t.register(EFFECT_TAME_CREATURE, (e, caster, target, sp, now) -> {
            tameCreature(e, caster, target);
            return 0;
        });
        t.register(EFFECT_SUMMON_PET, (e, caster, target, sp, now) -> {
            PetBodies.summonPet(e, caster, sp);
            return 0;
        });
        t.register(EFFECT_FEED_PET, (e, caster, target, sp, now) -> {
            Item food = caster instanceof Player p ? p.spellItemTarget() : null;
            feedPet(e, caster, food, sp.misc(), now);
            return 0;
        });
        t.register(EFFECT_DISMISS_PET, (e, caster, target, sp, now) -> {
            dismissPet(e, caster);
            return 0;
        });
        t.register(EFFECT_LEARN_PET_SPELL, (e, caster, target, sp, now) -> {
            learnPetSpell(caster, sp.misc());
            return 0;
        });
    }

    /**
     * Effect 101 — SPELL_EFFECT_FEED_PET. CMaNGOS player caster, living pet, DestroyItemCount 1.
     * Feed Pet 6991 trigger is Feed Pet Effect 1539.
     */
    public static void feedPet(SpellEngine e, Unit caster, Item food, int triggerSpell, long nowMs) {
        e.rules.petCare.feed(e, caster, food, triggerSpell, nowMs);
    }

    /**
     * Effect 102 — SPELL_EFFECT_DISMISS_PET. CMaNGOS player caster, living pet Unsummon.
     * Dismiss Pet 2641. summoned maps IsAlive; missing or not summoned is a no-op.
     */
    public static void dismissPet(SpellEngine e, Unit caster) {
        if (!(caster instanceof Player p) || p.controlledPet() == null || !p.controlledPet().summoned) {
            return;
        }
        HunterTame.dismiss(e, p);
    }

    /**
     * Effect 109 — SPELL_EFFECT_SUMMON_DEAD_PET. CMaNGOS revive existing dead pet.
     * Revive Pet 982. A living one stays as it is.
     */
    public static void summonDeadPet(SpellEngine e, Unit caster, int healthPct) {
        HunterTame.revive(e, caster, healthPct);
    }

    /**
     * Effect 153 — SPELL_EFFECT_CREATE_PET. CMaNGOS hunter unitTarget, misc creature entry.
     * Create Tamed Warp Stalker 46686 misc 26037.
     */
    public static void createTamedPet(Unit target, int creatureEntry) {
        if (!(target instanceof Player p) || p.clazz != Player.CLASS_HUNTER || creatureEntry <= 0) {
            return;
        }
        Pet pet = new Pet();
        pet.entry = creatureEntry;
        pet.summoned = true;
        p.setOwnPet(pet);
    }

    /**
     * Effect 55 — SPELL_EFFECT_TAMECREATURE. CMaNGOS hunter caster, pet from creature
     * target, ForcedDespawn the beast. Tame Beast 13481.
     */
    public static void tameCreature(SpellEngine e, Unit caster, Unit target) {
        HunterTame.complete(e, caster, target);
    }

    /**
     * Effect 56 — SPELL_EFFECT_SUMMON_PET. CMaNGOS hunter LoadPetFromDB; warlock create
     * from misc. Summon Imp 688 misc 416. Call Pet 883 with no saved pet is a no-op.
     */
    public static void summonPet(SpellEngine e, Unit caster, int petEntry) {
        if (!(caster instanceof Player p)) {
            return;
        }
        if (p.clazz == Player.CLASS_HUNTER) {
            HunterTame.resummon(e, p);
            return;
        }
        if (petEntry <= 0) {
            return;
        }
        HunterTame.makeRoom(e, p);
        Pet pet = Pet.again(p.demons.get(petEntry));
        pet.entry = petEntry;
        pet.summoned = true;
        p.setOwnPet(pet);
        PetBodies.placeWarlockPet(e, p, pet);
    }

    /**
     * Effect 57 — SPELL_EFFECT_LEARN_PET_SPELL. CMaNGOS living pet learnSpell(trigger).
     * Fire Shield 2949 Rank 1 teaches 2947.
     */
    public static void learnPetSpell(Unit caster, int spellId) {
        if (!(caster instanceof Player p) || p.ownPet() == null || !p.ownPet().summoned) {
            return;
        }
        p.ownPet().learnSpell(spellId);
    }
}
