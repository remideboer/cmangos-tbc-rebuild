package org.tbc.world.spell;

import org.tbc.world.ai.MotionMaster;
import org.tbc.world.ai.PathFinder;
import org.tbc.world.ai.Waypoint;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.Broadcaster;

import java.util.List;

/**
 * The way of a player who charges: the client only moves its own character when the server sends it the way (CMaNGOS
 * MotionMaster::MoveCharge).
 */
public final class ChargeMove {
    /** SpellEffects.cpp BASE_CHARGE_SPEED in yards per second. */
    public static final float SPEED = 27f;
    /** SpellDefines.h SPELL_FAILED_ROOTED. */
    static final int SPELL_FAILED_ROOTED = 0x62;
    /** Intercept 1-5 and Feral Charge: SMSG_SPELL_GO before the spline, like the Charge ranks. */
    static final java.util.Set<Integer> OTHER_CHARGES = java.util.Set.of(20252, 20616, 20617, 25272, 25275, 16979);
    private static final float MIN_CONTACT = 0.5f;

    private ChargeMove() {
    }

    public static boolean isCharge(SpellEngine.SpellInfo sp) {
        return sp != null && sp.effect() == SpellEngine.EFFECT_CHARGE;
    }

    /** Spell::CheckCast for SPELL_EFFECT_CHARGE. */
    static int castError(Player caster, SpellEngine.SpellInfo sp) {
        return isCharge(sp) && caster.rooted() ? SPELL_FAILED_ROOTED : 0;
    }

    /** The server stands at the end point at once; clients see the run. */
    public static void run(SpellEngine engine, Unit caster, Unit target) {
        if (caster == null || target == null) {
            return;
        }
        double distance = Math.hypot(target.x - caster.x, target.y - caster.y);
        float reach = Math.max(MIN_CONTACT, target.getFloat(UpdateFields.UNIT_FIELD_COMBATREACH));
        if (distance <= reach) {
            caster.setFacingTo(target.x, target.y);
            return;
        }
        float part = (float) ((distance - reach) / distance);
        float x = caster.x + (target.x - caster.x) * part;
        float y = caster.y + (target.y - caster.y) * part;
        List<Waypoint> path = path(engine, caster, x, y, target.z);
        GameMap map = engine.effectMap;
        if (map != null) {
            byte[] spline = MotionMaster.chargeMove(caster, path, SPEED, target.guid);
            if (engine.scriptWire != null) {
                engine.scriptWire.toSet(Opcodes.SMSG_MONSTER_MOVE, spline);
            } else {
                Broadcaster.nearbyAndSelf(map, caster, GameMap.VISIBILITY, Opcodes.SMSG_MONSTER_MOVE, spline);
            }
        }
        Waypoint end = path.getLast();
        caster.relocate(end.x(), end.y(), end.z(),
                (float) Math.atan2(target.y - end.y(), target.x - end.x()));
    }

    private static List<Waypoint> path(SpellEngine engine, Unit caster, float x, float y, float z) {
        PathFinder finder = engine.chargePaths.get();
        int mapId = caster instanceof Player p ? p.mapId : ((Creature) caster).mapId;
        if (finder != null) {
            PathFinder.Result r = finder.calculate(mapId, caster.x, caster.y, caster.z, x, y, z, false, false);
            if (!r.nopath() && r.usable() && !r.points().isEmpty()) {
                return r.points();
            }
        }
        return List.of(new Waypoint(x, y, z));
    }

    /** Travel time, so that the first swing falls when the client arrives. */
    public static int travelMs(double yards) {
        return (int) (yards / SPEED * 1000);
    }
}
