package org.tbc.world.script;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.scripting.ScriptHost;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Which scripts this server has: by name from the database, a boss with its spells, or a file in Lua. A name without a
 * script is reported once, and its creature falls back to an ordinary brain.
 *
 * <p>Changes when: a boss with fixed intervals is added. A boss with more to it is a file in {@code content/bosses}.
 * <p>Works with: {@link ScriptNames} (the known names), {@link BossScript} (the simple bosses), {@link ScriptHost}
 * (the files), {@code FactorySelector} (asks for the script of a creature).
 */
public final class ScriptRegistry {
    private static final Logger log = LoggerFactory.getLogger(ScriptRegistry.class);
    /** Scripts from {@code content/bosses} and {@code content/scripts}. */
    public final ScriptHost host = new ScriptHost();
    private final Map<String, BossScript> factories = new HashMap<>();
    private final Set<String> known = new TreeSet<>();
    private final Set<String> missing = new TreeSet<>();
    private boolean reported;

    public ScriptRegistry() {
        for (String n : ScriptNames.ALL) {
            known.add(n);
        }
        registerGruul();
        registerCurator();
        registerMagtheridon();
        registerKarathress();
        registerAlar();
        registerAnetheron();
        registerNajentus();
        registerClassKeys();
    }

    private void registerGruul() {
        // spec/05-domain/scripts/gruuls_lair.md — SPELL_GROWTH 36300 every 30s is P0
        factories.put("boss_gruul", new BossScript("boss_gruul", 565, List.of(
                new BossScript.Action("SPELL_GROWTH", 36300, 30_000, true),
                new BossScript.Action("SPELL_CAVE_IN", 36240, 10_000, false),
                new BossScript.Action("SPELL_GROUND_SLAM", 33525, 35_000, false),
                new BossScript.Action("SPELL_REVERBERATION", 36297, 115_000, false),
                new BossScript.Action("SPELL_HURTFUL_STRIKE", 33812, 6_000, false)
        )));
        factories.put("boss_high_king_maulgar", new BossScript("boss_high_king_maulgar", 565, List.of(
                new BossScript.Action("SPELL_ARCING_SMASH", 39144, 8_000, false),
                new BossScript.Action("SPELL_MIGHTY_BLOW", 33230, 15_000, false),
                new BossScript.Action("SPELL_WHIRLWIND", 33238, 30_000, true)
        )));
    }

    private void registerCurator() {
        // karazhan.md — CURATOR_ACTION_HATEFUL_BOLT 15000u / SPELL_HATEFUL_BOLT 30383 (TP-SL31-002)
        factories.put("boss_curator", new BossScript("boss_curator", 532, List.of(
                new BossScript.Action("SPELL_HATEFUL_BOLT", 30383, 15_000, false),
                new BossScript.Action("SPELL_ASTRAL_FLARE", 30236, 11_000, false)
        )));
    }

    private void registerMagtheridon() {
        // magtheridons_lair.md — SPELL_BLASTNOVA 30616 (TP-SL31-003); interval from spell list (not seeded)
        factories.put("boss_magtheridon", new BossScript("boss_magtheridon", 544, List.of(
                new BossScript.Action("SPELL_BLASTNOVA", 30616, 0, true),
                new BossScript.Action("SPELL_CLEAVE", 30619, 0, false)
        )));
    }

    private void registerKarathress() {
        // serpentshrine.md — SPELL_CATACLYSMIC_BOLT 38441 (TP-SL31-004)
        factories.put("boss_fathomlord_karathress", new BossScript("boss_fathomlord_karathress", 548, List.of(
                new BossScript.Action("SPELL_CATACLYSMIC_BOLT", 38441, 0, false),
                new BossScript.Action("SPELL_ENRAGE", 24318, 0, true)
        )));
    }

    private void registerAlar() {
        // the_eye.md — SPELL_FLAME_BUFFET 34121 (TP-SL31-005)
        factories.put("boss_alar", new BossScript("boss_alar", 550, List.of(
                new BossScript.Action("SPELL_FLAME_BUFFET", 34121, 0, false),
                new BossScript.Action("SPELL_FLAME_QUILLS", 34229, 0, false)
        )));
    }

    private void registerAnetheron() {
        // hyjal.md — ANETHERON_ACTION_CARRION_SWARM 20000 / SPELL_CARRION_SWARM 31306 (TP-SL31-006)
        factories.put("boss_anetheron", new BossScript("boss_anetheron", 534, List.of(
                new BossScript.Action("SPELL_CARRION_SWARM", 31306, 20_000, false),
                new BossScript.Action("SPELL_ENRAGE", 26662, 600_000, true)
        )));
    }

    private void registerNajentus() {
        // black_temple.md — SPELL_IMPALING_SPINE 39837 (TP-SL31-007); timer is GetInitialActionTimer (not a literal)
        factories.put("boss_najentus", new BossScript("boss_najentus", 564, List.of(
                new BossScript.Action("SPELL_IMPALING_SPINE", 39837, 0, false)
        )));
    }

    private void registerClassKeys() {
        // Keys exist; algorithms live in ClassScripts.
        known.add("spell_warrior_execute");
        known.add("spell_warrior_execute_damage");
        known.add("spell_unstable_affliction");
    }

    public boolean knows(String name) {
        return name != null && known.contains(name);
    }

    public BossScript create(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        BossScript proto = factories.get(name);
        if (proto != null) {
            return new BossScript(proto.scriptName, proto.mapId, proto.actions);
        }
        if (!known.contains(name)) {
            if (missing.add(name) && reported) {
                report(name);
            }
            return null;
        }
        // Known from spec but not a timer-table boss: empty script still resolves.
        return new BossScript(name, 0, List.of());
    }

    /** Names without any script, once the {@link #host} had its turn: the spawns come before it. */
    public void reportMissing() {
        reported = true;
        missing.forEach(this::report);
    }

    private void report(String name) {
        if (!host.scripted(name)) {
            log.warn("unknown ScriptName {}, falling back to generic AI", name);
        }
    }

    public int size() {
        return known.size();
    }
}
