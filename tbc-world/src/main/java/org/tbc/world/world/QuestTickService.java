package org.tbc.world.world;

import org.tbc.world.content.Content;
import org.tbc.world.content.QuestDay;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;

import java.time.ZoneId;
import java.util.Collection;

/** Every tick: daily quests start again in the morning, quests with a time limit fail, and escorts go on. */
public final class QuestTickService {
    private long nextDailyResetMs;

    public void tick(long nowMs, Collection<GameMap> maps, Content content) {
        if (nextDailyResetMs == 0) {
            nextDailyResetMs = QuestDay.nextReset(nowMs, ZoneId.systemDefault());
        } else if (nowMs >= nextDailyResetMs) {
            nextDailyResetMs = QuestDay.nextReset(nowMs, ZoneId.systemDefault());
            for (GameMap m : maps) {
                for (Player p : m.players()) {
                    content.resetDailies(p);
                }
            }
        }
        for (GameMap m : maps) {
            for (Player p : m.players()) {
                if (p.session == null) {
                    continue;
                }
                content.failExpired(p, nowMs, p.session::send);
            }
        }
    }

    /** Test/harness: force the next daily boundary. */
    public void setNextDailyResetMs(long nextDailyResetMs) {
        this.nextDailyResetMs = nextDailyResetMs;
    }

    public long nextDailyResetMs() {
        return nextDailyResetMs;
    }
}
