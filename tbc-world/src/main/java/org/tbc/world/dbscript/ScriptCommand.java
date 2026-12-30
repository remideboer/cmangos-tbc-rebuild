package org.tbc.world.dbscript;

/** The numbers of the commands in the scripts of the database (CMaNGOS ScriptMgr.h). */
final class ScriptCommand {
    static final int TALK = 0;
    static final int EMOTE = 1;
    static final int FIELD_SET = 2;
    static final int MOVE_TO = 3;
    static final int FLAG_SET = 4;
    static final int FLAG_REMOVE = 5;
    static final int TELEPORT_TO = 6;
    static final int QUEST_EXPLORED = 7;
    static final int KILL_CREDIT = 8;
    static final int RESPAWN_GAMEOBJECT = 9;
    static final int TEMP_SPAWN_CREATURE = 10;
    static final int OPEN_DOOR = 11;
    static final int CLOSE_DOOR = 12;
    static final int ACTIVATE_OBJECT = 13;
    static final int REMOVE_AURA = 14;
    static final int CAST_SPELL = 15;
    static final int PLAY_SOUND = 16;
    static final int CREATE_ITEM = 17;
    static final int DESPAWN_SELF = 18;
    static final int MOVEMENT = 20;
    static final int SET_ACTIVEOBJECT = 21;
    static final int SET_FACTION = 22;
    static final int MORPH = 23;
    static final int MOUNT = 24;
    static final int SET_RUN = 25;
    static final int ATTACK_START = 26;
    static final int GO_LOCK_STATE = 27;
    static final int STAND_STATE = 28;
    static final int MODIFY_NPC_FLAGS = 29;
    static final int SEND_TAXI_PATH = 30;
    static final int TERMINATE_SCRIPT = 31;
    static final int PAUSE_WAYPOINTS = 32;
    static final int TERMINATE_COND = 34;
    static final int SEND_AI_EVENT = 35;
    static final int SET_FACING = 36;
    static final int MOVE_DYNAMIC = 37;
    static final int SEND_MAIL = 38;
    static final int SET_HOVER = 39;
    static final int DESPAWN_GO = 40;
    static final int RESPAWN = 41;
    static final int SET_EQUIPMENT_SLOTS = 42;
    static final int RESET_GO = 43;
    static final int UPDATE_TEMPLATE = 44;
    static final int START_RELAY_SCRIPT = 45;
    static final int INTERRUPT_SPELL = 47;
    static final int MODIFY_UNIT_FLAGS = 48;
    static final int SPAWN_GROUP = 51;
    static final int SET_GOSSIP_MENU = 52;
    static final int SET_WORLDSTATE = 53;
    static final int SET_SHEATHE = 54;
    static final int SET_STRING_ID = 55;
    static final int SPAWN_SPAWN_GROUP = 58;

    private ScriptCommand() {}
}
