package org.tbc.world.companion;

import org.tbc.world.content.GroupQuest;
import org.tbc.world.entity.Player;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Custom: the items for a quest count for the player and the companions together. Counts them again every half second,
 * so that also what is sold, banked, traded or taken home by a companion is noticed, and tells the add-on the totals. The
 * client itself counts only the bags of the player.
 *
 * <p>Changes when: the add-on shows something else of a quest, or the count is made at other moments.
 * <p>Works with: {@link GroupQuest} (counts, and knows whether a quest is done), {@link CompanionPartyAddon} (sends it),
 * {@link Player} (keeps one of these, so a new login starts empty).
 */
public final class GroupQuestLog {
    static final int INTERVAL_MS = 500;

    private int waited;
    private boolean hadGroup;
    private final Map<Integer, String> told = new HashMap<>();

    /** The add-on starts anew and has forgotten what it was told. */
    public void forget() {
        told.clear();
    }

    public void tick(World world, Player owner, int diff) {
        waited += diff;
        if (waited < INTERVAL_MS) {
            return;
        }
        waited = 0;
        boolean group = owner.hasCompanions();
        if (group || hadGroup) {
            GroupQuest.recount(owner, world.map(owner.mapId, owner.instanceId), world.objectMgr, owner.session::send);
        }
        hadGroup = group;
        if (owner.session.companionPartyAddonEnabled()) {
            tell(owner.session, group ? lines(world, owner) : Map.of());
        }
    }

    private static Map<Integer, String> lines(World world, Player owner) {
        return GroupQuest.of(owner, world.objectMgr).stream().collect(Collectors.toMap(GroupQuest::id, q ->
                (q.done() ? "1" : "0") + q.items().stream().map(i -> ";" + i.have() + ";" + i.name())
                        .collect(Collectors.joining())));
    }

    private void tell(WorldSession session, Map<Integer, String> now) {
        told.keySet().stream().filter(id -> !now.containsKey(id)).toList().forEach(id -> {
            told.remove(id);
            CompanionPartyAddon.pushGroupQuest(session, id, "");
        });
        now.forEach((id, line) -> {
            if (!line.equals(told.put(id, line))) {
                CompanionPartyAddon.pushGroupQuest(session, id, line);
            }
        });
    }
}
