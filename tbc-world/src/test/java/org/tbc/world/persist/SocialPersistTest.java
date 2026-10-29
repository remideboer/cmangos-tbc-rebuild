package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Characterization before moving character_social SQL into {@link SocialPersist}. */
class SocialPersistTest {
    @Test
    void addFriendWhenInMemoryShouldListOnAttachSocial() {
        CharacterStore store = new CharacterStore(null);
        Player.Friend row = new Player.Friend();
        row.guid = Guid.player(9);
        row.flags = 1;
        row.note = "pal";
        store.addFriend(5, row);
        Player p = new Player();
        p.guid = Guid.player(5);
        store.attachSocial(p);
        assertEquals(1, p.friends.size());
        assertEquals("pal", p.friends.get(0).note);
        store.removeFriend(5, row.guid);
        store.attachSocial(p);
        assertTrue(p.friends.isEmpty());
    }
}
