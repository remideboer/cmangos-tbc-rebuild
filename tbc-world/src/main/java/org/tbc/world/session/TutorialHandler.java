package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.world.World;

/**
 * CMSG_TUTORIAL_FLAG / CLEAR / RESET — persist account-scoped character_tutorial (CMaNGOS).
 * Session holds {@link WorldSession#tutorials} like CMaNGOS {@code m_Tutorials}.
 */
final class TutorialHandler {
    private TutorialHandler() {}

    static void register(OpcodeTable t) {
        t.register(Opcodes.CMSG_TUTORIAL_FLAG, TutorialHandler::flag)
                .register(Opcodes.CMSG_TUTORIAL_CLEAR, (s, w, in) -> clear(s, w))
                .register(Opcodes.CMSG_TUTORIAL_RESET, (s, w, in) -> reset(s, w));
    }

    /** LoadTutorialsData + SendTutorialsData after AUTH_OK (character screen). */
    static void loadAndSendAfterAuth(WorldSession s, World world) {
        if (s == null || s.account() == null || world == null) {
            return;
        }
        int[] loaded = world.characters.loadTutorials(s.account().id());
        System.arraycopy(loaded, 0, s.tutorials, 0, 8);
        WowBuffer tut = new WowBuffer(32);
        for (int t : s.tutorials) {
            tut.putU32(t);
        }
        s.send(Opcodes.SMSG_TUTORIAL_FLAGS, tut.array());
    }

    static void flag(WorldSession s, World world, WowBuffer in) {
        if (s.player() == null || in.remaining() < 4) {
            return;
        }
        int bit = in.getU32();
        int word = bit >>> 5;
        if (word >= 8) {
            return;
        }
        int mask = 1 << (bit % 32);
        s.tutorials[word] |= mask;
        s.player().tut[word] |= mask;
        persist(s, world);
    }

    static void clear(WorldSession s, World world) {
        fill(s, world, 0xFFFFFFFF);
    }

    static void reset(WorldSession s, World world) {
        fill(s, world, 0);
    }

    /** Apply account tutorials onto the entering character (before LoginBurst). */
    static void applyLoaded(WorldSession s, World world) {
        if (s.player() == null || s.account() == null) {
            return;
        }
        // injectAccount doubles skip AUTH load — always refresh from store into session + player.
        int[] loaded = world.characters.loadTutorials(s.account().id());
        System.arraycopy(loaded, 0, s.tutorials, 0, 8);
        System.arraycopy(loaded, 0, s.player().tut, 0, 8);
    }

    private static void fill(WorldSession s, World world, int value) {
        if (s.player() == null) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            s.tutorials[i] = value;
            s.player().tut[i] = value;
        }
        persist(s, world);
    }

    private static void persist(WorldSession s, World world) {
        if (s.account() == null) {
            return;
        }
        world.characters.saveTutorials(s.account().id(), s.tutorials);
    }
}
