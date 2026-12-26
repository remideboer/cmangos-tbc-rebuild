package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.spell.SpellEngine.SpellInfo;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/** The "Chance on hit" lines of a weapon. CMaNGOS Player::CastItemCombatSpell. */
public final class ChanceOnHit {
    private static final Logger log = LoggerFactory.getLogger(ChanceOnHit.class);
    /** ItemPrototype.h ITEM_SPELLTRIGGER_CHANCE_ON_HIT. */
    private static final int TRIGGER = 2;
    private static final int ALWAYS = 100;
    /** Procs per minute of an item: percent for each millisecond of weapon speed. */
    private static final float PER_MINUTE = 1 / 600f;

    /** spell_template ProcChance; 101 and a spell without a row leave it to the speed of the weapon. */
    private final Map<Integer, Integer> chances = new HashMap<>();

    public void putChance(int spellId, int percent) {
        chances.put(spellId, percent);
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, ProcChance FROM spell_template WHERE ProcChance BETWEEN 0 AND "
                     + ALWAYS)) {
            while (rs.next()) {
                putChance(rs.getInt("Id"), rs.getInt("ProcChance"));
            }
        } catch (Exception e) {
            log.warn("proc chances not loaded, weapons use their speed: {}", e.getMessage());
        }
    }

    void hit(SpellEngine e, Player attacker, GameMap map, Unit victim, Item weapon, long nowMs,
            BiConsumer<Integer, byte[]> send) {
        ItemTemplate t = e.objectMgr() == null ? null : e.objectMgr().item(weapon.entry);
        for (int i = 0; t != null && i < t.spellId.length && victim.alive(); i++) {
            SpellInfo sp = t.spellTrigger[i] == TRIGGER ? e.info(t.spellId[i]) : null;
            if (sp != null && !(givesAttacks(e, sp) && attacker.extraAttacks() > 0)
                    && e.missRoll.getAsDouble() * 100 < chance(t, i)) {
                e.rules.enchants.spread(e, attacker, map, victim, sp, nowMs, send);
            }
        }
    }

    private float chance(ItemTemplate weapon, int line) {
        if (weapon.spellPerMinute[line] > 0) {
            return weapon.delay * weapon.spellPerMinute[line] * PER_MINUTE;
        }
        Integer fixed = chances.get(weapon.spellId[line]);
        return fixed != null ? fixed : weapon.delay * WeaponEnchants.WEAPON_PROC_PER_SECOND / 1000f;
    }

    /** An extra attack does not earn the next one. */
    static boolean givesAttacks(SpellEngine e, SpellInfo sp) {
        List<SpellInfo> extras = e.extraEffectsOf(sp.id());
        return sp.effect() == SpellEngine.EFFECT_ADD_EXTRA_ATTACKS
                || extras != null && extras.stream().anyMatch(x -> x.effect() == SpellEngine.EFFECT_ADD_EXTRA_ATTACKS);
    }
}
