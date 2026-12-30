package org.tbc.world.session;

import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.world.World;

/** What a group sees of a member that logs in or out. Layout: spec/03-protocol/packets/group.md */
final class GroupPresence {
    private GroupPresence() {
    }

    /** Player::_LoadGroup: the place that was kept while the others stayed online. */
    static void arrived(World world, Player p) {
        if (p.group == null) {
            world.maps.playersOnline().stream().map(o -> o.group)
                    .filter(g -> g != null && g.members.stream().anyMatch(m -> m.guid == p.guid)).findFirst()
                    .ifPresent(g -> g.replace(
                            g.members.stream().filter(m -> m.guid == p.guid).findFirst().orElseThrow(), p));
        }
        if (p.group != null) {
            GroupHandler.sendList(p.group);
        }
    }

    /** WorldSession::LogoutPlayer: a party loses who logs out; a raid, and who lost the connection, keep the place. */
    static void left(Player p, boolean disconnected) {
        Group g = p.group;
        if (g == null) {
            return;
        }
        if (!g.raid && !disconnected) {
            PartyHandler.takeOut(g, p);
        } else {
            GroupHandler.sendList(g);
        }
    }
}
