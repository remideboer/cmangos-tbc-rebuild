package org.tbc.world.escort;

import org.tbc.world.entity.Creature;

import java.util.ArrayList;
import java.util.List;

import static org.tbc.world.escort.EscortPlan.stand;

/**
 * Counterattack!, in the Barrens: the Horde holds a line against the Kolkar until twenty of them are dead, and then
 * Warlord Krom'zar comes, whose banner the quest asks for (CMaNGOS npc_regthar_deathgate). The battle goes on whether
 * or not the player is there, and Regthar goes on serving everybody.
 *
 * <p>Changes when: this battle has to go in another way.
 * <p>Works with: {@link Rivals} (starts it with the quest), {@link Escort} (calls the waves around Regthar),
 * {@link EscortPlan} (what the NPC does).
 */
final class Counterattack {
    private static final int KROMZAR = 9456;
    private static final int DEFENDER = 9457;
    private static final int AXE_THROWER = 9458;
    private static final int STORMSEER = 9523;
    private static final int INVADER = 9524;
    private static final int ENOUGH = 20;
    private static final int LONGEST_MS = 20 * 60_000;
    private static final int LOOK_MS = 1_000;
    private static final int KOLKAR_BACK_MS = 10_000;
    private static final int HORDE_BACK_MS = 12_000;
    /** When most of the line has fallen the others hurry. */
    private static final int HORDE_BACK_SOON_MS = 1_000;
    private static final int SEVERAL = 3;
    /** The first of the Horde march up; the others are at their post. */
    private static final int MARCHING = 5;
    private static final float[][] HORDE = {
        {-307.23f, -1919.84f, 91.66f, 0.64f}, {-281.15f, -1906.39f, 91.66f, 1.88f},
        {-270.09f, -1901.58f, 91.66f, 1.88f}, {-275.24f, -1901.96f, 91.66f, 1.90f},
        {-295.84f, -1913.58f, 91.66f, 1.86f}, {-221.61f, -1936.54f, 94.00f, 0.41f},
        {-226.65f, -1927.87f, 93.24f, 0.41f}};
    private static final float[][] KOLKAR = {
        {-290.26f, -1860.85f, 92.48f, 3.68f}, {-311.46f, -1871.16f, 92.64f, 6.06f},
        {-321.75f, -1868.48f, 93.73f, 0.30f}, {-338.12f, -1852.10f, 94.09f, 0.01f},
        {-311.46f, -1847.78f, 94.93f, 6.15f}, {-292.02f, -1840.00f, 93.06f, 3.51f},
        {-267.14f, -1853.97f, 93.24f, 3.52f}, {-267.68f, -1832.77f, 92.69f, 3.52f},
        {-279.70f, -1845.67f, 92.81f, 3.83f}, {-338.99f, -1868.68f, 93.50f, 0.17f},
        {-210.28f, -1916.22f, 92.87f, 4.89f}, {-209.09f, -1922.44f, 93.26f, 3.87f},
        {-206.64f, -1924.83f, 93.78f, 2.41f}, {-283.57f, -1883.91f, 92.60f, 3.53f},
        {-197.50f, -1929.31f, 94.03f, 3.51f}};

    /** One place in the battle, and who stands there now; null while nobody does. */
    private static final class Post {
        final boolean horde;
        final int index;
        final float[] at;
        Creature who;

        Post(boolean horde, int index, float[] at) {
            this.horde = horde;
            this.index = index;
            this.at = at;
        }
    }

    private final Escort regthar;
    private final List<Post> posts = new ArrayList<>();
    private int kolkarDead;
    private Creature warlord;

    private Counterattack(Escort regthar) {
        this.regthar = regthar;
        for (int i = 0; i < HORDE.length; i++) {
            posts.add(new Post(true, i, HORDE[i]));
        }
        for (int i = 0; i < KOLKAR.length; i++) {
            posts.add(new Post(false, i, KOLKAR[i]));
        }
    }

    static EscortPlan plan() {
        return stand(4021).aside().start(e -> {
            Counterattack c = new Counterattack(e);
            e.tell(-1010001);
            c.posts.forEach(c::man);
            e.afterAll(LOOK_MS, x -> c.look());
            e.afterAll(LONGEST_MS, x -> {
                if (c.warlord == null) {
                    c.over();
                }
            });
        });
    }

    private void man(Post p) {
        if (warlord != null) {
            return;
        }
        boolean first = regthar.random(2) == 0;
        p.who = regthar.summon(p.horde ? first ? DEFENDER : AXE_THROWER : first ? INVADER : STORMSEER,
                p.at[0], p.at[1], p.at[2], p.at[3], 0);
        if (p.horde && p.index < MARCHING) {
            regthar.ownWay(p.who);
        }
    }

    private void look() {
        for (Post p : posts) {
            if (p.who != null && !p.who.alive()) {
                p.who = null;
                fell(p);
            }
        }
        if (warlord != null && !warlord.alive()) {
            over();
            return;
        }
        if (warlord == null && kolkarDead >= ENOUGH) {
            regthar.summon(INVADER, -281.19f, -1855.54f, 92.58f, 4.85f, 0);
            warlord = regthar.summon(KROMZAR, -283.66f, -1858.45f, 92.47f, 4.85f, 0);
            regthar.summon(STORMSEER, -286.50f, -1856.18f, 92.44f, 4.85f, 0);
        }
        regthar.afterAll(LOOK_MS, x -> look());
    }

    private void fell(Post p) {
        int wait = KOLKAR_BACK_MS;
        if (p.horde) {
            long gone = posts.stream().filter(o -> o.horde && o.who == null).count();
            wait = gone > SEVERAL + 1 ? HORDE_BACK_SOON_MS : HORDE_BACK_MS;
            if (regthar.random(2) == 1) {
                regthar.say(-1010002);
            }
        } else {
            kolkarDead++;
        }
        regthar.afterAll(wait, x -> man(p));
    }

    private void over() {
        regthar.say(-1010003);
        regthar.settle();
    }
}
