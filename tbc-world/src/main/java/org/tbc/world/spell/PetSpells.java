package org.tbc.world.spell;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.companion.PetHandlerBar;
import org.tbc.world.content.SkillLineAbility;
import org.tbc.world.content.SpellBook;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.effects.LearningEffects;

/**
 * What a demon learns from a grimoire, and where its spells stand on the bar. CMaNGOS Pet::addSpell.
 *
 * <p>Changes when: a pet learns or forgets in another way, or its bar changes.
 * <p>Works with: {@link Pet} (what it knows), {@link PetHandlerBar} (the places on the bar), {@link PetCare} (training
 * points), {@link SpellBook} (ranks, and what the client hears), {@code PetCombat} (uses a spell).
 */
public final class PetSpells {
    private static final Logger log = LoggerFactory.getLogger(PetSpells.class);
    static final int TARGET_UNIT_CASTER_PET = 5;
    private static final int ATTR_PASSIVE = 0x40;
    private static final int ATTR_EX_NO_AUTOCAST_AI = 0x20000;
    private static final int ACTIVE_SPELLS_MAX = 4;
    private static final int LEARN_CHANCE = 10;
    private static final int SPELL_ID_MASK = 0xFFFFFF;
    private static final int ATTACKING = 0x1000;
    private static final int ACT_PASSIVE = 0x01;
    private static final int SPELL_FAILED_LOWLEVEL = 0x2D;
    private static final int ATTACK = 2;
    private static final int SPELL_FAILED_NO_PET = 0x4F;
    private static final int SPELL_FAILED_TARGETS_DEAD = 0x68;
    private static final int SPELL_FAILED_TOO_MANY_SKILLS = 0x8E;

    /** The spell of a grimoire and the spell that the demon learns from it. */
    private final Map<Integer, Integer> taught = new HashMap<>();
    private final Map<Integer, List<Integer>> underControl = new HashMap<>();
    private final Set<Integer> passive = new HashSet<>();
    private final Set<Integer> onlyByHand = new HashSet<>();

