package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.nio.file.Files;
import java.nio.file.Path;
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
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * "Tamed Pet Passive" (Pet::LearnPetPassives): the passive spells of a family of pets. Some make a cat bite harder
 * than a boar; most are worth nothing by themselves, and the talents of the owner give them their amount, such as
 * Unleashed Fury and Unholy Power. CreatureFamily.dbc has the skill lines of a family, and SkillLineAbility.dbc their
 * spells.
 *
 * <p>Changes when: another passive spell of a pet has to count.
 * <p>Works with: {@link SpellRules} (holds it), {@link Pet} (what it puts them on), {@link SpellMods} (talents of the
 * owner), {@code SkillLineAbility} and {@link DbcFile} (which spells a family has).
 */
public final class PetPassives {
    private static final Logger log = LoggerFactory.getLogger(PetPassives.class);
    /** SPELL_ATTR_IS_ABILITY, PASSIVE, DO_NOT_DISPLAY and DO_NOT_LOG. */
    private static final int KIND = 0x1D0;
    private static final int FAMILY_SKILL = 5;
    private static final int FAMILY_SKILLS = 2;
    private static final int ABILITY_SKILL = 1;
    private static final int ABILITY_SPELL = 2;

    /** Frenzy, and Ferocious Inspiration: what the talent makes of a critical hit of the pet. */
    private static final int FRENZY = 20784;
    private static final int FRENZIED = 19615;
    private static final int INSPIRATION = 34457;
    private static final int INSPIRED = 34456;

    private final Map<Integer, Set<Integer>> skillsOf = new HashMap<>();
    private final Map<Integer, Set<Integer>> spellsOf = new HashMap<>();
    private final Set<Integer> passive = new HashSet<>();

    /** All pets of {@code family} have {@code spell}. */
    public void put(int family, int spell) {
        skillsOf.computeIfAbsent(family, k -> new HashSet<>()).add(-family);
        spellsOf.computeIfAbsent(-family, k -> new HashSet<>()).add(spell);
        passive.add(spell);
    }

    /** After a new talent, another level or another pet. True: something changed. */
    public boolean refresh(SpellEngine e, Player owner, Pet pet, Creature body) {
        Map<Integer, List<SpellInfo>> due = due(e, owner, body);
        if (pet.passivesOn == body && due.equals(pet.passives)) {
            return false;
        }
        boolean whole = body.health() == body.maxHealth();
        takeOff(e, pet, body);
        due.forEach((spell, effects) -> {
            body.applied.begin(spell);
            for (int i = 0; i < effects.size(); i++) {
                if (worth(effects.get(i))) {
                    AuraModifiers.fixed(e, body, effects.get(i), i);
                }
            }
        });
        pet.passivesOn = body;
        pet.passives = due;
        if (whole) {
            body.setHealth(body.maxHealth());
        }
        return true;
    }

    /** Before the body gets the values of another level. */
    public void takeOff(SpellEngine e, Pet pet, Creature body) {
        if (pet.passivesOn == body) {
            pet.passives.keySet().forEach(spell -> e.unapplyAura(body, spell));
        }
        pet.passivesOn = null;
        pet.passives = Map.of();
    }

    private Map<Integer, List<SpellInfo>> due(SpellEngine e, Player owner, Creature body) {
        Map<Integer, List<SpellInfo>> due = new TreeMap<>();
        for (int spell : of(e, body.entry)) {
            List<SpellInfo> effects = new ArrayList<>();
            if (e.info(spell) != null) {
                effects.add(SpellMods.valued(e, owner, e.info(spell), 0));
            }
            List<SpellInfo> more = e.extraEffectsOf(spell);
            for (int i = 0; more != null && i < more.size(); i++) {
                effects.add(SpellMods.valued(e, owner, more.get(i), i + 1));
            }
            if (effects.stream().anyMatch(PetPassives::worth)) {
                due.put(spell, effects);
            }
        }
        return due;
    }

    /** Without the talent most are worth nothing. A proc is for {@link #crit}. */
    private static boolean worth(SpellInfo sp) {
        return sp.effect() == SpellEngine.EFFECT_APPLY_AURA && sp.aura() != AuraEngine.SPELL_AURA_PROC_TRIGGER_SPELL
                && TriggeredSpells.worth(sp) != 0;
    }

    private Set<Integer> of(SpellEngine e, int entry) {
        CreatureTemplate t = e.objectMgr() == null ? null : e.objectMgr().creature(entry);
        Set<Integer> all = new TreeSet<>();
        for (int skill : t == null ? Set.<Integer>of() : skillsOf.getOrDefault(t.family(), Set.of())) {
            spellsOf.getOrDefault(skill, Set.of()).stream().filter(passive::contains).forEach(all::add);
        }
        return all;
    }

    /** The pet struck a critical blow: 0, or the spell with which it frenzies. The group of its owner does more damage. */
    public int crit(SpellEngine e, GameMap map, Player owner, Creature body, long nowMs) {
        Set<Integer> has = of(e, body.entry);
        if (answers(e, owner, has, INSPIRATION, INSPIRED)) {
            // Its amount comes from the talent too, by way of the caster.
            e.rules.enchants.spread(e, owner, map, owner, e.info(INSPIRED), nowMs, Procs.wire(owner));
        }
        return answers(e, owner, has, FRENZY, FRENZIED) ? FRENZIED : 0;
    }

    private static boolean answers(SpellEngine e, Player owner, Set<Integer> has, int passive, int with) {
        int chance = !has.contains(passive) || e.info(with) == null ? 0
                : SpellMods.apply(owner, passive, SpellModifiers.SPELLMOD_CHANCE_OF_SUCCESS, 0);
        return chance >= 100 || chance > 0 && e.missRoll.getAsDouble() * 100 < chance;
    }

    public void load(Path dataDir) {
        Path dbc = dataDir == null ? null : dataDir.resolve("dbc");
        Path families = dbc == null ? null : dbc.resolve("CreatureFamily.dbc");
        Path abilities = dbc == null ? null : dbc.resolve("SkillLineAbility.dbc");
        if (dbc == null || !Files.isRegularFile(families) || !Files.isRegularFile(abilities)) {
            log.warn("CreatureFamily.dbc or SkillLineAbility.dbc not found: talents do not make a pet stronger");
            return;
        }
        try {
            for (int[] row : DbcFile.load(families).records) {
                Arrays.stream(row, FAMILY_SKILL, FAMILY_SKILL + FAMILY_SKILLS).filter(skill -> skill > 0)
                        .forEach(skill -> skillsOf.computeIfAbsent(row[0], k -> new HashSet<>()).add(skill));
            }
            for (int[] row : DbcFile.load(abilities).records) {
                spellsOf.computeIfAbsent(row[ABILITY_SKILL], k -> new HashSet<>()).add(row[ABILITY_SPELL]);
            }
        } catch (Exception e) {
            log.warn("passive spells of pets not loaded: {}", e.getMessage());
        }
    }

    void load(Connection c) {
        try (Statement st = c.createStatement(); ResultSet rs = st.executeQuery(
                "SELECT Id FROM spell_template WHERE (Attributes & " + KIND + ") = " + KIND)) {
            while (rs.next()) {
                passive.add(rs.getInt(1));
            }
        } catch (SQLException e) {
            log.warn("passive spells of pets not loaded: {}", e.getMessage());
        }
    }
}
