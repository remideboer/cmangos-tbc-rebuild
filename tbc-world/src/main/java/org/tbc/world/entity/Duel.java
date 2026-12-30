package org.tbc.world.entity;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;

/**
 * The duel of a character: with whom, beside which flag, and whether it has begun.
 *
 * <p>Changes when: a duel begins, counts down or ends in another way. The blows of a duel are in {@code DuelService}.
 */
public final class Duel {
    private final Player player;
    public Player duelOpponent;
    /** Raw GO guid from SMSG_DUEL_REQUESTED. 0 when no arbiter is up. */
    public long duelArbiterGuid;
    private GameObject duelFlag;
    public int duelPhase;
    /** DuelHandler startTimer — milliseconds when the countdown began. 0 if not counting. */
    public long duelCountdownStartMs;
    /** Player::UpdateDuelFlag startTime — milliseconds when the duel became active. 0 before that. */
    public long duelStartedAtMs;

    Duel(Player player) {
        this.player = player;
    }

    /** Domain setup: both players are in an active duel (logout.md cantLogout). */
    public void engageDuel(Player other) {
        if (other == null) {
            return;
        }
        duelOpponent = other;
        other.duel.duelOpponent = player;
        duelPhase = 1;
        other.duel.duelPhase = 1;
    }

    /** Player::UpdateDuelFlag — countdown of 3 seconds, then startTime is set. */
    public void promoteDuel(long nowMs) {
        if (duelCountdownStartMs == 0 || nowMs < duelCountdownStartMs + 3000) {
            return;
        }
        duelCountdownStartMs = 0;
        duelStartedAtMs = nowMs;
        if (duelOpponent != null) {
            duelOpponent.duel.duelCountdownStartMs = 0;
            duelOpponent.duel.duelStartedAtMs = nowMs;
        }
    }

    /** Player::DuelComplete — clear arbiter pairing on both sides and destroy the flag GO. */
    public void completeDuel() {
        long arbiter = duelArbiterGuid;
        Player other = duelOpponent;
        duelOpponent = null;
        duelPhase = 0;
        duelCountdownStartMs = 0;
        duelStartedAtMs = 0;
        duelArbiterGuid = 0;
        setDuelFlag(null);
        player.victim = 0;
        if (other != null) {
            other.duel.duelOpponent = null;
            other.duel.duelPhase = 0;
            other.duel.duelCountdownStartMs = 0;
            other.duel.duelStartedAtMs = 0;
            other.duel.duelArbiterGuid = 0;
            other.duel.setDuelFlag(null);
            other.victim = 0;
        }
        if (arbiter == 0) {
            return;
        }
        WowBuffer d = new WowBuffer(8);
        d.putU64(arbiter);
        byte[] pkt = d.array();
        if (player.session != null) {
            player.session.send(Opcodes.SMSG_DESTROY_OBJECT, pkt);
        }
        if (other != null && other.session != null && other.session != player.session) {
            other.session.send(Opcodes.SMSG_DESTROY_OBJECT, pkt);
        }
    }

    public GameObject duelFlag() {
        return duelFlag;
    }

    public void setDuelFlag(GameObject flag) {
        duelFlag = flag;
    }
}
