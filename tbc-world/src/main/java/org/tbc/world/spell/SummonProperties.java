package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.gamedata.SpellTemplate;
import org.tbc.world.gamedata.SpellTemplates;
import org.tbc.world.net.wow8606.DbcFile;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** What a summoned creature is to its summoner: SummonProperties.dbc, by EffectMiscValueB of effect 28. */
public final class SummonProperties {
    private static final Logger log = LoggerFactory.getLogger(SummonProperties.class);
    /** DBCEnums.h SummonPropGroup and UnitNameSummonTitle. */
    private static final int GROUP_FRIENDLY = 1;
    private static final int TITLE_PET = 1;
    private static final int TITLE_GUARDIAN = 2;
    private static final int GROUP = 1;
    private static final int TITLE = 3;
    private static final int SLOT = 4;
    private static final int TITLE_TOTEM = 4;

    private static final int GROUP_PETS = 2;
    private static final int TITLE_SMALL = 5;
    /** A battle standard: the amount of the effect is its health. */
    private static final int STANDARD = 121;

    /** Spell::EffectSummonType: what a player gets. */
    enum Kind { UNKNOWN, PET, GUARDIAN, SMALL, STANDARD, WILD }

    private record Summon(int spell, int creature) {
    }

    private final Set<Integer> guardians = new HashSet<>();
    private final Set<Integer> siding = new HashSet<>();
    private final Map<Integer, Kind> kinds = new HashMap<>();
    private final Map<Summon, Integer> properties = new HashMap<>();
    /** Property to element: 1 fire, 2 earth, 3 water, 4 air. These four hold for an engine without the file too. */
    private final Map<Integer, Integer> totems = new HashMap<>(Map.of(63, 1, 81, 2, 82, 3, 83, 4));

    public void put(int property, int group, int title) {
        if (group == GROUP_FRIENDLY || group == GROUP_PETS) {
            siding.add(property);
        }
        if (group <= GROUP_FRIENDLY && (title == TITLE_PET || title == TITLE_GUARDIAN)) {
            guardians.add(property);
        }
        if (group == GROUP_PETS) {
            kinds.put(property, Kind.PET);
        } else if (group <= GROUP_FRIENDLY) {
            kinds.put(property, property == STANDARD ? Kind.STANDARD : title == TITLE_SMALL ? Kind.SMALL
                    : guardians.contains(property) ? Kind.GUARDIAN : Kind.WILD);
        }
    }

    void putTotem(int property, int title, int slot) {
        if (title == TITLE_TOTEM && slot > 0 && slot <= Totems.SLOTS) {
            totems.put(property, slot);
        }
    }

    /** 1 to 4 for a totem, 0 for anything else. */
    int totem(int spell, int creature) {
        return totems.getOrDefault(properties.getOrDefault(new Summon(spell, creature), 0), 0);
    }

    /** An NPC sets down a ward or a totem without an element too: any number of them stand at once. */
    boolean ward(int spell, int creature) {
        Kind kind = kind(spell, creature);
        return kind == Kind.STANDARD || kind == Kind.GUARDIAN;
    }

    public void bind(int spell, int creature, int property) {
        properties.put(new Summon(spell, creature), property);
    }

    Kind kind(int spell, int creature) {
        return kinds.getOrDefault(properties.getOrDefault(new Summon(spell, creature), 0), Kind.UNKNOWN);
    }

    /** Spell::DoSummonGuardian instead of DoSummonWild: it fights beside its summoner. */
    boolean guardian(int spell, int creature) {
        return guardians.contains(properties.getOrDefault(new Summon(spell, creature), 0));
    }

    /** Spell::DoSummonPet: one at a time, of the level of its summoner. */
    boolean pet(int spell, int creature) {
        return kind(spell, creature) == Kind.PET;
    }

    /** SUMMON_PROP_GROUP_FRIENDLY and PETS: it takes the faction of its summoner, whether it fights along or not. */
    boolean sides(int spell, int creature) {
        return siding.contains(properties.getOrDefault(new Summon(spell, creature), 0));
    }

    /** Without the file every creature an NPC summons minds its own business. */
    public void load(Path dataDir) {
        Path file = dataDir == null ? null : dataDir.resolve("dbc").resolve("SummonProperties.dbc");
        if (file == null || !Files.isRegularFile(file)) {
            log.warn("SummonProperties.dbc not found: summoned creatures do not help their summoner");
            return;
        }
        try {
            for (int[] row : DbcFile.load(file).records) {
                put(row[0], row[GROUP], row[TITLE]);
                putTotem(row[0], row[TITLE], row[SLOT]);
            }
        } catch (Exception e) {
            log.warn("SummonProperties.dbc not loaded: {}", e.getMessage());
        }
    }

    void load(SpellTemplates spells) {
        for (int i = 0; i < SpellTemplate.EFFECTS; i++) {
            for (SpellTemplate s : spells) {
                if (s.effect(i).kind() == SpellEngine.EFFECT_SUMMON) {
                    bind(s.id(), s.effect(i).misc(), s.effect(i).miscB());
                }
            }
        }
    }
}
