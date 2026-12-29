package org.tbc.world.routine;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.ecology.HabitatService;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Guid;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.world.World;

import java.util.ArrayList;
import java.util.List;

/** WorldSim guard posts (docs/features/worldsim/guard-post-step-1.md). Off unless {@code WorldSim.Enable = 1}. */
public final class GuardPostService {
    private static final int CHECK_MS = 1000;
    private static final Logger log = LoggerFactory.getLogger(GuardPostService.class);

    private List<GuardPost> posts = List.of();
    private int sinceCheckMs;

    /** After the spawns of the world are placed. */
    public void start(World world) {
        if (!HabitatService.enabled(world)) {
            return;
        }
        List<GuardPost> started = new ArrayList<>();
        for (GuardPostSpec spec : GuardPostCatalog.read(HabitatService.directory(world).resolve("posts"))) {
            Creature[] guards = guards(world, spec);
            if (guards == null || guards[0].entry != spec.npc() || guards[1].entry != spec.npc()) {
                log.warn("worldsim post {} is off: its guards are not npc {} on map {}", spec.id(), spec.npc(),
                        spec.map());
                continue;
            }
            started.add(new GuardPost(spec));
            log.info("worldsim post {}: active", spec.id());
        }
        posts = started;
    }

    public void tick(World world, int diff) {
        if (posts.isEmpty()) {
            return;
        }
        sinceCheckMs += diff;
        if (sinceCheckMs < CHECK_MS) {
            return;
        }
        int passed = sinceCheckMs;
        sinceCheckMs = 0;
        for (GuardPost post : posts) {
            Creature[] guards = guards(world, post.spec);
            if (guards != null) {
                post.check(world, world.map(post.spec.map(), 0), guards, passed);
            }
        }
    }

    /** Walks between its post and its place of rest. */
    public boolean employs(Creature c) {
        return posts.stream().anyMatch(post -> post.spec.map() == c.mapId && post.spec.guards().contains((int) c.guid));
    }

    /** {@code .guardpost} and {@code .guardpost relieve}. */
    public String handleCommand(World world, Player p, boolean relieve) {
        if (posts.isEmpty()) {
            return "No guard posts are active (" + HabitatService.ENABLE + " in mangosd.conf).";
        }
        if (relieve) {
            if (!world.testers.mayTest(world, p)) {
                return "You do not have access to that command.";
            }
            posts.forEach(GuardPost::relieveNow);
        }
        StringBuilder out = new StringBuilder();
        for (GuardPost post : posts) {
            out.append(out.isEmpty() ? "" : "\n").append(post.spec.name()).append(": guard ")
                    .append(post.guardOnDuty()).append(" is on duty, ");
            if (post.reliefUnderWay()) {
                out.append("the relief is on his way.");
            } else if (post.nextReliefMs() == 0) {
                out.append("the relief comes as soon as he can.");
            } else {
                out.append("relief in ").append((post.nextReliefMs() + 59_999) / 60_000).append(" min.");
            }
        }
        return out.toString();
    }

    /** @return null when one is not on the map */
    private static Creature[] guards(World world, GuardPostSpec spec) {
        GameMap map = world.map(spec.map(), 0);
        Creature first = map.creatures.get(Guid.HIGH_CREATURE | (spec.guards().get(0) & 0xFFFFFFFFL));
        Creature second = map.creatures.get(Guid.HIGH_CREATURE | (spec.guards().get(1) & 0xFFFFFFFFL));
        return first == null || second == null ? null : new Creature[] {first, second};
    }
}
