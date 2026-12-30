package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.training.TravelDonkey;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashMap;
import java.util.Map;

/**
 * Effect 68: Kick, Counterspell and the like end a cast and lock its school for the duration of the interrupt.
 *
 * <p>Changes when: an interrupt has other conditions or another result.
 * <p>Works with: {@link SpellRules} (calls it for the effect), {@link CastInterrupt} (stops the cast),
 * {@link SchoolLockout} (the school that is locked), {@link SpellCastBar} (which casts a blow can stop).
 */
public final class SpellInterrupts {
    private static final Logger log = LoggerFactory.getLogger(SpellInterrupts.class);
    /** SpellInterruptFlags. */
    public static final int BY_MOVEMENT = 0x01;
    public static final int DELAYED_BY_DAMAGE = 0x02;
    public static final int BY_COMBAT = 0x08;
    public static final int BY_DAMAGE = 0x10;
    private static final int ATTR_COOLDOWN_ON_EVENT = 0x02000000;
    /** An ordinary spell with a cast bar, for an engine without spell_template. */
    private static final Row SPELL = new Row(0x0F, NpcSpellRules.PREVENTED_BY_SILENCE, false);

    public record Row(int flags, int prevention, boolean cooldownOnEvent) {
    }

    /** As for every mount: a step or a blow stops the cast, silence does not. */
    private final Map<Integer, Row> rows = new HashMap<>(Map.of(TravelDonkey.SPELL, new Row(0x1F, 0, false)));

    public void put(int spell, Row row) {
        rows.put(spell, row);
    }

    private Row of(int spell) {
        return rows.getOrDefault(spell, SPELL);
    }

    boolean has(int spell, int flag) {
        return (of(spell).flags() & flag) != 0;
    }

    /** Spell::IsInterruptible. */
    public boolean interruptible(int spell) {
        Row row = of(spell);
        return (row.flags() & BY_COMBAT) != 0 && row.prevention() == NpcSpellRules.PREVENTED_BY_SILENCE;
    }

    /** The aura {@code spell} of {@code owner} ends; see {@link SpellCastFinish#startWaiting}. */
    void ended(Unit owner, int spell) {
        if (of(spell).cooldownOnEvent() && owner instanceof Player p && p.spells.contains(spell)) {
            p.endedNow.add(spell);
        }
    }

    /** Once per step: the cooldowns that begin now. */
    public void startWaiting(SpellEngine e, Player p, long nowMs) {
        if (p.session != null) {
            SpellCastFinish.startWaiting(e, p, nowMs);
        }
    }

    /** The caster has to stand still for it. */
    public boolean rooted(int spell) {
        return (of(spell).flags() & BY_MOVEMENT) != 0;
    }

    /** WorldObject::CheckLockout as IsSpellReady asks it. */
    public boolean locked(Unit caster, SpellEngine.SpellInfo sp, long nowMs) {
        return of(sp.id()).prevention() == NpcSpellRules.PREVENTED_BY_SILENCE
                && caster.lockout.blocks(sp.school(), nowMs);
    }

    boolean ready(Player caster, SpellEngine.SpellInfo sp, int category, long nowMs) {
        return caster.cooldowns.isSpellReady(sp.id(), category, nowMs) && !locked(caster, sp, nowMs);
    }

    /** Spell::EffectInterruptCast. A target that casts nothing loses nothing. */
    public void interrupt(SpellEngine e, Unit target, SpellEngine.SpellInfo by, long nowMs) {
        int casting = !target.alive() ? 0 : target instanceof Creature c ? c.castingSpell()
                : target instanceof Player p ? e.castingSpell(p) : 0;
        SpellEngine.SpellInfo sp = e.info(casting);
        if (sp == null || !interruptible(casting)) {
            return;
        }
        // A second effect does not carry the duration of its spell.
        SpellEngine.SpellInfo whole = e.info(by.id());
        int lockMs = whole == null ? by.durationMs() : whole.durationMs();
        if (target instanceof Creature c) {
            // The cast bar and the channel end in the creature's next update.
            c.castInterrupted = true;
        } else if (target instanceof Player p) {
            CastInterrupt.stop(e, p);
            sendLockout(e, p, sp.school(), lockMs, nowMs);
        }
        target.lockout.lock(sp.school(), lockMs, nowMs);
    }

    /** Player::LockOutSpells: the client greys out every spell of the school that is not already waiting longer. */
    private void sendLockout(SpellEngine e, Player p, int schoolMask, int durationMs, long nowMs) {
        if (p.session == null || durationMs <= 0) {
            return;
        }
        WowBuffer b = new WowBuffer(16 + p.spells.size() * 8);
        b.putU64(p.guid);
        b.putU8(0);
        for (int spell : p.spells) {
            SpellEngine.SpellInfo known = e.info(spell);
            if (known != null && (known.school() & schoolMask) != 0 && !of(spell).cooldownOnEvent()
                    && p.cooldowns.isSpellReady(spell, e.categories.category(spell), nowMs + durationMs)) {
                b.putU32(spell);
                b.putU32(durationMs);
            }
        }
        p.session.send(Opcodes.SMSG_SPELL_COOLDOWN, b.array());
    }

    void load(Connection c) {
        try (Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT Id, InterruptFlags, PreventionType, Attributes FROM spell_template")) {
            while (rs.next()) {
                put(rs.getInt("Id"), new Row(SpellTemplateLoader.sqlInt(rs, "InterruptFlags"), rs.getInt("PreventionType"),
                        (SpellTemplateLoader.sqlInt(rs, "Attributes") & ATTR_COOLDOWN_ON_EVENT) != 0));
            }
        } catch (Exception e) {
            log.warn("interrupt flags of spells not loaded, every cast can be interrupted: {}", e.getMessage());
        }
    }
}
