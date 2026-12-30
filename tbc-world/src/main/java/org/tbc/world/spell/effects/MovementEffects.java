package org.tbc.world.spell.effects;

import static org.tbc.world.spell.SpellEngine.EFFECT_BIND;
import static org.tbc.world.spell.SpellEngine.EFFECT_CHARGE;
import static org.tbc.world.spell.SpellEngine.EFFECT_CHARGE_DEST;
import static org.tbc.world.spell.SpellEngine.EFFECT_KNOCKBACK_FROM_POSITION;
import static org.tbc.world.spell.SpellEngine.EFFECT_KNOCK_BACK;
import static org.tbc.world.spell.SpellEngine.EFFECT_LEAP;
import static org.tbc.world.spell.SpellEngine.EFFECT_LEAP_BACK;
import static org.tbc.world.spell.SpellEngine.EFFECT_PULL_TOWARDS;
import static org.tbc.world.spell.SpellEngine.EFFECT_PULL_TOWARDS_DEST;
import static org.tbc.world.spell.SpellEngine.EFFECT_SEND_TAXI;
import static org.tbc.world.spell.SpellEngine.EFFECT_STUCK;
import static org.tbc.world.spell.SpellEngine.EFFECT_SUMMON_PLAYER;
import static org.tbc.world.spell.SpellEngine.EFFECT_TELEPORT_GRAVEYARD;
import static org.tbc.world.spell.SpellEngine.EFFECT_TELEPORT_UNITS;
import static org.tbc.world.spell.SpellEngine.EFFECT_TELEPORT_UNITS_FACE_CASTER;

import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.BattlegroundMaps;
import org.tbc.world.map.GraveyardManager;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.pvp.Honor;
import org.tbc.world.spell.ChargeMove;
import org.tbc.world.spell.Rituals;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.spell.SpellEngine.SpellInfo;

/**
 * Effects that move somebody: teleports, charges, leaps, knockbacks, pulls and taxis, and the home that a Hearthstone
 * returns to.
 *
 * <p>Changes when: a spell effect moves somebody in another way.
 * <p>Works with: {@link EffectTable} (finds the class for an effect), {@link ChargeMove} (the path of a charge),
 * {@link Rituals} (the offer to be summoned), {@link GraveyardManager} (the nearest graveyard).
 */
public final class MovementEffects {

    private MovementEffects() {
    }

    /** CMaNGOS Movement::gravity — EffectPullTowards projectile Z. */
    public static final float MOVEMENT_GRAVITY = 19.29110527038574f;

