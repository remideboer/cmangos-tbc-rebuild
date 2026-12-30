package org.tbc.world.spell;

import org.tbc.common.WowBuffer;
import org.tbc.world.entity.CastClock;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;

/**
 * A cast that takes time: the bar runs, a step or a blow stops or delays it, and at the end the spell goes off
 * (CMaNGOS SPELL_STATE_PREPARING).
 *
 * <p>Changes when: a cast has to be stopped or delayed by something else. What happens at the end is in
 * {@link SpellCastFinish}.
 * <p>Works with: {@link SpellEngine} (starts it), {@link CastClock} (the time that is left), {@link Pushback} and
 * {@link SpellInterrupts} (what a blow does to it), {@link SpellCooldowns} (gives the global cooldown back).
 */
final class SpellCastBar {
    static final int SPELL_FAILED_SPELL_IN_PROGRESS = 0x64;

    /**
     * Spell::m_currentSpells[CURRENT_GENERIC_SPELL] while the cast bar is running. {@code timerMs} holds the time left,
     * the number of blows so far and the full time.
     */
    record PendingCast(Player caster, GameMap map, org.tbc.world.entity.Unit target, SpellEngine.SpellInfo sp,
                       int castCount, SpellCastTargets targets, BiConsumer<Integer, byte[]> send, Runnable onFinished,
                       int[] timerMs, float castX, float castY, float castZ) {
        /** Spell::update: m_castPosition differs from the caster's position. */
        boolean casterMoved() {
            return caster.x != castX || caster.y != castY || caster.z != castZ;
        }
    }

    private final Map<Long, PendingCast> pending = new HashMap<>();

    int spellOf(Player caster) {
        PendingCast cast = pending.get(caster.guid);
        return cast != null ? cast.sp.id() : caster.channeling ? caster.channelSpell : 0;
    }

    /** The cast behind the bar of {@code caster}, or null. */
    PendingCast of(Player caster) {
        return pending.get(caster.guid);
    }

    /** Spell::SpellStart: a second press of the client is refused while a bar runs. A channel gives way to it. */
    boolean running(Player caster) {
        return pending.containsKey(caster.guid);
    }

    boolean busy(Player caster) {
        return spellOf(caster) != 0;
    }

    /** Spell::Delayed: the bar goes back, but never past its start. SMSG_SPELL_DELAYED packed caster, delay u32. */
    void struck(SpellEngine eng, Player caster) {
        PendingCast pc = pending.get(caster.guid);
        if (pc == null) {
            return;
        }
        int spell = pc.sp.id();
        if (eng.rules.interrupts.has(spell, SpellInterrupts.BY_DAMAGE)) {
            cancelCast(eng, caster, spell);
            return;
        }
        if (!eng.rules.interrupts.has(spell, SpellInterrupts.DELAYED_BY_DAMAGE) || Pushback.resisted(eng, caster, spell)) {
            return;
        }
        int delay = Math.min(CastClock.delayMs(pc.timerMs[1]++), pc.timerMs[2] - pc.timerMs[0]);
        if (delay <= 0) {
            return;
        }
        pc.timerMs[0] += delay;
        delayed(pc.map, caster, delay);
    }

    /** The same for a companion: its own update ends the cast or goes on with the time that is left. */
    void struck(SpellEngine eng, Creature companion) {
        if (companion.castClock == null || companion.casting == null) {
            return;
        }
        int spell = companion.casting.spell();
        if (eng.rules.interrupts.has(spell, SpellInterrupts.BY_DAMAGE)) {
            companion.castInterrupted = true;
        } else if (eng.rules.interrupts.has(spell, SpellInterrupts.DELAYED_BY_DAMAGE)
                && !Pushback.resisted(eng, companion, spell)) {
            int delay = companion.castClock.struck();
            if (delay > 0) {
                delayed(eng.rules.scripts.mapOf(companion), companion, delay);
            }
        }
    }

