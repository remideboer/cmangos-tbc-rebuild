package org.tbc.world.world;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.MirrorTimer;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.Liquid;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.DeathHandler;
import org.tbc.world.session.WorldSession;
import org.tbc.world.spell.AuraEngine;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Player::UpdateMirrorTimers: breath under water, fatigue far out at sea, lava. Water inside buildings is unknown, and
 * a building may stand dry under the level of a lake. So breath runs out only while the client says it swims.
 *
 * <p>Changes when: the rules for breath, fatigue or lava change.
 * <p>Works with: {@link Liquid} (what the player is in), {@link MirrorTimer} (the bars on the screen),
 * {@link EnvironmentalDamage} (the harm), {@link WorldSession} (calls it every tick).
 */
public final class Hazards {
    /** MirrorTimer::Type. */
    private static final int FATIGUE = 0;
    private static final int BREATH = 1;
    private static final int FEIGN_DEATH = 2;

    private static final int FULL_MS = 60_000;
    private static final int LAVA_MS = 1_000;
    private static final int LAVA_MIN = 605;
    private static final int LAVA_MAX = 610;

    private Hazards() {
    }

    public static void step(World world, WorldSession s, int diff) {
        Player p = s.player();
        if (p == null || p.teleportPending) {
            return;
        }
        p.bars.showTo(s);
        Liquid liquid = p.gmMode || p.hasSpiritOfRedemption() ? null : world.terrain.liquid(p.mapId, p.x, p.y);
        if (liquid != null && !liquid.reaches(p.z)) {
            liquid = null;
        }
        breathe(world, p, liquid, diff);
        tire(world, p, liquid, diff);
        burn(world, p, liquid, diff);
        show(p, BREATH, p.bars.breath);
        show(p, FATIGUE, p.bars.fatigue);
        showFeignDeath(world, p);
    }

    private static void breathe(World world, Player p, Liquid liquid, int diff) {
        MirrorTimer bar = p.bars.breath;
        if (liquid == null || !p.alive()) {
            bar.stop();
            return;
        }
        int length = (int) (FULL_MS * p.waterBreathingIntervalMultiplier());
        if (bar.step(length > 0 && has(p, MovementInfo.MOVEFLAG_SWIMMING) && liquid.covers(p.z), length, diff)) {
            EnvironmentalDamage.deal(world, p, EnvironmentalDamage.DROWNING, fifth(p));
        }
    }

    private static void tire(World world, Player p, Liquid liquid, int diff) {
        MirrorTimer bar = p.bars.fatigue;
        if (liquid == null || !p.alive() && !p.ghost) {
            bar.stop();
            return;
        }
        boolean carried = p.taxiRide != null || has(p, MovementInfo.MOVEFLAG_ONTRANSPORT);
        if (!bar.step(!carried && liquid.highSea(p.z), FULL_MS, diff)) {
            return;
        }
        if (p.ghost) {
            DeathHandler.toGraveyard(p.session, world);
        } else {
            EnvironmentalDamage.deal(world, p, EnvironmentalDamage.EXHAUSTED, fifth(p));
        }
    }

    private static void burn(World world, Player p, Liquid liquid, int diff) {
        MirrorTimer bar = p.bars.lava;
        if (liquid == null || !p.alive()) {
            bar.stop();
        } else if (bar.step(liquid.burns(p.z), LAVA_MS, diff)) {
            EnvironmentalDamage.deal(world, p, EnvironmentalDamage.LAVA, roll(LAVA_MIN, LAVA_MAX));
        }
    }

    private static boolean has(Player p, int moveFlag) {
        return p.movement != null && (p.movement.moveFlags & moveFlag) != 0;
    }

    private static int fifth(Player p) {
        return p.maxHealth() / 5 + roll(0, p.level - 1);
    }

    private static int roll(int min, int max) {
        return ThreadLocalRandom.current().nextInt(min, max + 1);
    }

    private static void show(Player p, int type, MirrorTimer bar) {
        if (!bar.takeChange()) {
            return;
        }
        if (bar.active()) {
            start(p, type, bar.remainingMs(), bar.durationMs(), bar.scale(), 0);
        } else {
            stop(p, type);
        }
    }

    /** The bar of Feign Death only counts down with the buff. */
    private static void showFeignDeath(World world, Player p) {
        Unit.Aura held = p.isFeigningDeath() ? p.auras.stream().filter(a -> world.spells.catalog.info(a.spellId()) != null
                && world.spells.catalog.info(a.spellId()).aura() == AuraEngine.SPELL_AURA_FEIGN_DEATH && a.durationMs() > 0)
                .findFirst().orElse(null) : null;
        int spell = held == null ? 0 : held.spellId();
        if (spell == p.bars.feigning) {
            return;
        }
        p.bars.feigning = spell;
        if (held == null) {
            stop(p, FEIGN_DEATH);
        } else {
            start(p, FEIGN_DEATH, (int) Math.max(0, held.expireAtMs() - world.nowMs()), held.durationMs(),
                    MirrorTimer.DRAINS, spell);
        }
    }

    private static void start(Player p, int type, int remaining, int duration, int scale, int spell) {
        WowBuffer b = new WowBuffer(21);
        b.putU32(type);
        b.putU32(remaining);
        b.putU32(duration);
        b.putU32(scale);
        b.putU8(0); // paused
        b.putU32(spell);
        p.session.send(Opcodes.SMSG_START_MIRROR_TIMER, b.array());
    }

    private static void stop(Player p, int type) {
        WowBuffer b = new WowBuffer(4);
        b.putU32(type);
        p.session.send(Opcodes.SMSG_STOP_MIRROR_TIMER, b.array());
    }
}
