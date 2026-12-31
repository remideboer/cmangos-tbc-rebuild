package org.tbc.world.vmap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** A whole building, tree or rock from a .vmo file, made of one or more {@link GroupModel}s. CMaNGOS WorldModel.cpp. */
final class WorldModel {
    private static final Logger log = LoggerFactory.getLogger(WorldModel.class);

    private final List<GroupModel> groups;
    private final Bih groupTree;

    WorldModel(List<GroupModel> groups, Bih groupTree) {
        this.groups = groups;
        this.groupTree = groupTree;
    }

    /**
     * Null when the file is missing or not a VMAP_7.0 model; the log then says that the building has no walls and floors.
     * A missing doodad (.m2) is normal: the extractor writes none for a doodad that one walks through.
     */
    static WorldModel read(Path file) {
        String wrong = "the file is missing";
        if (Files.isRegularFile(file)) {
            try {
                WorldModel model = parse(VMapReader.open(file));
                if (model != null) {
                    return model;
                }
                wrong = "it is not in the VMAP_7.0 layout";
            } catch (IOException | RuntimeException e) {
                wrong = e.toString();
            }
        } else if (file.getFileName().toString().endsWith(".m2.vmo")) {
            return null;
        }
        log.warn("Building {} not loaded: enemies see and walk through its walls and floors. {}", file.getFileName(), wrong);
        return null;
    }

    private static WorldModel parse(VMapReader r) {
        if (!r.chunk(VMapManager.MAGIC) || !r.chunk("WMOD")) {
            return null;
        }
        r.u32();
        r.u32();
        List<GroupModel> groups = new ArrayList<>();
        Bih groupTree = Bih.empty();
        if (r.chunk("GMOD")) {
            int count = r.count(1);
            for (int i = 0; i < count; i++) {
                GroupModel g = GroupModel.read(r);
                if (g == null) {
                    return null;
                }
                groups.add(g);
            }
            if (!r.chunk("GBIH")) {
                return null;
            }
            groupTree = Bih.read(r);
        }
        return new WorldModel(groups, groupTree);
    }

    boolean intersectRay(Ray ray, float[] distance) {
        if (groups.size() == 1) {
            return groups.get(0).intersectRay(ray, distance);
        }
        boolean[] hit = {false};
        groupTree.intersectRay(ray, (rr, entry, d) -> {
            if (groups.get(entry).intersectRay(rr, d)) {
                hit[0] = true;
            }
            return hit[0] && !rr.nearest();
        }, distance);
        return hit[0];
    }

    /** WorldModel::IntersectPoint: the room whose floor is closest under the point, or null. */
    Room roomAt(float[] point, float[] down) {
        Room[] nearest = {null};
        groupTree.intersectRay(Ray.at(point, down), (rr, entry, d) -> {
            float under = groups.get(entry).floorUnder(point, down);
            if (under < (nearest[0] == null ? Float.POSITIVE_INFINITY : nearest[0].floor())) {
                nearest[0] = new Room(groups.get(entry).flags(), under);
            }
            return false;
        }, new float[]{Room.POINT});
        return nearest[0];
    }
}
