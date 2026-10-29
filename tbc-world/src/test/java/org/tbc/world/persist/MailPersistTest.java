package org.tbc.world.persist;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Mail;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/** Characterization before moving storeMail SQL into {@link MailPersist}. */
class MailPersistTest {
    @Test
    void storeMailWhenInMemoryShouldIndexInboxAndReturnById() {
        CharacterStore store = new CharacterStore(null);
        Mail m = new Mail();
        m.id = store.nextMailId();
        m.receiver = 42;
        m.sender = 1;
        m.subject = "hi";
        m.deliverTime = 0;
        m.expireTime = 100;
        store.storeMail(m);
        assertSame(m, store.mail(m.id));
        assertEquals(1, store.inbox(42, 1).size());
        assertEquals("hi", store.inbox(42, 1).get(0).subject);
    }
}
