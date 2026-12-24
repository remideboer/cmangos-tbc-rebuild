package org.tbc.world.world;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.UpdateBuilder;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.stream.IntStream;

/**
 * Sends the fields that an aura changed on a unit: stats, damage, attack speed, flags, size, model. Fields of the unit
 * go to everyone near, the player part of the sheet only to the player.
 */
public final class SheetDiff {
    private final Unit unit;
    private final int[] before;

    private SheetDiff(Unit unit) {
        this.unit = unit;
        this.before = unit.values.clone();
    }

    public static SheetDiff of(Unit unit) {
        return new SheetDiff(unit);
    }

    public void send(GameMap map) {
        int[] shared = changed(0, Math.min(UpdateFields.UNIT_END, before.length));
        if (shared.length > 0) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(unit, shared));
            Broadcaster.nearbyAndSelfSink(map, unit, GameMap.VISIBILITY).accept(upd.opcode(), upd.payload());
        }
        int[] own = changed(UpdateFields.UNIT_END, before.length);
        if (own.length > 0 && unit instanceof Player p && p.session != null) {
            var upd = UpdateBuilder.maybeCompress(UpdateBuilder.values(p, own));
            p.session.send(upd.opcode(), upd.payload());
        }
    }

    private int[] changed(int from, int to) {
        return IntStream.range(from, to).filter(i -> unit.values[i] != before[i]).toArray();
    }
}