    private static void delayed(GameMap map, Unit caster, int delay) {
        WowBuffer b = new WowBuffer(16);
        b.putPackedGuid(caster.guid);
        b.putU32(delay);
        GroundAreas.broadcast(map, caster, Opcodes.SMSG_SPELL_DELAYED, b.array());
    }

    void arm(PendingCast cast) {
        pending.put(cast.caster.guid, cast);
        cast.caster.castBar = true;
    }

    /** Spell::update while SPELL_STATE_PREPARING: count the timer down, then cast(). */
    void update(SpellEngine eng, int diff, long nowMs) {
        var it = pending.values().iterator();
        List<PendingCast> due = new ArrayList<>();
        while (it.hasNext()) {
            PendingCast pc = it.next();
            // Seeded timed spells (Fireball, Lesser Heal) carry SPELL_INTERRUPT_FLAG_MOVEMENT in Spell.dbc.
            if (pc.casterMoved()) {
                it.remove();
                pc.caster.castBar = false;
                cancel(eng, pc);
                continue;
            }
            pc.timerMs[0] -= diff;
            if (pc.timerMs[0] <= 0) {
                it.remove();
                pc.caster.castBar = false;
                due.add(pc);
            }
        }
        for (PendingCast pc : due) {
            int unpaid = SpellPowerCost.castError(pc.caster, pc.sp);
            unpaid = unpaid != 0 ? unpaid : eng.rules.sight.castError(pc.caster, pc.target, pc.sp, pc.targets);
            unpaid = unpaid != 0 ? unpaid : eng.rules.posture.facingError(pc.caster, pc.target, pc.sp.id());
            unpaid = unpaid != 0 ? unpaid
                    : eng.rules.locks.castError(eng, pc.caster, pc.map, pc.sp, pc.targets, true);
            if (unpaid != 0) {
                eng.sendFail(pc.send, pc.sp.id(), unpaid, pc.castCount);
                continue;
            }
            if (Harvest.refuse(eng, pc.caster, pc.target, pc.sp, pc.targets, pc.castCount, pc.send, true)) {
                continue;
            }
            eng.finishCast(pc.caster, pc.map, pc.target, pc.sp, pc.castCount, pc.targets, nowMs, pc.send);
            pc.onFinished.run();
        }
    }

    /**
     * HandleCancelCastOpcode → InterruptNonMeleeSpells. spellId 0 matches any preparing cast.
     */
    void cancelCast(SpellEngine eng, Player caster, int spellId) {
        if (caster == null) {
            return;
        }
        PendingCast pc = pending.get(caster.guid);
        if (pc == null) {
            return;
        }
        if (spellId != 0 && pc.sp.id() != spellId) {
            return;
        }
        pending.remove(caster.guid);
        caster.castBar = false;
        cancel(eng, pc);
    }

    /** Spell::cancel while SPELL_STATE_CASTING: ResetGCD, SendInterrupted to the set, SendCastResult to the caster. */
    private void cancel(SpellEngine eng, PendingCast pc) {
        pc.caster.cooldowns.resetGcd(SpellCooldowns.GCD_CATEGORY_NORMAL);
        WowBuffer failure = new WowBuffer(16);
        failure.putPackedGuid(pc.caster.guid);
        failure.putU32(pc.sp.id());
        failure.putU8(SpellEngine.SPELL_FAILED_INTERRUPTED);
        WowBuffer other = new WowBuffer(16);
        other.putPackedGuid(pc.caster.guid);
        other.putU32(pc.sp.id());
        for (Player pl : pc.map.nearbyPlayers(pc.caster, GameMap.VISIBILITY)) {
            if (pl.session != null) {
                pl.session.send(Opcodes.SMSG_SPELL_FAILURE, failure.array());
                pl.session.send(Opcodes.SMSG_SPELL_FAILED_OTHER, other.array());
            }
        }
        pc.send.accept(Opcodes.SMSG_SPELL_FAILURE, failure.array());
        pc.send.accept(Opcodes.SMSG_SPELL_FAILED_OTHER, other.array());
        eng.sendFail(pc.send, pc.sp.id(), SpellEngine.SPELL_FAILED_INTERRUPTED, pc.castCount);
    }
}
