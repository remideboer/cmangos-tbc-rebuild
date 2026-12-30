package org.tbc.world;

import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.World;

import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Optional: hunters get their pet spells (tame, feed, dismiss, call, Beast Lore) without the quest for them. On by
 * default, and it can be switched while the world runs. Turning it off does not unlearn anything.
 *
 * <p>Changes when: this starter kit gets other spells, or is switched in another way.
 * <p>Works with: {@link Conf} ({@code HunterBeastControlSpells}, written by the launcher), {@code LoginBurst} (gives
 * the spells at login), {@link Companion} (gets them too).
 */
public final class HunterBeastControl {
    public static final int TAME_BEAST = 1515;
    public static final int FEED_PET = 6991;
    public static final int DISMISS_PET = 2641;
    public static final int BEAST_LORE = 1462;
    public static final int CALL_PET = 883;
    /** SkillLine.dbc Beast Mastery — hunter pet-control skill. */
    public static final int SKILL_BEAST_MASTERY = 50;
    public static final int[] SPELLS = {TAME_BEAST, FEED_PET, DISMISS_PET, BEAST_LORE, CALL_PET};

    private static volatile boolean enabled = true;
    private static volatile Path confFile;

    private HunterBeastControl() {
    }

    public static boolean enabled() {
        return enabled;
    }

    public static void setEnabled(boolean on) {
        enabled = on;
    }

    public static void reset() {
        enabled = true;
        confFile = null;
    }

    public static void watchConf(Path file) {
        confFile = file;
    }

    /** Reload the conf bool when the watched file changes, then grant online hunters if on. */
    public static void tickLive(World world) {
        reloadIfChanged();
        if (!enabled || world == null) {
            return;
        }
        for (var map : world.maps.all()) {
            for (Player player : map.players()) {
                WorldSession session = player.session;
                if (grantAndNotify(player, session) > 0) {
                    world.characters.save(player);
                }
                if (player.companions == null) {
                    continue;
                }
                for (Companion companion : player.companions) {
                    if (companion == null || companion.snapshot() == null) {
                        continue;
                    }
                    if (grantIfHunter(companion.snapshot()) > 0) {
                        world.characters.save(companion.snapshot());
                    }
                }
            }
        }
    }

    private static void reloadIfChanged() {
        Path file = confFile;
        if (file == null || !Files.exists(file)) {
            return;
        }
        try {
            setEnabled(Conf.load(file, "Mangosd_").getBool("HunterBeastControlSpells", true));
        } catch (Exception ignored) {
            // Keep the last in-memory value if the conf cannot be read.
        }
    }

    /** Add any missing beast-control spells. Returns how many were newly learned. */
    public static int grantIfHunter(Player player) {
        if (!enabled || player == null || player.clazz != Player.CLASS_HUNTER) {
            return 0;
        }
        int added = 0;
        for (int id : SPELLS) {
            if (!player.spells.contains(id)) {
                player.spells.add(id);
                added++;
            }
        }
        if (grantBeastMastery(player)) {
            added++;
        }
        return added;
    }

    /** Grant and tell a logged-in hunter which spells just appeared. */
    public static int grantAndNotify(Player player, WorldSession session) {
        if (!enabled || player == null || player.clazz != Player.CLASS_HUNTER) {
            return 0;
        }
        int added = 0;
        for (int id : SPELLS) {
            if (player.spells.contains(id)) {
                continue;
            }
            player.spells.add(id);
            added++;
            if (session != null) {
                WowBuffer out = new WowBuffer(4);
                out.putU32(id);
                session.send(Opcodes.SMSG_LEARNED_SPELL, out.array());
            }
        }
        if (grantBeastMastery(player)) {
            added++;
            sendBeastMastery(player, session);
        }
        return added;
    }

    /** CMaNGOS playercreateinfo_skills hunter Beast Mastery 50, value 1. */
    static boolean grantBeastMastery(Player player) {
        if (player == null || player.skills.skillValue(SKILL_BEAST_MASTERY) >= 1) {
            return false;
        }
        player.skills.learnSkill(SKILL_BEAST_MASTERY, 1, Math.max(1, player.level * 5), 0);
        return player.skills.skillValue(SKILL_BEAST_MASTERY) >= 1;
    }

    private static void sendBeastMastery(Player player, WorldSession session) {
        if (session == null || player == null) {
            return;
        }
        for (int slot = 0; slot < 127; slot++) {
            int base = org.tbc.world.net.wow8606.UpdateFields.PLAYER_SKILL_INFO_1_1 + slot * 3;
            if ((player.getInt(base) & 0xFFFF) != SKILL_BEAST_MASTERY) {
                continue;
            }
            var pkt = org.tbc.world.net.wow8606.UpdateBuilder.maybeCompress(
                    org.tbc.world.net.wow8606.UpdateBuilder.values(player, base, base + 1, base + 2));
            session.send(pkt.opcode(), pkt.payload());
            return;
        }
    }

    public static void grantCompanion(Companion companion) {
        if (companion == null) {
            return;
        }
        grantIfHunter(companion.snapshot());
    }
}
