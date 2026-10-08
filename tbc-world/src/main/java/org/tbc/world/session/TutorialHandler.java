package org.tbc.world.session;

import org.tbc.common.WowBuffer;
import org.tbc.world.world.World;

/**
 * CMSG_TUTORIAL_FLAG / CLEAR / RESET — persist account-scoped character_tutorial (CMaNGOS).
 */
final class TutorialHandler {
    private TutorialHandler() {}

    static void flag(WorldSession s, World world, WowBuffer in) {
        if (s.player() == null || in.remaining() < 4) {
            return;
        }
        int bit = in.getU32();
        if (bit / 32 < 8) {
            s.player().tut[bit / 32] |= 1 << (bit % 32);
            persist(s, world);
        }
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
        int[] tut = world.characters.loadTutorials(s.account().id());
        System.arraycopy(tut, 0, s.player().tut, 0, 8);
    }

    private static void fill(WorldSession s, World world, int value) {
        if (s.player() == null) {
            return;
        }
        for (int i = 0; i < 8; i++) {
            s.player().tut[i] = value;
        }
        persist(s, world);
    }

    private static void persist(WorldSession s, World world) {
        if (s.account() == null || s.player() == null) {
            return;
        }
        world.characters.saveTutorials(s.account().id(), s.player().tut);
    }
}
