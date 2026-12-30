package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.content.SpawnGroups;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Entity;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.CastInterrupt;
import org.tbc.world.world.AiEvents;
import org.tbc.world.world.NpcChannel;
import org.tbc.world.world.TaxiFlight;
import org.tbc.world.world.World;

import java.util.List;

/**
 * Steps that reach other systems: AI events, mail, flights, map variables, spawn groups, creature templates.
 *
 * <p>Changes when: a script has to reach another part of the server.
 * <p>Works with: {@link DbScripts} and {@link EventAiCommands} (call it for a step), {@link AiEvents} (signals between
 * creatures), {@link WorldStates} (variables of a map), {@link TaxiFlight} (sends a player on a flight),
 * {@link Formation} (joins or parts a group).
 */
final class WorldCommands {
    private static final int CURRENT_CHANNELED_SPELL = 3;
    private static final int CREATE_FORMATION = 150;
    private static final int REMOVE_FORMATION = 151;

    private WorldCommands() {}

    static boolean run(World world, GameMap map, Step step, Entity source, Entity target) {
        switch (step.command()) {
            case ScriptCommand.SEND_TAXI_PATH -> {
                Player p = target instanceof Player t ? t : source instanceof Player s ? s : null;
                if (p != null) {
                    TaxiFlight.byPath(world, p, step.datalong());
                }
            }
            case ScriptCommand.SEND_AI_EVENT -> aiEvent(world, map, step, source, target);
            case ScriptCommand.SEND_MAIL -> {
                if (target instanceof Player p) {
                    int sender = step.datalong2() != 0 ? step.datalong2() : source instanceof Creature c ? c.entry : 0;
                    TemplateMail.send(world, step.datalong(), sender, step.datalong3(), step.dataint(), p);
                }
            }
            case ScriptCommand.UPDATE_TEMPLATE -> {
                if (source instanceof Creature c) {
                    template(world, map, step.datalong(), c);
                }
            }
            case ScriptCommand.INTERRUPT_SPELL -> {
                if (source instanceof Unit u) {
                    interrupt(world, map, step.datalong(), u);
                }
            }
            case ScriptCommand.SPAWN_GROUP -> formation(world, map, step, target == null ? source : target);
            case ScriptCommand.SET_GOSSIP_MENU -> {
                if (target instanceof Creature c) {
                    c.gossipMenu = step.datalong();
                }
            }
            case ScriptCommand.SET_WORLDSTATE -> WorldStates.set(world, map, step.dataint(), step.dataint2());
            case ScriptCommand.SET_STRING_ID -> {
                if (source != null) {
                    source.stringId(step.datalong(), step.datalong2() != 0);
                }
            }
            case ScriptCommand.SPAWN_SPAWN_GROUP -> {
                SpawnGroups.Group g = world.objectMgr.spawnGroups.group(step.datalong());
                if (g != null) {
                    WorldStates.bringUp(world, map, g);
                    if (step.datalong2() > 0) {
                        // Group ids are far below the guids that share this list of timers.
                        map.scriptStage.after(g.id, step.datalong2(), () -> WorldStates.despawn(world, map, g));
                    }
                }
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    private static void aiEvent(World world, GameMap map, Step step, Entity source, Entity target) {
        int type = step.datalong();
        if (source instanceof Creature from && target instanceof Unit to && step.datalong2() != 0) {
            AiEvents.around(world, map, from, type, step.datalong2(), to);
        } else if (source instanceof Creature from && target instanceof Creature to) {
            AiEvents.deliver(world, map, to, type, from, null);
        } else if (source instanceof Creature from && target instanceof Player p) {
            AiEvents.deliver(world, map, from, type, p, p);
        } else if (source instanceof Player p && target instanceof Creature to) {
            AiEvents.deliver(world, map, to, type, p, p);
        }
    }

    /** Creature::UpdateEntry: another creature_template under the same guid, with the same part of its health. */
    private static void template(World world, GameMap map, int entry, Creature c) {
        CreatureTemplate t = world.objectMgr.creature(entry);
        if (t == null || c.entry == entry) {
            return;
        }
        world.objectMgr.changeEntry(c, entry, world.scripts);
        ScriptSpace.sendFields(map, c, UpdateFields.OBJECT_FIELD_ENTRY, UpdateFields.UNIT_FIELD_DISPLAYID,
                UpdateFields.UNIT_FIELD_NATIVEDISPLAYID, UpdateFields.UNIT_FIELD_LEVEL,
                UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, UpdateFields.UNIT_FIELD_HEALTH,
                UpdateFields.UNIT_FIELD_MAXHEALTH, UpdateFields.UNIT_FIELD_FLAGS, UpdateFields.UNIT_NPC_FLAGS,
                UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY, UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 1,
                UpdateFields.UNIT_VIRTUAL_ITEM_SLOT_DISPLAY + 2);
    }

    private static void interrupt(World world, GameMap map, int which, Unit u) {
        if (u instanceof Creature c) {
            NpcChannel.stop(world, map, c);
        } else if (u instanceof Player p) {
            if (which == CURRENT_CHANNELED_SPELL) {
                world.spells.cancelChannel(p, p.session == null ? null : p.session::send);
            } else {
                CastInterrupt.stop(world.spells, p);
            }
        }
    }

    private static void formation(World world, GameMap map, Step step, Entity leader) {
        if (!(leader instanceof Creature c)) {
            return;
        }
        SpawnGroups.Group g = step.datalong2() == 0 ? world.objectMgr.spawnGroups.creatureGroup(c.spawnId)
                : world.objectMgr.spawnGroups.group(step.datalong2());
        if (g == null) {
            return;
        }
        if (step.datalong() == CREATE_FORMATION) {
            map.formations.put(g.id, new Formation(c, g, new SpawnGroups.Shape(step.dataint(), step.x(), 0, 0),
                    List.of()));
        } else if (step.datalong() == REMOVE_FORMATION) {
            Formation gone = map.formations.remove(g.id);
            if (gone != null) {
                gone.disband(map);
            }
        }
    }
}
