package org.tbc.world.companion;

/**
 * Conf keys {@code Companion.Callouts.*} (mangosd.conf.dist; the conf the world starts with wins). Percentages are of
 * the maximum; margins are added to the threshold before a warning can fire again (hysteresis).
 */
public record CompanionCalloutConfig(boolean enabled, int manaLowPct, int manaMarginPct, int healthLowPct,
                                     int healthMarginPct, int ammoLow, int ammoMargin, int cooldownMs,
                                     int checkIntervalMs) {
    private static volatile CompanionCalloutConfig instance = defaults();

    public static CompanionCalloutConfig defaults() {
        return new CompanionCalloutConfig(true, 20, 10, 30, 10, 100, 50, 30_000, 1_000);
    }

    public static CompanionCalloutConfig get() {
        return instance;
    }

    public static void set(CompanionCalloutConfig c) {
        instance = c == null ? defaults() : c;
    }

    public static void reset() {
        instance = defaults();
    }

    public static CompanionCalloutConfig fromConf(org.tbc.common.Conf conf) {
        CompanionCalloutConfig d = defaults();
        if (conf == null) {
            return d;
        }
        return new CompanionCalloutConfig(
                conf.getBool("Companion.Callouts.Enable", d.enabled()),
                conf.getInt("Companion.Callouts.ManaLowPct", d.manaLowPct()),
                conf.getInt("Companion.Callouts.ManaMarginPct", d.manaMarginPct()),
                conf.getInt("Companion.Callouts.HealthLowPct", d.healthLowPct()),
                conf.getInt("Companion.Callouts.HealthMarginPct", d.healthMarginPct()),
                conf.getInt("Companion.Callouts.AmmoLow", d.ammoLow()),
                conf.getInt("Companion.Callouts.AmmoMargin", d.ammoMargin()),
                conf.getInt("Companion.Callouts.CooldownMs", d.cooldownMs()),
                conf.getInt("Companion.Callouts.CheckIntervalMs", d.checkIntervalMs()));
    }
}
