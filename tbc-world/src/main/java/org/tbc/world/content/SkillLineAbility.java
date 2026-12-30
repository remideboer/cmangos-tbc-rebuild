package org.tbc.world.content;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.classless.ClasslessCharacterPolicy;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.training.FreeEquipment;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which spell belongs to which skill, from SkillLineAbility.dbc: when a recipe turns yellow, green or grey, which
 * spell takes the place of which, and what race or class may learn it (CMaNGOS Player::IsSpellFitByClassAndRace).
 * Columns: skillId[1], spellId[2], racemask[3], classmask[4], learnOnGet[9], max_value[10], min_value[11].
 *
 * <p>Changes when: another column of the file is needed, or its rows are looked up in another way.
 * <p>Works with: {@link ObjectMgr} (holds it), {@link DbcFile} (reads the file), {@code Learning},
 * {@link CreateSkillApplier} and {@code AuraStacking} (ask it), {@link FreeEquipment} (a setting that opens skills to
 * all).
 */
public final class SkillLineAbility {
    private static final Logger log = LoggerFactory.getLogger(SkillLineAbility.class);

    /** Rough Sharpening Stone — classic/TBC blacksmithing recipe (spell 2660, skill 164). */
    public static final int SPELL_ROUGH_SHARPENING_STONE = 2660;
    public static final int SKILL_BLACKSMITHING = 164;

    public record Entry(int skillId, int spellId, int minValue, int maxValue, int classMask, int raceMask,
                        int learnOnGet, int forwardSpell) {
        public Entry(int skillId, int spellId, int minValue, int maxValue, int classMask, int raceMask,
                     int learnOnGet) {
            this(skillId, spellId, minValue, maxValue, classMask, raceMask, learnOnGet, 0);
        }

        public Entry(int skillId, int spellId, int minValue, int maxValue, int classMask, int raceMask) {
            this(skillId, spellId, minValue, maxValue, classMask, raceMask, 0, 0);
        }

        public Entry(int skillId, int spellId, int minValue, int maxValue) {
            this(skillId, spellId, minValue, maxValue, 0, 0, 0, 0);
        }
    }

    /** CMaNGOS ABILITY_LEARNED_ON_GET_PROFESSION_SKILL. */
    public static final int LEARN_ON_GET_PROFESSION = 1;

    /** What a spell with SPELL_EFFECT_SKILL gives: 1 for an apprentice, 5 for a master. */
    public record Rank(int skill, int step) {}

    /** Spell id to rank (SpellMgr::LoadSpellLearnSkills), from spell_template. */
    public final Map<Integer, Rank> ranks = new HashMap<>();

    private final Map<Integer, List<Entry>> bySpellId = new HashMap<>();
    private final Map<Integer, List<Entry>> bySkillId = new HashMap<>();

    public static SkillLineAbility seeded() {
        SkillLineAbility c = new SkillLineAbility();
        // SkillLineAbility.dbc: orange below min_value, grey at/above max_value (Rough Sharpening Stone).
        c.put(SPELL_ROUGH_SHARPENING_STONE, SKILL_BLACKSMITHING, 1, 40);
        // Starter cooking recipes (skill 185) — apprentice orange band.
        c.put(CreateSecondaries.SPELL_CHARRED_WOLF_MEAT, Content.SKILL_COOKING, 1, 40);
        c.put(CreateSecondaries.SPELL_ROASTED_BOAR_MEAT, Content.SKILL_COOKING, 1, 45);
        c.put(CreateSecondaries.SPELL_HERB_BAKED_EGG, Content.SKILL_COOKING, 1, 50);
        return c;
    }

    public void put(int spellId, int skillId, int minValue, int maxValue) {
        put(spellId, skillId, minValue, maxValue, 0, 0);
    }

    public void put(int spellId, int skillId, int minValue, int maxValue, int classMask, int raceMask) {
        put(spellId, skillId, minValue, maxValue, classMask, raceMask, 0);
    }

    public void put(int spellId, int skillId, int minValue, int maxValue, int classMask, int raceMask,
                    int learnOnGet) {
        put(spellId, skillId, minValue, maxValue, classMask, raceMask, learnOnGet, 0);
    }

    public void put(int spellId, int skillId, int minValue, int maxValue, int classMask, int raceMask,
                    int learnOnGet, int forwardSpell) {
        if (spellId == 0 || skillId == 0) {
            return;
        }
        Entry entry = new Entry(skillId, spellId, minValue, maxValue, classMask, raceMask, learnOnGet, forwardSpell);
        bySpellId.computeIfAbsent(spellId, k -> new ArrayList<>()).add(entry);
        bySkillId.computeIfAbsent(skillId, k -> new ArrayList<>()).add(entry);
    }

