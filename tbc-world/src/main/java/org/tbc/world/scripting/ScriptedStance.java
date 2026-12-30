package org.tbc.world.scripting;

import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.PlayDead;

/** How an NPC takes part in its fight as far as its script changed that. What it was before comes back afterwards. */
final class ScriptedStance {
    /** What the server had given it, or null while the script left that alone. */
    private Integer react;
    private Pace pace;
    private Boolean unkillable;
    private boolean posed;

    private record Pace(boolean moves, boolean strikes) {
    }

    boolean changed() {
        return away() || posed || unkillable != null;
    }

    /** It does not fight as it would without the script. */
    boolean away() {
        return react != null || pace != null;
    }

    /** It looks for no enemy and answers no attack. */
    void passive(Creature c) {
        if (react == null) {
            react = c.react;
        }
        c.react = Creature.REACT_PASSIVE;
    }

    void standAside(Creature c, CreatureCasts act) {
        if (pace == null) {
            pace = new Pace(c.combatMovement, c.meleeEnabled);
            act.standAside(c);
        }
    }

    void playDead(Creature c, CreatureCasts act, int sound) {
        passive(c);
        act.playDead(c, sound);
    }

    void pose(Creature c, CreatureCasts act, int standState) {
        act.pose(c, standState);
        posed = standState != Posture.UNIT_STAND_STATE_STAND;
    }

    void fightOn(Creature c, CreatureCasts act) {
        if (c.alive() && (posed || c.playsDead)) {
            pose(c, act, Posture.UNIT_STAND_STATE_STAND);
        }
        if (c.playsDead) {
            act.stopPlayingDead(c);
        }
        if (react != null) {
            c.react = react;
            react = null;
        }
        if (pace != null) {
            act.takePartAgain(c, pace.moves(), pace.strikes());
            pace = null;
        }
    }

    void cannotDie(Creature c, boolean on) {
        if (unkillable == null) {
            unkillable = c.unkillable;
        }
        c.unkillable = on;
        c.deathPrevented = false;
    }

    /** @return whether a blow would have killed it since the last time */
    boolean takeLastStand(Creature c) {
        if (unkillable == null || !c.unkillable || !c.deathPrevented) {
            return false;
        }
        c.deathPrevented = false;
        return true;
    }

    /** The fight is over, or its script is gone. */
    void end(Creature c, CreatureCasts act) {
        if (away() || posed) {
            fightOn(c, act);
        }
        killableAgain(c);
    }

    /** {@link #end} for a body that no client has. */
    void forget(Creature c) {
        if (c.playsDead) {
            PlayDead.forget(c);
        }
        posed = false;
        c.react = react == null ? c.react : react;
        react = null;
        if (pace != null) {
            c.combatMovement = pace.moves();
            c.meleeEnabled = pace.strikes();
            pace = null;
        }
        killableAgain(c);
    }

    private void killableAgain(Creature c) {
        if (unkillable != null) {
            c.unkillable = unkillable;
            unkillable = null;
        }
    }
}
