package org.tbc.world.spell;

import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.SheetDiff;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * What auras change on a unit reaches the clients once per world step, whichever way the aura came or went, as
 * UpdateData does in CMaNGOS. The client decides by these fields: a rogue without the byte of Stealth cannot use Sap.
 */
public final class SheetUpdates {
    private Map<Unit, SheetDiff> before = new LinkedHashMap<>();

    /** Before an effect of {@code sp}. An aura such as Mind Control changes its caster too. */
    void beforeEffect(Unit caster, Unit target, SpellEngine.SpellInfo sp) {
        if (sp.effect() == SpellEngine.EFFECT_APPLY_AURA || SpellEngine.APPLY_AREA_AURA_EFFECTS.contains(sp.effect())) {
            touch(target);
            if (caster != null) {
                touch(caster);
            }
        }
    }

    void touch(Unit unit) {
        before.computeIfAbsent(unit, SheetDiff::of);
    }

    void send(SpellRules.ScriptStart world) {
        Map<Unit, SheetDiff> due = before;
        before = new LinkedHashMap<>();
        for (Map.Entry<Unit, SheetDiff> e : List.copyOf(due.entrySet())) {
            GameMap map = world.mapOf(e.getKey());
            if (map != null) {
                e.getValue().send(map);
            }
        }
    }
}
