package org.tbc.world.spell.effects;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.DynamicObject;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.PetBodies;
import org.tbc.world.spell.SpellInfo;
import org.tbc.world.spell.SpellTransmitted;
import org.tbc.world.spell.SummonProperties;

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

import org.tbc.world.entity.Unit;
import org.tbc.world.spell.SpellEngine;

/**
 * Effects that put something in the world or take it away: creatures, totems, traps, objects, areas, and the events of
 * a script.
 *
 * <p>Changes when: a spell effect puts something else in the world.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link PetBodies} (creatures),
 * {@link SpellTransmitted} (objects), {@code Traps}, {@code Totems} and {@code GroundAreas} (which go first).
 */
public final class SummonEffects {

    private SummonEffects() {
    }

    private static void object(SpellEngine e, Unit caster, SpellInfo sp, int slot, long now) {
        if (caster == null || !e.rules.traps.lay(e, caster, sp, slot, now)) {
            summonObjectSlot(caster, slot, sp.misc());
        }
    }

    static void register(EffectTable t) {
        t.register(EFFECT_ACTIVATE_OBJECT, (e, caster, target, sp, now) -> {
            // SpellCastFinish does it once the cast is through, with the object that this effect is for.
            return 0;
        });
        t.register(EFFECT_DESTROY_ALL_TOTEMS, (e, caster, target, sp, now) -> {
            e.rules.totems.recall(e, caster, sp);
            return 0;
        });
        t.register(EFFECT_SPAWN, (e, caster, target, sp, now) -> {
            spawn(caster);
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
                summonObjectWild(caster, sp.misc());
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
            sendEvent(caster, sp.misc());
            e.rules.scripts.event(caster, target, sp.misc());
            return 0;
        });
    }

    /** Effect 46 — SPELL_EFFECT_SPAWN. CMaNGOS RemoveFlag UNIT_FLAG_SPAWNING on m_caster. 15750. */
    public static void spawn(Unit caster) {
        if (caster == null) {
            return;
        }
        caster.clearSpawningFlag();
    }

    /**
     * Effects 104/105 — SPELL_EFFECT_SUMMON_OBJECT_SLOT1/2. CMaNGOS EffectSummonObject slots 0/1.
     * Freezing Trap 1499 misc GO 2561. Player SMSG_TOTEM_CREATED.
     */
    public static void summonObjectSlot(Unit caster, int slot, int goEntry) {
        if (caster == null || goEntry <= 0 || slot < 0 || slot >= Unit.MAX_OBJECT_SLOT) {
            return;
        }
        if (caster.objectSlot(slot) != null) {
            caster.setObjectSlot(slot, null);
        }
        GameObject go = new GameObject();
        go.entry = goEntry;
        go.guid = Guid.HIGH_GAMEOBJECT | (caster.guid & 0xFFFFFFFFL);
        go.relocate(caster.x, caster.y, caster.z, caster.o);
        caster.setObjectSlot(slot, go);
        if (caster instanceof Player p) {
            p.setLastTotemCreated(slot, go.guid);
        }
    }

    /**
     * Effect 76 — SPELL_EFFECT_SUMMON_OBJECT_WILD. CMaNGOS EffectSummonObjectWild:
     * GO at caster, no object slot. Summon Rusty Chest 6464 misc 19021.
     */
    public static void summonObjectWild(Unit caster, int goEntry) {
        if (caster == null || goEntry <= 0) {
            return;
        }
        GameObject go = new GameObject();
        go.entry = goEntry;
        go.guid = Guid.HIGH_GAMEOBJECT | (caster.guid & 0xFFFFFFFFL);
        go.relocate(caster.x, caster.y, caster.z, caster.o);
        caster.setLastWildObject(go);
    }

    /**
     * Effect 50 — SPELL_EFFECT_TRANS_DOOR. CMaNGOS EffectTransmitted: GO at caster on the map.
     * Lightwell 724 misc GO 181102. Basic Campfire 818 → GO 29784 cooking SPELL_FOCUS.
     * No object slot (unlike SLOT1/2).
     */
    public static void transmitted(SpellEngine e, Unit caster, int goEntry) {
        SpellTransmitted.place(e, caster, goEntry);
    }

    /**
     * Effect 28 — SPELL_EFFECT_SUMMON. CMaNGOS EffectSummonType: creature at caster.
     * Eye of Kilrogg 126 misc 4277. SummonProperties DBC later.
     */
    public static void summon(SpellEngine e, Unit caster, int creatureEntry) {
        if (caster == null || creatureEntry <= 0) {
            return;
        }
        Creature summoned = new Creature();
        summoned.entry = creatureEntry;
        summoned.guid = PetBodies.nextCreatureGuid();
        summoned.relocate(caster.x, caster.y, caster.z, caster.o);
        caster.setLastSummon(summoned);
        PetBodies.placeGuardian(e, caster, summoned);
    }

    /**
     * Effect 27 — SPELL_EFFECT_PERSISTENT_AREA_AURA. CMaNGOS EffectPersistentAA:
     * dynobject at dest (caster xyz stand-in). Blizzard 10 EffectRadiusIndex1 is 0.
     */
    public static void persistentAreaAura(Unit caster, int spellId, float x, float y, float z, float radius) {
        if (caster == null || spellId <= 0) {
            return;
        }
        DynamicObject dyn = new DynamicObject();
        dyn.spellId = spellId;
        dyn.radius = radius;
        dyn.guid = Guid.HIGH_DYNAMICOBJECT | (caster.guid & 0xFFFFFFFFL);
        dyn.relocate(x, y, z, 0f);
        dyn.setInt(UpdateFields.OBJECT_FIELD_ENTRY, spellId);
        dyn.setGuid(UpdateFields.DYNAMICOBJECT_CASTER, caster.guid);
        dyn.setInt(UpdateFields.DYNAMICOBJECT_BYTES, DynamicObject.DYNAMIC_OBJECT_AREA_SPELL);
        dyn.setInt(UpdateFields.DYNAMICOBJECT_SPELLID, spellId);
        dyn.setFloat(UpdateFields.DYNAMICOBJECT_RADIUS, radius);
        dyn.setFloat(UpdateFields.DYNAMICOBJECT_POS_X, x);
        dyn.setFloat(UpdateFields.DYNAMICOBJECT_POS_Y, y);
        dyn.setFloat(UpdateFields.DYNAMICOBJECT_POS_Z, z);
        caster.setLastDynObject(dyn);
    }

    /**
     * Effect 61 — SPELL_EFFECT_SEND_EVENT. CMaNGOS StartEvents_Event(misc).
     * Summon Myzrael 4141 misc event 420. dbscripts_on_event later.
     */
    public static void sendEvent(Unit caster, int eventId) {
        if (caster == null || eventId <= 0) {
            return;
        }
        caster.setLastSendEvent(eventId);
    }
}
