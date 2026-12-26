package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_ACTIVATE_OBJECT;
import static org.tbc.world.spell.SpellEngine.EFFECT_DESTROY_ALL_TOTEMS;
import static org.tbc.world.spell.SpellEngine.EFFECT_PERSISTENT_AREA_AURA;
import static org.tbc.world.spell.SpellEngine.EFFECT_SEND_EVENT;
import static org.tbc.world.spell.SpellEngine.EFFECT_SPAWN;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_OBJECT_SLOT1;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_OBJECT_SLOT2;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_OBJECT_WILD;
import static org.tbc.world.spell.SpellEngine.EFFECT_TRANS_DOOR;

import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;

/** Effects that create, activate or remove world objects (summons, totems, gameobjects, events). */
final class SummonEffects {

    private SummonEffects() {
    }

    private static void object(SpellEngine e, Unit caster, SpellEngine.SpellInfo sp, int slot, long now) {
        if (caster == null || !e.rules.traps.lay(e, caster, sp, slot, now)) {
            e.summonObjectSlot(caster, slot, sp.misc());
        }
    }

    static void register(EffectTable t) {
        t.register(EFFECT_ACTIVATE_OBJECT, (e, caster, target, sp, now) -> {
            GameObject go = caster instanceof Player p ? p.spellGameObjectTarget() : null;
            e.activateObject(go, sp.misc());
            return 0;
        });
        t.register(EFFECT_DESTROY_ALL_TOTEMS, (e, caster, target, sp, now) -> {
            e.rules.totems.recall(e, caster, sp);
            return 0;
        });
        t.register(EFFECT_SPAWN, (e, caster, target, sp, now) -> {
            e.spawn(caster);
            return 0;
        });
        t.register(EFFECT_SUMMON_OBJECT_SLOT1, (e, caster, target, sp, now) -> {
            object(e, caster, sp, 0, now);
            return 0;
        });
        t.register(EFFECT_SUMMON_OBJECT_SLOT2, (e, caster, target, sp, now) -> {
            object(e, caster, sp, 1, now);
            return 0;
        });
        t.register(EFFECT_SUMMON_OBJECT_WILD, (e, caster, target, sp, now) -> {
            if (caster == null || !e.rules.traps.leave(e, caster, sp, now)) {
                e.summonObjectWild(caster, sp.misc());
            }
            return 0;
        });
        t.register(EFFECT_TRANS_DOOR, (e, caster, target, sp, now) -> {
            e.rules.place(e, caster, sp, now);
            return 0;
        });
        t.register(EFFECT_SUMMON, (e, caster, target, sp, now) -> {
            org.tbc.world.spell.PetBodies.summon(e, caster, target, sp, now);
            return 0;
        });
        t.register(EFFECT_PERSISTENT_AREA_AURA, (e, caster, target, sp, now) -> {
            if (caster != null) {
                e.rules.ground.place(e, caster, target, sp, now);
            }
            return 0;
        });
        t.register(EFFECT_SEND_EVENT, (e, caster, target, sp, now) -> {
            e.sendEvent(caster, sp.misc());
            e.rules.scripts.event(caster, target, sp.misc());
            return 0;
        });
    }
}