    static void register(EffectTable t) {
        t.register(EFFECT_TELEPORT_UNITS, (e, caster, target, sp, now) -> {
            e.rules.teleport(e, target, sp);
            return 0;
        });
        t.register(EFFECT_TELEPORT_UNITS_FACE_CASTER, (e, caster, target, sp, now) -> {
            teleportUnitsFaceCaster(caster, target);
            return 0;
        });
        t.register(EFFECT_STUCK, (e, caster, target, sp, now) -> {
            stuck(caster);
            return 0;
        });
        t.register(EFFECT_SUMMON_PLAYER, (e, caster, target, sp, now) -> {
            Rituals.offer(caster, target, now);
            return 0;
        });
        t.register(EFFECT_BIND, (e, caster, target, sp, now) -> {
            bindHearth(target);
            return 0;
        });
        t.register(EFFECT_SEND_TAXI, (e, caster, target, sp, now) -> {
            sendTaxi(target, sp.misc());
            return 0;
        });
        t.register(EFFECT_CHARGE, (e, caster, target, sp, now) -> {
            charge(e, caster, target);
            return 0;
        });
        t.register(EFFECT_CHARGE_DEST, (e, caster, target, sp, now) -> {
            chargeDest(caster, sp.maxRange());
            return 0;
        });
        t.register(EFFECT_TELEPORT_GRAVEYARD, (e, caster, target, sp, now) -> {
            teleportGraveyard(target, GraveyardManager.seeded());
            return 0;
        });
        t.register(EFFECT_PULL_TOWARDS, (e, caster, target, sp, now) -> {
            pullTowards(caster, target, sp.misc());
            return 0;
        });
        t.register(EFFECT_PULL_TOWARDS_DEST, (e, caster, target, sp, now) -> {
            if (caster != null) {
                float destX = caster.x + sp.maxRange() * (float) Math.cos(caster.o);
                float destY = caster.y + sp.maxRange() * (float) Math.sin(caster.o);
                pullTowardsDest(target, destX, destY, caster.z, sp.misc());
            }
            return 0;
        });
        t.register(EFFECT_LEAP, (e, caster, target, sp, now) -> {
            e.rules.leap(target, sp);
            return 0;
        });
        t.register(EFFECT_LEAP_BACK, (e, caster, target, sp, now) -> {
            leapBack(caster, target, sp.misc() / 10f, (sp.minDmg() + sp.maxDmg()) / 2 / 10f);
            return 0;
        });
        t.register(EFFECT_KNOCK_BACK, (e, caster, target, sp, now) -> {
            knockBack(caster, target, sp.misc() / 10f, Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2) / 10f);
            return 0;
        });
        t.register(EFFECT_KNOCKBACK_FROM_POSITION, (e, caster, target, sp, now) -> {
            if (caster != null) {
                knockBackFromPosition(target, caster.x, caster.y,
                        sp.misc() / 10f, Math.max(0, (sp.minDmg() + sp.maxDmg()) / 2) / 10f);
            }
            return 0;
        });
    }

    /**
     * Effect 5 — SPELL_EFFECT_TELEPORT_UNITS. CMaNGOS NearTeleportTo dest; taxi is a no-op.
     * Hearthstone 8690 dest is homebind (TARGET_LOCATION_DATABASE).
     */
    public static void teleportUnits(Unit target, int mapId, float x, float y, float z, float o) {
        if (target == null) {
            return;
        }
        if ((target.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_TAXI_FLIGHT) != 0) {
            return;
        }
        target.mapId = mapId;
        target.relocate(x, y, z, o);
    }

    /**
     * Effect 43 — SPELL_EFFECT_TELEPORT_UNITS_FACE_CASTER. CMaNGOS NearTeleportTo dest
     * facing -caster orientation. Summon Player 20279. Dest stand-in is caster xyz.
     */
    public static void teleportUnitsFaceCaster(Unit caster, Unit target) {
        if (caster == null || target == null) {
            return;
        }
        teleportUnits(target, target.mapId, caster.x, caster.y, caster.z, -caster.o);
    }

    /**
     * Effect 84 — SPELL_EFFECT_STUCK. CMaNGOS player caster, taxi no-op; continent nudge
     * GetNearPoint 10 yd along facing (hearth/dungeon paths later). Stuck 7355.
     */
    public static void stuck(Unit caster) {
        if (!(caster instanceof Player p)) {
            return;
        }
        if ((p.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_TAXI_FLIGHT) != 0) {
            return;
        }
        float destX = p.x + 10f * (float) Math.cos(p.o);
        float destY = p.y + 10f * (float) Math.sin(p.o);
        p.relocate(destX, destY, p.z, p.o);
    }

    /** Effect 11 — SPELL_EFFECT_BIND. CMaNGOS EffectBind: player target only, hearth at GetAreaId. */
    public static void bindHearth(Unit target) {
        if (!(target instanceof Player p)) {
            return;
        }
        // Prefer area (inn/subzone) when known; zone is the parent fallback (create / ZONEUPDATE).
        int areaId = p.areaId != 0 ? p.areaId : p.zoneId;
        p.setHomebindToLocation(p.mapId, areaId, p.x, p.y, p.z);
    }

    /**
     * Effect 123 — SPELL_EFFECT_SEND_TAXI. CMaNGOS ActivateTaxiPathTo(misc) on player target.
     * Taxi Stair of Destiny to Honor Hold 34907 is path 564.
     */
    public static void sendTaxi(Unit target, int pathId) {
        if (!(target instanceof Player p) || pathId <= 0) {
            return;
        }
        p.startTaxiFlight(pathId);
    }

    /**
     * Effect 96 — SPELL_EFFECT_CHARGE. CMaNGOS MoveCharge to unitTarget.
     */
    public static void charge(SpellEngine e, Unit caster, Unit target) {
        ChargeMove.run(e, caster, target);
    }

    /**
     * Effect 149 — SPELL_EFFECT_CHARGE_DEST. CMaNGOS MoveCharge to dest. Eagle Swoop 44732.
     * v1 dest is SpellInfo.maxRange along caster facing (TARGET_FLAG_DEST_LOCATION stand-in).
     */
    public static void chargeDest(Unit caster, float dist) {
        if (caster == null) {
            return;
        }
        float destX = caster.x + dist * (float) Math.cos(caster.o);
        float destY = caster.y + dist * (float) Math.sin(caster.o);
        float o = (float) Math.atan2(destY - caster.y, destX - caster.x);
        caster.relocate(destX, destY, caster.z, o);
    }

    /**
     * Effect 120 — SPELL_EFFECT_TELEPORT_GRAVEYARD. CMaNGOS player + IsBattleGround
     * RepopAtGraveyard. Graveyard Teleport Test 24253.
     */
    public static void teleportGraveyard(Unit target, GraveyardManager yards) {
        if (!(target instanceof Player p) || yards == null || !BattlegroundMaps.isBattleground(p.mapId)) {
            return;
        }
        GraveyardManager.Loc gy = yards.closest(p.mapId, p.x, p.y, p.z, p.team, 0);
        if (gy == null) {
            return;
        }
        p.deathTimerEndsAtMs = 0;
        teleportUnits(p, gy.map(), gy.x(), gy.y(), gy.z(), gy.o());
    }

    /**
     * Effect 124 — SPELL_EFFECT_PULL_TOWARDS. CMaNGOS KnockBackWithAngle toward caster.
     * Magnetic Pull 28337 misc 300 is speedXY 30. Dist below 0.1 is a no-op.
     */
    public static void pullTowards(Unit caster, Unit target, int misc) {
        if (caster == null || target == null) {
            return;
        }
        float dx = caster.x - target.x;
        float dy = caster.y - target.y;
        float dz = caster.z - target.z;
        float dist = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist < 0.1f) {
            return;
        }
        float speedXY = Math.max(1, misc) * 0.1f;
        float time = dist / speedXY;
        float speedZ = (dz + 0.5f * time * time * MOVEMENT_GRAVITY) / time;
        float angle = (float) Math.atan2(dy, dx);
        target.knockBackWithAngle(angle, speedXY, speedZ);
    }

    /**
     * Effect 145 — SPELL_EFFECT_PULL_TOWARDS_DEST. CMaNGOS EffectPullTowards dest branch:
     * 2D dist to dest, projectile Z from dest. Black Hole Effect 46230 misc 150 is speedXY 15.
     * v1 dest is caster xyz offset by SpellInfo.maxRange along facing.
     */
    public static void pullTowardsDest(Unit target, float destX, float destY, float destZ, int misc) {
        if (target == null) {
            return;
        }
        float dx = destX - target.x;
        float dy = destY - target.y;
        float dist = (float) Math.sqrt(dx * dx + dy * dy);
        if (dist < 0.1f) {
            return;
        }
        float speedXY = Math.max(1, misc) * 0.1f;
        float time = dist / speedXY;
        float speedZ = (destZ - target.z + 0.5f * time * time * MOVEMENT_GRAVITY) / time;
        float angle = (float) Math.atan2(dy, dx);
        target.knockBackWithAngle(angle, speedXY, speedZ);
    }

    /**
     * Effect 138 — SPELL_EFFECT_LEAP_BACK. CMaNGOS KnockBackFrom(unitTarget) on caster.
     * Negative Jump 40622 is misc 100 / damage -350. Taxi flight is a no-op.
     */
    public static void leapBack(Unit caster, Unit target, float horiz, float vert) {
        if (caster == null || target == null) {
            return;
        }
        if ((caster.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_TAXI_FLIGHT) != 0) {
            return;
        }
        caster.knockBackFrom(target, horiz, vert);
    }

    /**
     * Effect 98 — SPELL_EFFECT_KNOCK_BACK. CMaNGOS KnockBackFrom(caster, misc/10, damage/10).
     * Rooted targets skip. Knockback 10689.
     */
    public static void knockBack(Unit caster, Unit target, float horiz, float vert) {
        if (caster == null || target == null) {
            return;
        }
        target.knockBackFrom(caster, horiz, vert);
    }

    /**
     * Effect 144 — SPELL_EFFECT_KNOCKBACK_FROM_POSITION. CMaNGOS KnockBackWithAngle away from dest.
     * Spectral Blast 44866 misc 125 / damage 75. Dest stand-in is caster xyz.
     */
    public static void knockBackFromPosition(Unit target, float destX, float destY, float horiz, float vert) {
        if (target == null) {
            return;
        }
        float angle = (float) Math.atan2(destY - target.y, destX - target.x) + (float) Math.PI;
        target.knockBackWithAngle(angle, horiz, vert);
    }
}
