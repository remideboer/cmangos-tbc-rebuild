package org.tbc.world.dbscript;

import org.tbc.world.ai.DbScriptStore;
import org.tbc.world.ai.DbScriptStore.Step;
import org.tbc.world.ai.EventAi;
import org.tbc.world.ai.EventAi.Action;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

/** EventAI actions that do the same as a database script command (CreatureEventAI::ProcessAction). */
public final class EventAiCommands {
    /** ACTION_T_CHANGE_MOVEMENT: the path is one of waypoint_path. The script command uses the same bit. */
    private static final int SHARED_PATH = 0x2;

    private EventAiCommands() {}

    /**
     * @param target the unit the action names; the creature itself when the action has no target
     * @return false when nothing could be done
     */
    public static boolean run(World world, GameMap map, Creature c, Unit target, Action a) {
        switch (a.type()) {
            case EventAi.ACTION_EMOTE -> UnitCommands.emote(world, map, c, a.param1());
            case EventAi.ACTION_SOUND -> PlayerCommands.run(world, map, step(ScriptCommand.PLAY_SOUND, a.param1()), c, c);
            case EventAi.ACTION_REMOVE_AURAS -> UnitCommands.removeAura(world, map, target, a.param2());
            case EventAi.ACTION_MORPH -> look(world, map, ScriptCommand.MORPH, c, a);
            case EventAi.ACTION_MOUNT -> look(world, map, ScriptCommand.MOUNT, c, a);
            case EventAi.ACTION_SET_STAND_STATE ->
                    UnitCommands.run(world, map, step(ScriptCommand.STAND_STATE, a.param1()), c, null);
            case EventAi.ACTION_SET_SHEATH ->
                    UnitCommands.run(world, map, step(ScriptCommand.SET_SHEATHE, a.param1()), c, null);
            case EventAi.ACTION_SET_UNIT_FIELD ->
                    UnitCommands.run(world, map, step(ScriptCommand.FIELD_SET, a.param1(), a.param2(), 0, 0), target, null);
            case EventAi.ACTION_UPDATE_TEMPLATE -> {
                return become(world, map, c, a.param1());
            }
            case EventAi.ACTION_INTERRUPT_SPELL ->
                    WorldCommands.run(world, map, step(ScriptCommand.INTERRUPT_SPELL, a.param1()), c, null);
            case EventAi.ACTION_PAUSE_WAYPOINTS ->
                    MoveCommands.run(world, map, step(ScriptCommand.PAUSE_WAYPOINTS, a.param1()), c, null);
            case EventAi.ACTION_SET_FACING ->
                    MoveCommands.run(world, map, step(ScriptCommand.SET_FACING, a.param2()), c, target);
            case EventAi.ACTION_CHANGE_MOVEMENT -> MoveCommands.run(world, map, step(ScriptCommand.MOVEMENT, a.param1(),
                    a.param2(), a.param3() & SHARED_PATH, ScriptTargets.COMMAND_ADDITIONAL), c, null);
            case EventAi.ACTION_KILLED_MONSTER -> {
                return credit(world, map, c, target, a.param1());
            }
            case EventAi.ACTION_QUEST_EVENT -> {
                if (!(target instanceof Player)) {
                    return false;
                }
                PlayerCommands.run(world, map, step(ScriptCommand.QUEST_EXPLORED, a.param1()), c, target);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Unit::HandleEmote. */
    public static void emote(World world, GameMap map, Unit u, int emote) {
        UnitCommands.emote(world, map, u, emote);
    }

    /** Param1 = creature whose look it takes, else param2 = display id, else its own look again. */
    private static void look(World world, GameMap map, int command, Creature c, Action a) {
        boolean model = a.param1() == 0 && a.param2() != 0;
        UnitCommands.run(world, map, step(command, model ? a.param2() : a.param1(), 0, 0,
                model ? ScriptTargets.COMMAND_ADDITIONAL : 0), c, null);
    }

    /** Creature::UpdateEntry; the scripts of the new entry go on with the fight of the old one. */
    private static boolean become(World world, GameMap map, Creature c, int entry) {
        if (c.entry == entry || world.objectMgr.creature(entry) == null) {
            return false;
        }
        WorldCommands.run(world, map, step(ScriptCommand.UPDATE_TEMPLATE, entry), c, null);
        if (c.inCombat && c.eventAi != null) {
            c.eventAi.continueFight();
        }
        return true;
    }

    /** RewardPlayerAndGroupAtEventCredit: whoever claimed the creature, else the player the action names. */
    private static boolean credit(World world, GameMap map, Creature c, Unit target, int entry) {
        Player claimed = c.taggedBy == 0 ? null : map.players.get(c.taggedBy);
        Player p = claimed != null ? claimed : target instanceof Player t ? t : null;
        return p != null && PlayerCommands.run(world, map, step(ScriptCommand.KILL_CREDIT, entry, 1, 0, 0), c, p);
    }

    private static Step step(int command, int datalong) {
        return step(command, datalong, 0, 0, 0);
    }

    private static Step step(int command, int datalong, int datalong2, int datalong3, int flags) {
        return new Step(DbScriptStore.RELAY, 0, 0, command, datalong, datalong2, datalong3, 0, 0, flags, 0, 0, 0, 0,
                0f, 0f, 0f, 0f, 0f, 0f, 0);
    }
}
