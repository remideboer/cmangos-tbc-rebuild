package org.tbc.world.companion.role;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * How much one point of each stat is worth, for each way of fighting. The numbers are a file, so that they can change
 * without a build; what the file does not name is worth nothing, and without the file the same numbers count.
 *
 * <p>Changes when: another stat counts, or somebody fights in a way that needs weights of its own.
 * <p>Works with: {@code CompanionWorth} (adds up what an item or a buff is worth).
 */
public final class StatWeights {
    private static final Logger log = LoggerFactory.getLogger(StatWeights.class);
    static final Path FILE = Path.of("content", "companions", "stat-weights.yaml");

    /** Tank and healer follow the role; who deals damage does so with weapons or with spells. */
    public enum Style { TANK, HEALER, WEAPONS, CASTER }

    public enum Stat {
        STAMINA, ARMOR, AVOIDANCE, ATTACK_POWER, HIT, CRIT, HASTE, SPELL_DAMAGE, HEALING, INTELLECT, SPIRIT, MP5, WEAPON_DPS
    }

    private static final Map<Style, Map<Stat, Double>> DEFAULTS = Map.of(
            Style.TANK, Map.of(Stat.STAMINA, 1., Stat.ARMOR, .1, Stat.AVOIDANCE, .8, Stat.ATTACK_POWER, .2, Stat.HIT, .4,
                    Stat.CRIT, .2, Stat.WEAPON_DPS, 1.),
            Style.HEALER, Map.of(Stat.STAMINA, .3, Stat.ARMOR, .01, Stat.CRIT, .5, Stat.HASTE, .5, Stat.HEALING, .45,
                    Stat.INTELLECT, .8, Stat.SPIRIT, .6, Stat.MP5, 2.),
            Style.WEAPONS, Map.of(Stat.STAMINA, .3, Stat.ARMOR, .01, Stat.ATTACK_POWER, .5, Stat.HIT, .9, Stat.CRIT, .8,
                    Stat.HASTE, .7, Stat.WEAPON_DPS, 3.),
            Style.CASTER, Map.of(Stat.STAMINA, .3, Stat.ARMOR, .01, Stat.HIT, 1., Stat.CRIT, .6, Stat.HASTE, .7,
                    Stat.SPELL_DAMAGE, .85, Stat.INTELLECT, .4, Stat.SPIRIT, .2, Stat.MP5, .5));

    private static volatile Map<Style, Map<Stat, Double>> weights;

    private StatWeights() {
    }

    public static double of(Style style, Stat stat) {
        if (weights == null) {
            weights = read(FILE);
        }
        return weights.get(style).getOrDefault(stat, 0.);
    }

    /** The numbers of {@code file}, with the defaults for a style that it leaves out or when it cannot be read. */
    static Map<Style, Map<Stat, Double>> read(Path file) {
        Map<Style, Map<Stat, Double>> all = new EnumMap<>(DEFAULTS);
        if (!Files.isRegularFile(file)) {
            return all;
        }
        try (InputStream in = Files.newInputStream(file)) {
            Map<String, Map<String, Number>> doc = new Yaml().load(in);
            doc.forEach((style, stats) -> {
                Map<Stat, Double> own = new EnumMap<>(Stat.class);
                stats.forEach((stat, worth) -> own.put(Stat.valueOf(stat.toUpperCase(Locale.ROOT)), worth.doubleValue()));
                all.put(Style.valueOf(style), own);
            });
        } catch (Exception e) {
            log.warn("{} not read, the built-in stat weights count: {}", file, e.toString());
            return new EnumMap<>(DEFAULTS);
        }
        return all;
    }
}
