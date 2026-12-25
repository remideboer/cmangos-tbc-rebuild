package org.tbc.world.entity;

/** The bars of one player. Lava has a bar of its own that the client does not show. */
public final class MirrorTimers {
    public final MirrorTimer fatigue = new MirrorTimer();
    public final MirrorTimer breath = new MirrorTimer();
    public final MirrorTimer lava = new MirrorTimer();
    /** The Feign Death whose bar the client shows; 0: none. */
    public int feigning;
    private Object viewer;

    /** A client that just came in has no bars yet. */
    public void showTo(Object client) {
        if (viewer != client) {
            viewer = client;
            feigning = 0;
            fatigue.showAgain();
            breath.showAgain();
        }
    }
}
