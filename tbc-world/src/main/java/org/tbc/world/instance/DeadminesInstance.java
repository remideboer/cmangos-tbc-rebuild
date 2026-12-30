package org.tbc.world.instance;

import org.tbc.world.content.Content;
import org.tbc.world.dbscript.BroadcastText;
import org.tbc.world.dbscript.NpcChat;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.GameObject;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.world.World;

/**
 * The Deadmines (CMaNGOS instance_deadmines): the doors that open behind each boss, the cannon, and Smite who shouts
 * at the noise. spec/05-domain/scripts/deadmines.md
 *
 * <p>Changes when: something else has to happen in this dungeon. The fight with Mr. Smite is in {@link MrSmiteAI}.
 * <p>Works with: {@link InstanceScript} (what every dungeon can do), {@link Instances} (makes one per copy),
 * {@link NpcChat} and {@link BroadcastText} (what is said).
 */
final class DeadminesInstance extends InstanceScript {
    static final int MAP = 36;
    static final int NPC_RHAHKZOR = 644;
    static final int NPC_SNEED = 643;
    static final int NPC_GILNID = 1763;
    static final int NPC_MR_SMITE = 646;
    static final int GO_FACTORY_DOOR = 13965;
    static final int GO_MAST_ROOM_DOOR = 16400;
    static final int GO_FOUNDRY_DOOR = 16399;
    static final int GO_IRON_CLAD_DOOR = 16397;
    static final int GO_DEFIAS_CANNON = 16398;
    static final int GO_MYSTERIOUS_CHEST = 180024;
    static final int QUEST_FORTUNE_AWAITS = 7938;
    private static final int GUIDS = 3_600_000;
    /** The door gives way this long after the shot. */
    private static final int SHOT_MS = 500;
    private static final int SECOND_YELL_MS = 15_000;
    private static final int CHEST_STAY_MS = 3_600_000;
    private static final int LANG_COMMON = 7;
    private static final int ZONE_YELL = 6;
    private static final BroadcastText ALARM = yell(1148, "You there! Check out that noise.", 5775);
    private static final BroadcastText ATTACK =
            yell(1149, "We're under attack!  A vast, ye swabs! Repel the invaders!", 5777);

    private boolean cannonFired;
    private int doorMs;
    private int secondYellMs;

    DeadminesInstance(World world, GameMap map) {
        super(world, map);
        GameObject chest = object(GO_MYSTERIOUS_CHEST);
        if (chest != null) {
            chest.spawned = false;
            chest.respawnAtMs = 0;
        }
    }

    private static BroadcastText yell(int id, String line, int sound) {
        return new BroadcastText(id, line, "", ZONE_YELL, LANG_COMMON, sound, 0);
    }

    @Override
    protected void onCreatureDeath(Creature c) {
        switch (c.entry) {
            case NPC_RHAHKZOR -> {
                openDoor(GO_FACTORY_DOOR, false);
                bringUp(GUIDS + 200, GUIDS + 201);
            }
            case NPC_SNEED -> {
                openDoor(GO_MAST_ROOM_DOOR, false);
                bringUp(GUIDS + 202, GUIDS + 203);
            }
            case NPC_GILNID -> {
                openDoor(GO_FOUNDRY_DOOR, false);
                bringUp(GUIDS + 204, GUIDS + 205, GUIDS + 206);
            }
            default -> { }
        }
    }

    /** go_defias_cannon. The door follows a moment later, in step with the shot. */
    @Override
    public void onUse(Unit user, GameObject go) {
        if (go.entry == GO_DEFIAS_CANNON && !cannonFired) {
            cannonFired = true;
            doorMs = SHOT_MS;
        }
    }

    @Override
    protected void update(int diffMs) {
        if (doorMs > 0) {
            doorMs -= diffMs;
            if (doorMs <= 0) {
                openDoor(GO_IRON_CLAD_DOOR, true);
                smiteYells(ALARM);
                guardsRunToDoor();
                secondYellMs = SECOND_YELL_MS;
            }
        } else if (secondYellMs > 0) {
            secondYellMs -= diffMs;
            if (secondYellMs <= 0) {
                smiteYells(ATTACK);
            }
        }
    }

    private void smiteYells(BroadcastText line) {
        Creature smite = creature(NPC_MR_SMITE);
        if (smite == null) {
            return;
        }
        // The deck is out of a yell's reach of the door; the whole dungeon is one zone.
        for (Player p : map.players.values()) {
            smite.zoneId = p.zoneId;
            break;
        }
        NpcChat.speak(world, map, smite, null, line);
    }

    private void guardsRunToDoor() {
        GameObject door = object(GO_IRON_CLAD_DOOR);
        for (int i = 148; i <= 150; i++) {
            Creature guard = spawned(GUIDS + i);
            if (door != null && guard != null && guard.alive() && !guard.inCombat) {
                guard.motion.movePoint(door.x, door.y, door.z, Float.NaN,
                        i == 150 ? UpdateBuilder.WALK : UpdateBuilder.RUN);
                guard.nextUpdateMs = 0;
            }
        }
    }

    private static boolean hasFinishedFortuneAwaits(Player p) {
        for (int i = 0; i < p.questLogId.length; i++) {
            if (p.questLogId[i] == QUEST_FORTUNE_AWAITS && p.questLogState[i] == Content.QUEST_STATE_COMPLETE) {
                return true;
            }
        }
        return false;
    }

    /** The chest of Fortune Awaits is there for one hour, for a player who finished that quest's objectives. */
    @Override
    public void onPlayerEnter(Player p) {
        GameObject chest = object(GO_MYSTERIOUS_CHEST);
        if (chest == null || chest.spawned || !hasFinishedFortuneAwaits(p)) {
            return;
        }
        chest.spawned = true;
        if (p.session != null) {
            p.session.revealNearby(world);
        }
        map.scriptStage.after(chest.guid, CHEST_STAY_MS, () -> chest.spawned = false);
    }
}
