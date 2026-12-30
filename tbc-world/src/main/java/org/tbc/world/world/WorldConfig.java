package org.tbc.world.world;

import org.tbc.common.Conf;

import java.util.concurrent.ThreadLocalRandom;

/**
 * World tunables from mangosd.conf (CMaNGOS World::LoadConfigSettings subset).
 * Say/yell range are the 2.4.3 constants (25 / 300 yd); {@code inboundOpcodeTrace} is the lab opcode log.
 * {@code outboundOpcodeTrace} logs every S2C opcode, size, and recipient.
 */
public record WorldConfig(String motd, int realmId, int instantLogout, int maxOverspeedPings, double sayRange,
                          double yellRange, int saveIntervalMs, boolean inboundOpcodeTrace,
                          boolean outboundOpcodeTrace, boolean crossFactionNeutral, boolean hunterBeastControlSpells,
                          boolean debugMcpEnable, int debugMcpPort) {
    private static final String DEFAULT_MOTD = "Welcome to the 8606 rebuild.";
    public static final int DEFAULT_DEBUG_MCP_PORT = 18765;
    /** CMaNGOS has 15 minutes. A save only writes what changed, so a crash need not cost more than a minute. */
    public static final int DEFAULT_SAVE_INTERVAL_MS = 60_000;

    /** Defaults used by {@link World#inMemory()} and when a key is absent from the conf. */
    public static WorldConfig inMemory() {
        return new WorldConfig(DEFAULT_MOTD, 1, 3, 2, 25, 300, DEFAULT_SAVE_INTERVAL_MS, false, false, true, true, false,
                DEFAULT_DEBUG_MCP_PORT);
    }

    public static WorldConfig fromConf(Conf conf) {
        return new WorldConfig(
                conf.get("Motd", DEFAULT_MOTD),
                conf.getInt("RealmID", 1),
                conf.getInt("InstantLogout", 3),
                conf.getInt("MaxOverspeedPings", 2),
                25,
                300,
                conf.getInt("PlayerSave.Interval", DEFAULT_SAVE_INTERVAL_MS),
                conf.getBool("LogInboundOpcodes", false),
                conf.getBool("LogOutboundPackets", false),
                conf.getBool("CrossFactionNeutral", true),
                conf.getBool("HunterBeastControlSpells", true),
                conf.getBool("DebugMcp.Enable", false),
                conf.getInt("DebugMcp.Port", DEFAULT_DEBUG_MCP_PORT));
    }

    public int jitteredFirstSaveMs() {
        return WorldTimers.jitteredFirstSaveMs(saveIntervalMs, ThreadLocalRandom.current().nextInt());
    }
}