    public void put(int grimoire, int spell, int attributes, int attributesEx) {
        taught.put(grimoire, spell);
        if ((attributes & ATTR_PASSIVE) != 0) {
            passive.add(spell);
        }
        if ((attributesEx & ATTR_EX_NO_AUTOCAST_AI) != 0) {
            onlyByHand.add(spell);
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT g.Id, t.Id, t.Attributes, "
                + "t.AttributesEx FROM spell_template g JOIN spell_template t ON t.Id = g.EffectTriggerSpell1 "
                + "WHERE g.Effect1 = " + SpellEngine.EFFECT_LEARN_SPELL
                + " AND g.EffectImplicitTargetA1 = " + TARGET_UNIT_CASTER_PET)) {
            while (rs.next()) {
                put(rs.getInt(1), rs.getInt(2), (int) rs.getLong(3), (int) rs.getLong(4));
            }
        } catch (SQLException e) {
            log.warn("demons learn nothing from grimoires: {}", e.getMessage());
        }
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery("SELECT t.Entry, l.SpellId "
                + "FROM creature_template t JOIN creature_spell_list l ON l.Id = t.CharmedSpellList "
                + "WHERE t.CharmedSpellList <> 0 ORDER BY t.Entry, l.Position")) {
            while (rs.next()) {
                putUnderControl(rs.getInt(1), rs.getInt(2));
            }
        } catch (SQLException e) {
            log.warn("no spells of their own for creatures under Mind Control: {}", e.getMessage());
        }
    }

    /** One more spell of CharmedSpellList: what a player can do with this creature, instead of its own spells. */
    public void putUnderControl(int entry, int spell) {
        underControl.computeIfAbsent(entry, none -> new ArrayList<>()).add(spell);
    }

    /** Spell 2 in either table is the attack, which has a button of its own. */
    private List<Integer> toControl(SpellEngine e, Creature body) {
        List<Integer> own = Arrays.stream(e.rules.totems.spellsOf(body.entry)).boxed().toList();
        return underControl.getOrDefault(body.entry, own).stream()
                .filter(spell -> spell != ATTACK && e.info(spell) != null).toList();
    }

    /** The demon or beast of {@code owner}, alive or not; null for a companion, which has an AI of its own. */
    public static Creature bodyOf(Player owner) {
        Pet pet = owner == null ? null : owner.controlledPet();
        return pet != null && pet.summoned && pet.asUnit() instanceof Creature body
                && body.playerControlledPet ? body : null;
    }

    /** An aura of the pet that is over. */
    public static void used(SpellEngine e, Player owner, Creature body, int spell) {
        AuraRemoval.drop(e, body, spell, Procs.wire(owner));
    }

    /** TARGET_UNIT_CASTER_PET: Mend Pet and Bestial Wrath go to the pet, whatever is selected. */
    static Unit aim(SpellEngine e, Player owner, SpellEngine.SpellInfo sp, Unit chosen) {
        Creature body = e.rules.auraTargets.forPet(sp.id(), 0) ? bodyOf(owner) : null;
        return body == null ? chosen : body;
    }

    /** Spell::CheckCast for a spell for the pet, or one that teaches it; 0 = go ahead. */
    int castError(SpellEngine e, Player owner, int grimoire) {
        Integer spell = taught.get(grimoire);
        if (spell == null) {
            Creature body = bodyOf(owner);
            return !e.rules.auraTargets.forPet(grimoire, 0) ? 0 : body == null ? SPELL_FAILED_NO_PET
                    : body.alive() ? 0 : SPELL_FAILED_TARGETS_DEAD;
        }
        Pet pet = owner.controlledPet();
        if (pet == null || !pet.summoned) {
            return SPELL_FAILED_NO_PET;
        }
        if (!pet.alive) {
            return SPELL_FAILED_TARGETS_DEAD;
        }
        if (full(e.wiring().skillLineAbilities(), pet, spell)) {
            return SPELL_FAILED_TOO_MANY_SKILLS;
        }
        SpellEngine.SpellInfo sp = e.info(spell);
        return sp == null ? SpellEngine.SPELL_FAILED_NOT_KNOWN : sp.spellLevel() > pet.level ? SPELL_FAILED_LOWLEVEL
                : e.rules.petCare.affords(e.wiring().skillLineAbilities(), pet, spell) ? 0
                : PetCare.SPELL_FAILED_TRAINING_POINTS;
    }

    /** Effect 36: the pet learns when the spell is aimed at it, else the target does. */
    public void learn(SpellEngine e, Unit caster, Unit target, SpellEngine.SpellInfo sp) {
        Integer spell = taught.get(sp.id());
        if (spell == null || !(caster instanceof Player owner)) {
            Learning.teach(e, target, sp.misc());
            return;
        }
        Pet pet = owner.controlledPet();
        List<Integer> before = pet == null ? List.of() : List.copyOf(pet.spells);
        if (castError(e, owner, sp.id()) != 0) {
            return;
        }
        int cost = e.rules.petCare.cost(e.wiring().skillLineAbilities(), pet, spell);
        if (!add(e.wiring().skillLineAbilities(), pet, spell)) {
            return;
        }
        if (pet.petType == Pet.HUNTER_PET && pet.asUnit() instanceof Creature body) {
            pet.trainingPoints -= cost;
            PetCare.show(pet, body);
            points(owner, body);
        }
        for (int known : before) {
            if (!pet.spells.contains(known) && pet.asUnit().hasAura(known)) {
                AuraRemoval.drop(e, pet.asUnit(), known, owner.session == null ? null : owner.session::send);
            }
        }
        passives(e, pet, List.of(spell));
        if (owner.session != null) {
            owner.session.send(Opcodes.SMSG_PET_SPELLS, HunterTame.encodeBar(pet));
        }
    }

    private static void points(Player owner, Creature body) {
        if (owner.session != null) {
            var pkt = UpdateBuilder.maybeCompress(UpdateBuilder.values(body, UpdateFields.UNIT_TRAINING_POINTS));
            owner.session.send(pkt.opcode(), pkt.payload());
        }
    }

    /** Pet::InitPetCreateSpells: the hunter sees at once how the passive spells of the beast are taught. */
    void shown(SpellEngine e, Player owner, Pet pet) {
        pet.spells.stream().filter(passive::contains).forEach(spell -> reveal(e, owner, spell));
    }

    /** Pet::CheckLearning: who watches his beast use a spell may find out how to teach it to another. */
    public void used(SpellEngine e, Player owner, Pet pet, int spell) {
        if (pet.petType == Pet.HUNTER_PET && e.rules.petCare.roll(e) * 100 < LEARN_CHANCE) {
            reveal(e, owner, spell);
        }
    }

    private void reveal(SpellEngine e, Player owner, int spell) {
        List<Integer> teachers = taught.entrySet().stream().filter(t -> t.getValue() == spell).map(Map.Entry::getKey)
                .sorted().toList();
        if (teachers.isEmpty() || teachers.stream().anyMatch(owner.spells::contains)) {
            return;
        }
        LearningEffects.learnSpell(e, owner, teachers.getFirst());
        if (owner.session != null) {
            SpellBook.sendLearned(owner, e.wiring().skillLineAbilities(), teachers.getFirst(), owner.session::send);
        }
    }

    /** CMSG_PET_UNLEARN: all that it learned is gone, and the points of its level and loyalty are free again. */
    public void forget(SpellEngine e, Player owner, Pet pet, Creature body) {
        for (int spell : List.copyOf(pet.spells)) {
            if (body.hasAura(spell)) {
                AuraRemoval.drop(e, body, spell, owner.session == null ? null : owner.session::send);
            }
        }
        pet.spells.clear();
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            pet.actionBar[i] = 0;
        }
        pet.trainingPoints = pet.level * (pet.loyalty - 1);
        PetCare.show(pet, body);
        points(owner, body);
    }

    /** What a demon of this kind is born with, and the bar with it. A higher rank that it learned stays. */
    void born(SpellEngine e, Pet pet) {
        if (Arrays.stream(pet.actionBar).allMatch(button -> button == 0)) {
            PetHandlerBar.seedDefaults(pet.actionBar);
        }
        SkillLineAbility ranks = e.wiring().skillLineAbilities();
        for (int spell : e.rules.pets.spellsOf(pet.entry)) {
            add(ranks, pet, spell);
        }
        for (int spell : pet.spells) {
            button(ranks, pet, spell);
        }
    }

    /** CharmInfo::InitCharmCreateSpells: a creature of the world as a pet, with the spells of its template on the bar. */
    public Pet charmed(SpellEngine e, Creature body) {
        Pet pet = taken(body);
        PetHandlerBar.seedDefaults(pet.actionBar);
        for (int spell : toControl(e, body)) {
            add(e.wiring().skillLineAbilities(), pet, spell);
        }
        return pet;
    }

    /** CharmInfo::InitPossessCreateSpells: only its attack and its spells, and nothing goes by itself. */
    public Pet possessed(SpellEngine e, Creature body) {
        Pet pet = taken(body);
        pet.possessed = true;
        pet.reactState = PetHandlerBar.REACT_PASSIVE;
        pet.commandState = PetHandlerBar.COMMAND_STAY;
        toControl(e, body).forEach(pet::learnSpell);
        PetHandlerBar.seedPossessed(pet.actionBar, pet.spells);
        return pet;
    }

    private static Pet taken(Creature body) {
        Pet pet = new Pet();
        pet.enslaved = true;
        pet.summoned = true;
        pet.petType = Pet.GUARDIAN_PET;
        pet.guid = body.guid;
        pet.entry = body.entry;
        pet.level = body.level;
        return pet;
    }

    /** The auras that a pet always has. */
    void passives(SpellEngine e, Pet pet, List<Integer> spells) {
        for (int spell : List.copyOf(spells)) {
            if (passive.contains(spell) && pet.asUnit() instanceof Creature body && !body.hasAura(spell)) {
                e.apply(body, body, e.info(spell), 0L);
            }
        }
    }

    /** AURA_INTERRUPT_FLAG_ATTACKING: the Phase Shift of an imp ends when it attacks. */
    public void attacks(SpellEngine e, Creature body, BiConsumer<Integer, byte[]> send) {
        for (Unit.Aura a : List.copyOf(body.auras)) {
            if ((e.auraInterruptFlags(a.spellId()) & ATTACKING) != 0) {
                AuraRemoval.drop(e, body, a.spellId(), send);
            }
        }
    }

    private boolean add(SkillLineAbility ranks, Pet pet, int spell) {
        for (int known : pet.spells) {
            if (known == spell || SpellBook.isLaterRank(ranks, spell, known)) {
                return false;
            }
        }
        button(ranks, pet, spell);
        pet.spells.removeIf(known -> SpellBook.isLaterRank(ranks, known, spell));
        pet.learnSpell(spell);
        return true;
    }

    /** CharmInfo::AddSpellToActionBar: in the place of its lower rank, else in an empty one. */
    private void button(SkillLineAbility ranks, Pet pet, int spell) {
        if (passive.contains(spell)) {
            return;
        }
        int empty = -1;
        for (int i = PetHandlerBar.SPELL_SLOT_START; i < PetHandlerBar.SPELL_SLOT_END; i++) {
            int held = pet.actionBar[i] & SPELL_ID_MASK;
            if (held == spell) {
                return;
            }
            if (held != 0 && SpellBook.isLaterRank(ranks, held, spell)) {
                pet.actionBar[i] = pet.actionBar[i] & ~SPELL_ID_MASK | spell;
                return;
            }
            if (held == 0 && empty < 0) {
                empty = i;
            }
        }
        if (empty >= 0) {
            pet.actionBar[empty] = spell | (onlyByHand.contains(spell) ? ACT_PASSIVE : PetHandlerBar.ACT_ENABLED) << 24;
        }
    }

    /** Pet::CanTakeMoreActiveSpells: four kinds of spells, however many ranks. */
    private boolean full(SkillLineAbility ranks, Pet pet, int spell) {
        if (passive.contains(spell)) {
            return false;
        }
        List<Integer> others = new ArrayList<>(pet.spells);
        others.removeIf(known -> passive.contains(known) || known == spell || SpellBook.isLaterRank(ranks, known, spell)
                || SpellBook.isLaterRank(ranks, spell, known));
        return others.size() >= ACTIVE_SPELLS_MAX;
    }
}