    /**
     * First gather cast on the skill: not learned-on-get, and not a later rank
     * (no other row lists it as {@code forward_spellid}). Lowest spell id wins.
     */
    public int baseGatherSpell(int skillId) {
        List<Entry> list = bySkillId.get(skillId);
        if (list == null || list.isEmpty()) {
            return 0;
        }
        java.util.Set<Integer> laterRanks = new java.util.HashSet<>();
        for (Entry e : list) {
            if (e.forwardSpell() != 0) {
                laterRanks.add(e.forwardSpell());
            }
        }
        int best = 0;
        for (Entry e : list) {
            if (e.learnOnGet() != 0 || laterRanks.contains(e.spellId())) {
                continue;
            }
            if (best == 0 || e.spellId() < best) {
                best = e.spellId();
            }
        }
        return best;
    }

    /** Spells CMaNGOS teaches when the profession skill is first gained. */
    public List<Integer> learnedOnProfessionGet(int skillId) {
        List<Entry> list = bySkillId.get(skillId);
        if (list == null || list.isEmpty()) {
            return List.of();
        }
        List<Integer> spells = new ArrayList<>();
        for (Entry e : list) {
            if (e.learnOnGet() == LEARN_ON_GET_PROFESSION) {
                spells.add(e.spellId());
            }
        }
        return spells;
    }

    /** Every spell that belongs to a skill. */
    List<Integer> spellsOf(int skillId) {
        return bySkillId.getOrDefault(skillId, List.of()).stream().map(Entry::spellId).distinct().toList();
    }

    /** All rows for a spell (CMaNGOS GetSkillLineAbilityMapBoundsBySpellId). */
    public List<Entry> entriesBySpell(int spellId) {
        List<Entry> list = bySpellId.get(spellId);
        return list == null ? List.of() : List.copyOf(list);
    }

    public Entry bySpell(int spellId) {
        List<Entry> list = bySpellId.get(spellId);
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    public int size() {
        return bySpellId.values().stream().mapToInt(List::size).sum();
    }

    /**
     * CMaNGOS Player::IsSpellFitByClassAndRace (trainer list / view mode).
     * No SkillLineAbility rows → true. Classless → always true.
     */
    public boolean fitsClassAndRace(Player p, int spellId) {
        if (p == null || spellId <= 0) {
            return true;
        }
        if (ClasslessCharacterPolicy.isClassless(p) || FreeEquipment.opens(p, spellId)) {
            return true;
        }
        List<Entry> bounds = bySpellId.get(spellId);
        if (bounds == null || bounds.isEmpty()) {
            return true;
        }
        int raceMask = p.race <= 0 ? 0 : 1 << (p.race - 1);
        int classMask = p.clazz <= 0 ? 0 : 1 << (p.clazz - 1);
        for (Entry e : bounds) {
            if (e.raceMask() != 0 && (e.raceMask() & raceMask) == 0) {
                continue;
            }
            if (e.classMask() != 0 && (e.classMask() & classMask) == 0) {
                continue;
            }
            // SkillRaceClassInfo NOT_TRAINABLE not loaded — matching SLA is enough (CMaNGOS returns true).
            return true;
        }
        return false;
    }

    /** Load DataDir/dbc/SkillLineAbility.dbc when present; keeps seeds for missing file. */
    public void loadFromDataDir(Path dataDir) {
        if (dataDir == null) {
            return;
        }
        Path file = dataDir.resolve("dbc").resolve("SkillLineAbility.dbc");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            DbcFile dbc = DbcFile.load(file);
            bySpellId.clear();
            bySkillId.clear();
            for (int[] row : dbc.records) {
                if (row.length < 12) {
                    continue;
                }
                int skillId = row[1];
                int spellId = row[2];
                int raceMask = row[3];
                int classMask = row[4];
                int forwardSpell = row[8];
                int learnOnGet = row[9];
                int maxValue = row[10];
                int minValue = row[11];
                put(spellId, skillId, minValue, maxValue, classMask, raceMask, learnOnGet, forwardSpell);
            }
            log.info("loaded {} SkillLineAbility rows", size());
        } catch (Exception e) {
            log.warn("SkillLineAbility.dbc load failed: {}", e.getMessage());
        }
    }
}
