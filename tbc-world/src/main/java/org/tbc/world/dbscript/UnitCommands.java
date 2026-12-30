package org.tbc.world.dbscript;

import org.tbc.common.WowBuffer;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.ItemTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraRemoval;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.world.World;

import java.util.stream.IntStream;

/**
 * Steps that change how a unit looks, speaks, stands or fights.
 *
 * <p>Changes when: a script has to change something else about a unit.
 * <p>Works with: {@link DbScripts} (calls it for a step), {@link ScriptTargets} (which unit), {@link DbScriptData}
 * (the lines to choose from), {@link ScriptSpace} (shows it to who is near), {@code CreatureCasts} and
 * {@code CrowdControl} (take off auras with it).
 */
public final class UnitCommands {
    private static final int UNIT_BYTE1_FLAG_FLY_ANIM = 0x02;
    private static final int FLAG_REMOVE = 0;
    private static final int FLAG_ADD = 1;

    private UnitCommands() {}

    /** @return false when the command belongs to another group */
    static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        switch (step.command()) {
            case ScriptCommand.TALK -> talk(world, map, step, source, target);
            case ScriptCommand.CAST_SPELL -> cast(world, map, step, source, target);
            case ScriptCommand.FIELD_SET, ScriptCommand.FLAG_SET, ScriptCommand.FLAG_REMOVE ->
                    setField(map, step, source);
            case ScriptCommand.EMOTE, ScriptCommand.REMOVE_AURA -> {
                if (source instanceof Unit u) {
                    if (step.command() == ScriptCommand.EMOTE) {
                        emote(world, map, u, pickEmote(world.objectMgr.dbScriptData, step));
                    } else {
                        removeAura(world, map, u, step.datalong());
                    }
                }
            }
            case ScriptCommand.SET_FACTION, ScriptCommand.MORPH, ScriptCommand.MOUNT, ScriptCommand.ATTACK_START,
                    ScriptCommand.STAND_STATE, ScriptCommand.MODIFY_NPC_FLAGS, ScriptCommand.SET_HOVER,
                    ScriptCommand.SET_EQUIPMENT_SLOTS, ScriptCommand.MODIFY_UNIT_FLAGS, ScriptCommand.SET_SHEATHE -> {
                if (source instanceof Creature c) {
                    creature(world, map, step, c, target);
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void creature(World world, GameMap map, Step step, Creature c, Entity target) {
        switch (step.command()) {
            case ScriptCommand.SET_FACTION -> {
                if (step.datalong() == 0) {
                    c.restoreOriginalFaction();
                } else {
                    c.setFaction(step.datalong());
                }
                c.scriptedFaction = step.datalong() != 0;
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_FACTIONTEMPLATE);
            }
            case ScriptCommand.MORPH -> {
                int display = step.datalong() == 0 ? c.getInt(UpdateFields.UNIT_FIELD_NATIVEDISPLAYID)
                        : display(world, step);
                c.setInt(UpdateFields.UNIT_FIELD_DISPLAYID, display);
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_DISPLAYID);
            }
            case ScriptCommand.MOUNT -> {
                c.mount(display(world, step), step.datalong() != 0);
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_MOUNTDISPLAYID, UpdateFields.UNIT_FIELD_FLAGS);
            }
            case ScriptCommand.ATTACK_START -> {
                if (target instanceof Player p) {
                    world.engage(c, p);
                } else if (target instanceof Creature foe) {
                    world.engage(c, foe);
                }
            }
            case ScriptCommand.STAND_STATE -> {
                c.posture.applyStandState(step.datalong());
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_BYTES_1);
            }
            case ScriptCommand.MODIFY_NPC_FLAGS -> {
                c.npcFlags = changed(c.getInt(UpdateFields.UNIT_NPC_FLAGS), step);
                c.setInt(UpdateFields.UNIT_NPC_FLAGS, c.npcFlags);
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_NPC_FLAGS);
            }
            case ScriptCommand.MODIFY_UNIT_FLAGS -> {
                c.setInt(UpdateFields.UNIT_FIELD_FLAGS, changed(c.getInt(UpdateFields.UNIT_FIELD_FLAGS), step));
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_FLAGS);
            }
            case ScriptCommand.SET_HOVER -> hover(map, step, c);
            case ScriptCommand.SET_SHEATHE -> {
                int bytes = c.getInt(UpdateFields.UNIT_FIELD_BYTES_2);
                c.setInt(UpdateFields.UNIT_FIELD_BYTES_2, bytes & ~0xFF | step.datalong() & 0xFF);
                ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_BYTES_2);
            }
            default -> equip(world, map, step, c);
        }
    }

    private static void talk(World world, GameMap map, Step step, Entity source, Entity target) {
        DbScriptData data = world.objectMgr.dbScriptData;
        int id = step.datalong() != 0 ? data.pickTemplate(DbScriptData.TEMPLATE_TEXT, step.datalong())
                : data.pickOne(step.dataint(), step.dataint2(), step.dataint3(), step.dataint4());
        BroadcastText text = data.text(id);
        if (source != null && text != null) {
            NpcChat.speak(world, map, source, target instanceof Unit ? target : null, text);
        }
    }

    /** The emote field itself also takes part, with the filled random ones. */
    private static int pickEmote(DbScriptData data, Step step) {
        int[] all = {step.datalong(), step.dataint(), step.dataint2(), step.dataint3(), step.dataint4()};
        int filled = (int) IntStream.range(1, all.length).takeWhile(i -> all[i] != 0).count();
        return all[data.random.applyAsInt(filled + 1)];
    }

    /** Unit::HandleEmote: a lasting emote stays in the unit's fields, any other plays one time. 0 ends the first. */
    static void emote(World world, GameMap map, Unit u, int emote) {
        if (emote != 0 && !world.objectMgr.dbScriptData.lastingEmote(emote)) {
            ScriptSpace.emote(map, u, emote);
            return;
        }
        u.setInt(UpdateFields.UNIT_NPC_EMOTESTATE, emote);
        ScriptSpace.sendFields(map, u, UpdateFields.UNIT_NPC_EMOTESTATE);
    }

    private static void cast(World world, GameMap map, Step step, Entity source, Entity target) {
        int[] all = {step.datalong(), step.dataint(), step.dataint2(), step.dataint3(), step.dataint4()};
        int filled = (int) IntStream.range(1, all.length).takeWhile(i -> all[i] != 0).count();
        int spell = all[filled == 0 ? 0 : world.objectMgr.dbScriptData.random.applyAsInt(filled + 1)];
        Unit on = target instanceof Unit t && !ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL) ? t : null;
        if (source instanceof Unit caster) {
            world.sendEventAiCast(map, caster, on, spell);
        } else if (source instanceof GameObject && on != null) {
            world.sendEventAiCast(map, on, on, spell);
        }
    }

    private static void setField(GameMap map, Step step, Entity source) {
        int field = step.datalong();
        if (source == null || field <= UpdateFields.OBJECT_FIELD_ENTRY || field >= source.values.length) {
            return;
        }
        if (source instanceof GameObject go) {
            setObjectField(map, step, go);
            return;
        }
        source.setInt(field, fieldValue(step, source.getInt(field)));
        if (source instanceof Creature c && field == UpdateFields.UNIT_NPC_FLAGS) {
            c.npcFlags = c.getInt(field);
        }
        if (source instanceof Unit u) {
            ScriptSpace.sendFields(map, u, field);
        }
    }

    private static void setObjectField(GameMap map, Step step, GameObject go) {
        int field = step.datalong();
        if (field == UpdateFields.GAMEOBJECT_FLAGS) {
            go.flags = fieldValue(step, go.flags);
        } else if (field == UpdateFields.GAMEOBJECT_STATE) {
            go.state = fieldValue(step, go.state);
        } else {
            go.setInt(field, fieldValue(step, go.getInt(field)));
        }
        ScriptSpace.sendFields(map, go, field);
    }

    private static int fieldValue(Step step, int now) {
        return switch (step.command()) {
            case ScriptCommand.FLAG_SET -> now | step.datalong2();
            case ScriptCommand.FLAG_REMOVE -> now & ~step.datalong2();
            default -> step.datalong2();
        };
    }

    /** datalong2: 0 removes the flags, 1 adds them, 2 toggles. */
    private static int changed(int flags, Step step) {
        boolean add = step.datalong2() == FLAG_ADD
                || step.datalong2() != FLAG_REMOVE && (flags & step.datalong()) == 0;
        return add ? flags | step.datalong() : flags & ~step.datalong();
    }

    public static void removeAura(World world, GameMap map, Unit u, int spellId) {
        int slot = AuraSlots.slotOf(u, spellId);
        if (!u.hasAura(spellId)) {
            return;
        }
        AuraRemoval.cancel(u, spellId);
        AuraRemoval.unapply(world.spells, u, spellId);
        AuraRemoval.sendValues(world.spells, u, spellId,
                (op, payload) -> ScriptSpace.send(map, u, GameMap.VISIBILITY, op, payload));
        if (slot >= 0) {
            AuraSlots.clearVisible(u, slot);
            ScriptSpace.sendFields(map, u, UpdateFields.UNIT_FIELD_AURA + slot,
                    UpdateFields.UNIT_FIELD_AURAFLAGS + slot / 4, UpdateFields.UNIT_FIELD_AURALEVELS + slot / 4,
                    UpdateFields.UNIT_FIELD_AURAAPPLICATIONS + slot / 4);
        }
    }

    /** A creature entry, or with COMMAND_ADDITIONAL a display id. */
    private static int display(World world, Step step) {
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            return step.datalong();
        }
        CreatureTemplate t = world.objectMgr.creature(step.datalong());
        return t == null ? 0 : t.display();
    }

    private static void hover(GameMap map, Step step, Creature c) {
        boolean on = step.datalong() != 0;
        if (ScriptTargets.has(step, ScriptTargets.COMMAND_ADDITIONAL)) {
            int misc = c.getInt(UpdateFields.UNIT_FIELD_BYTES_1) >>> 24;
            c.posture.setBytes1MiscFlags(on ? misc | UNIT_BYTE1_FLAG_FLY_ANIM : misc & ~UNIT_BYTE1_FLAG_FLY_ANIM);
            ScriptSpace.sendFields(map, c, UpdateFields.UNIT_FIELD_BYTES_1);
        }
        WowBuffer b = new WowBuffer(9);
        b.putPackedGuid(c.guid);
        ScriptSpace.send(map, c, GameMap.VISIBILITY,
                on ? Opcodes.SMSG_SPLINE_MOVE_SET_HOVER : Opcodes.SMSG_SPLINE_MOVE_UNSET_HOVER, b.array());
    }

    private static void equip(World world, GameMap map, Step step, Creature c) {
        if (step.datalong() != 0) {
            for (int slot = 0; slot < 3; slot++) {
                c.clearVirtualItem(slot);
            }
            world.objectMgr.equip(c, 0);
        } else {
            int[] items = {step.dataint(), step.dataint2(), step.dataint3()};
            for (int slot = 0; slot < items.length; slot++) {
                if (items[slot] >= 0) {
                    wield(c, slot, world.objectMgr.item(items[slot]));
                }
            }
        }
        ScriptSpace.sendFields(map, c, IntStream.concat(
                IntStream.range(0, 3).map(i -> UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + i),
                IntStream.range(0, 6).map(i -> UpdateFields.UNIT_VIRTUAL_ITEM_INFO + i)).toArray());
    }

    private static void wield(Creature c, int slot, ItemTemplate item) {
        if (item == null) {
            c.clearVirtualItem(slot);
            return;
        }
        c.setVirtualItem(slot, item.displayId, item.itemClass, item.subClass, item.unk, item.material,
                item.inventoryType, item.sheath);
    }
}
