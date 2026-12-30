package org.tbc.world.companion;

import org.tbc.world.combat.AutoShot;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.World;

/**
 * Companion warns its owner about low mana, low health in combat and low ammo: party chat plus the /oom or /healme text
 * emote. Throttled per companion
 * ({@link CompanionCalloutConfig#checkIntervalMs}), once per trigger per {@link CompanionCalloutConfig#cooldownMs},
 * and re-armed only after the value rose above threshold + margin.
 *
 * <p>Changes when: a companion has to warn for something else, or at another moment.
 * <p>Works with: {@link CompanionCalloutConfig} (when to warn), {@link CompanionBehavior} (calls it every step),
 * {@link CompanionSpeech} (says it, with /oom or /healme).
 */
public final class CompanionCallouts {
    /** EmotesText.dbc (2.4.3): OOM, HEALME. */
    public static final int TEXT_EMOTE_OOM = 323;
    public static final int TEXT_EMOTE_HEALME = 326;
    static final long MANA_SHORT_WINDOW_MS = 2_000;

    public enum Trigger {
        MANA_LOW("I'm almost out of mana!", TEXT_EMOTE_OOM),
        MANA_OUT("Out of mana!", TEXT_EMOTE_OOM),
        HEALTH_LOW("I need healing!", TEXT_EMOTE_HEALME),
        AMMO_LOW("Running low on ammo!", 0),
        AMMO_OUT("Out of ammo!", 0);

        public final String text;
        public final int textEmote;

        Trigger(String text, int textEmote) {
            this.text = text;
            this.textEmote = textEmote;
        }
    }

    /** Per-companion callout state (on {@link Companion#callouts}). */
    public static final class State {
        long nextCheckMs;
        final long[] lastFiredMs = new long[Trigger.values().length];
        final boolean[] disarmed = new boolean[Trigger.values().length];
    }

    /** Measured values of one check; -1 = not applicable (no mana bar, no ranged weapon). */
    record Reading(int manaPct, boolean manaShort, int healthPct, boolean inCombat, int ammo) {
    }

    private CompanionCallouts() {
    }

    public static void tick(World world, Player owner, Companion companion, long nowMs) {
        CompanionCalloutConfig cfg = CompanionCalloutConfig.get();
        if (!cfg.enabled() || companion == null || nowMs < companion.callouts.nextCheckMs) {
            return;
        }
        companion.callouts.nextCheckMs = nowMs + cfg.checkIntervalMs();
        long metric = org.tbc.world.world.TickMetrics.begin();
        Reading r = read(world, companion, nowMs);
        for (Trigger t : decide(companion.callouts, cfg, r, nowMs)) {
            CompanionSpeech.say(owner, companion, t.text, t.textEmote);
        }
        org.tbc.world.world.TickMetrics.end("companion.callouts", metric);
    }

    static Reading read(World world, Companion companion, long nowMs) {
        Creature body = companion.worldBody();
        Player snap = companion.snapshot();
        int manaPct = -1;
        if (snap != null) {
            int max = snap.getInt(UpdateFields.UNIT_FIELD_MAXPOWER1);
            if (max > 0) {
                manaPct = pct(snap.getInt(UpdateFields.UNIT_FIELD_POWER1), max);
            }
        }
        int healthPct = -1;
        boolean inCombat = false;
        if (body != null && body.alive()) {
            healthPct = pct(body.health(), body.maxHealth());
            inCombat = body.inCombat || (body.getInt(UpdateFields.UNIT_FIELD_FLAGS)
                    & org.tbc.world.entity.Unit.UNIT_FLAG_IN_COMBAT) != 0;
        }
        boolean manaShort = companion.manaShortAtMs > 0 && nowMs - companion.manaShortAtMs <= MANA_SHORT_WINDOW_MS;
        // Only a hunter lives on its ammo; a warrior's or rogue's gun is not worth a warning.
        int ammo = snap == null || snap.clazz != Player.CLASS_HUNTER ? -1 : AutoShot.ammoCount(world, snap);
        return new Reading(manaPct, manaShort, healthPct, inCombat, ammo);
    }

    /** Which triggers fire now; updates the hysteresis / cooldown state. Pure, for tests. */
    static java.util.List<Trigger> decide(State st, CompanionCalloutConfig cfg, Reading r, long nowMs) {
        java.util.List<Trigger> out = new java.util.ArrayList<>(2);
        if (r.manaPct() >= 0) {
            boolean out0 = r.manaPct() == 0 || r.manaShort();
            // re-arm: mana back above the low threshold + margin (both mana warnings)
            if (r.manaPct() > cfg.manaLowPct() + cfg.manaMarginPct()) {
                arm(st, Trigger.MANA_LOW);
                arm(st, Trigger.MANA_OUT);
            }
            if (out0) {
                fire(st, cfg, Trigger.MANA_OUT, nowMs, out);
                st.disarmed[Trigger.MANA_LOW.ordinal()] = true; // no "almost out" after "out"
            } else if (r.manaPct() < cfg.manaLowPct()) {
                fire(st, cfg, Trigger.MANA_LOW, nowMs, out);
            }
        }
        if (r.healthPct() >= 0) {
            if (r.healthPct() > cfg.healthLowPct() + cfg.healthMarginPct()) {
                arm(st, Trigger.HEALTH_LOW);
            } else if (r.inCombat() && r.healthPct() < cfg.healthLowPct()) {
                fire(st, cfg, Trigger.HEALTH_LOW, nowMs, out);
            }
        }
        if (r.ammo() >= 0) {
            if (r.ammo() > cfg.ammoLow() + cfg.ammoMargin()) {
                arm(st, Trigger.AMMO_LOW);
                arm(st, Trigger.AMMO_OUT);
            } else if (r.ammo() > cfg.ammoMargin()) {
                arm(st, Trigger.AMMO_OUT);
            }
            if (r.ammo() == 0) {
                fire(st, cfg, Trigger.AMMO_OUT, nowMs, out);
                st.disarmed[Trigger.AMMO_LOW.ordinal()] = true;
            } else if (r.ammo() < cfg.ammoLow()) {
                fire(st, cfg, Trigger.AMMO_LOW, nowMs, out);
            }
        }
        return out;
    }

    private static void arm(State st, Trigger t) {
        st.disarmed[t.ordinal()] = false;
    }

    private static void fire(State st, CompanionCalloutConfig cfg, Trigger t, long nowMs, java.util.List<Trigger> out) {
        int i = t.ordinal();
        if (st.disarmed[i]) {
            return;
        }
        if (st.lastFiredMs[i] != 0 && nowMs - st.lastFiredMs[i] < cfg.cooldownMs()) {
            return;
        }
        st.disarmed[i] = true;
        st.lastFiredMs[i] = nowMs == 0 ? 1 : nowMs;
        out.add(t);
    }

    private static int pct(int value, int max) {
        if (max <= 0) {
            return -1;
        }
        return (int) Math.max(0, Math.min(100, (long) value * 100 / max));
    }
}
