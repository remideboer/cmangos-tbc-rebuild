package org.tbc.world.gm;

import org.tbc.world.entity.Item;
import org.tbc.world.entity.Player;
import org.tbc.world.world.Teleports;
import org.tbc.world.world.World;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;

/**
 * The commands that somebody types in the chat with a dot or an exclamation mark: finds the command, checks whether
 * this account may use it, and carries it out. The table {@code command} can change the texts and the rights.
 *
 * <p>Changes when: a command is added or changes. A command of some size gets a class of its own, as
 * {@link ThreatCommand}.
 * <p>Works with: {@code ChatHandler} (hands over the line), {@link GmMode} and {@link ThreatCommand} (larger
 * commands).
 */
public final class GmCommands {
    public static final int SEC_PLAYER = 0;
    public static final int SEC_MODERATOR = 1;
    public static final int SEC_GAMEMASTER = 2;
    public static final int SEC_ADMINISTRATOR = 3;
    public static final int SEC_CONSOLE = 4;

    public record Leaf(String name, int security, boolean console) {}

    private final Map<String, Leaf> table = new TreeMap<>();
    private final Map<String, Integer> sqlOverlay = new HashMap<>();
    private final boolean lowerSecurity;

    public GmCommands(boolean lowerSecurity) {
        this.lowerSecurity = lowerSecurity;
        add("help", SEC_PLAYER, true);
        add("commands", SEC_PLAYER, true);
        add("dismount", SEC_PLAYER, false);
        add("die", SEC_ADMINISTRATOR, false);
        add("revive", SEC_GAMEMASTER, false);
        add("appear", SEC_MODERATOR, false);
        add("additem", SEC_ADMINISTRATOR, false);
        add("gm", SEC_MODERATOR, false);
        add("modify hp", SEC_GAMEMASTER, false);
        add("tele", SEC_MODERATOR, false);
        add("namego", SEC_MODERATOR, false);
        add("goname", SEC_MODERATOR, false);
        add("lookup", SEC_MODERATOR, true);
        add("companion", SEC_PLAYER, false);
        add("companion summon", SEC_PLAYER, false);
        add("companion dismiss", SEC_PLAYER, false);
        add("companion trade", SEC_PLAYER, false);
        add("companion role", SEC_PLAYER, false);
        add("companion raid", SEC_PLAYER, false);
        add("server info", SEC_PLAYER, true);
        add("threat", SEC_PLAYER, false);
        add("wchange", SEC_ADMINISTRATOR, false);
        // Not .event: the command table of the database gives that to game masters only. The manager itself limits this
        // to the test accounts and administrators.
        add("holiday", SEC_PLAYER, false);
        // The service itself limits relieve to the test accounts and administrators.
        add("guardpost", SEC_PLAYER, false);
        add("guardpost relieve", SEC_PLAYER, false);
        // The service itself limits recover and reset to the test accounts and administrators.
        add("habitat", SEC_PLAYER, false);
        add("habitat recover", SEC_PLAYER, false);
        add("habitat reset", SEC_PLAYER, false);
        // The service itself limits this to the test account and administrators.
        add("tester refresh", SEC_PLAYER, false);
        add("tester talk", SEC_PLAYER, false);
        add("reload scripts", SEC_PLAYER, false);
    }

    private void add(String name, int sec, boolean console) {
        table.put(name.toLowerCase(Locale.ROOT), new Leaf(name, sec, console));
    }

    public void overlay(String name, int security) {
        sqlOverlay.put(name.toLowerCase(Locale.ROOT), security);
    }

    public int security(String name) {
        String k = name.toLowerCase(Locale.ROOT);
        // Player-facing companion must stay SEC_PLAYER even if mangos `command` SQL overlays a name.
        if (isCompanionCommand(k)) {
            Leaf builtIn = table.get(k);
            if (builtIn == null) {
                builtIn = table.get("companion");
            }
            return builtIn != null ? builtIn.security : SEC_PLAYER;
        }
        if (sqlOverlay.containsKey(k)) {
            return sqlOverlay.get(k);
        }
        Leaf l = table.get(k);
        return l == null ? Integer.MAX_VALUE : l.security;
    }

    private static boolean isCompanionCommand(String k) {
        return "companion".equals(k) || k.startsWith("companion ");
    }

    public boolean allowed(Player p, String name) {
        return p.gmLevel >= security(name);
    }

    public String handle(World world, Player p, String line) {
        String raw = line.startsWith(".") || line.startsWith("!") ? line.substring(1) : line;
        String[] parts = raw.trim().split("\\s+");
        if (parts.length == 0 || parts[0].isEmpty()) {
            return "";
        }
        String cmd = parts[0].toLowerCase(Locale.ROOT);
        if (parts.length > 1 && table.containsKey(cmd + " " + parts[1].toLowerCase(Locale.ROOT))) {
            cmd = cmd + " " + parts[1].toLowerCase(Locale.ROOT);
        } else if ("companion".equals(cmd) && parts.length > 1) {
            // .companion Name → summon shorthand
            cmd = "companion summon";
            String[] expanded = new String[parts.length + 1];
            expanded[0] = "companion";
            expanded[1] = "summon";
            System.arraycopy(parts, 1, expanded, 2, parts.length - 1);
            parts = expanded;
        }
        if (!allowed(p, cmd)) {
            return "You do not have access to that command.";
        }
        return switch (cmd) {
            case "help", "commands" ->
                    "Available: .help .dismount .die .revive .appear .additem .tele .gm .companion .threat .habitat .guardpost .wchange .holiday .server info";
            case "companion", "companion summon", "companion dismiss", "companion trade",
                 "companion role", "companion raid" ->
                    world.companions.handleCommand(world, p, parts);
            case "dismount" -> {
                world.spells.rules.mounts.dismount(world.spells, p);
                yield "Dismounted.";
            }
            case "die" -> {
                p.setHealth(0);
                yield "You die.";
            }
            case "revive" -> {
                p.setHealth(p.maxHealth() == 0 ? 50 : p.maxHealth());
                p.setGhost(false);
                yield "Revived.";
            }
            case "appear" -> {
                if (parts.length < 2) {
                    yield "Usage: .appear Name";
                }
                Player t = world.maps.playerByName(parts[1]);
                if (t == null) {
                    yield "Player not found.";
                }
                if (lowerSecurity && t.gmLevel >= p.gmLevel) {
                    yield "You cannot appear to a player of equal or higher security.";
                }
                Teleports.teleport(world, p, t.mapId, t.x, t.y, t.z, t.o);
                yield "Appearing.";
            }
            case "additem" -> {
                if (parts.length < 2) {
                    yield "Usage: .additem id";
                }
                int id = Integer.parseInt(parts[1]);
                Item it = new Item(world.nextItemGuid(), id);
                it.randomProperty = org.tbc.world.content.RandomProperties.roll(world.objectMgr.item(id));
                org.tbc.world.content.ItemStore.fill(it, world.objectMgr.item(id));
                it.count = parts.length > 2 ? Integer.parseInt(parts[2]) : 1;
                p.items.put((int) it.guid, it);
                p.dirty = true;
                yield "Item added.";
            }
            case "tester refresh" -> world.testers.handleCommand(world, p);
            case "tester talk" -> world.testers.talk(world, p);
            case "reload scripts" -> world.scripts.host.handleCommand(world, p);
            case "guardpost" -> world.guardPosts.handleCommand(world, p, false);
            case "guardpost relieve" -> world.guardPosts.handleCommand(world, p, true);
            case "habitat" -> world.habitats.handleCommand(world, p, null);
            case "habitat recover", "habitat reset" -> world.habitats.handleCommand(world, p, cmd.substring(8));
            case "threat" -> ThreatCommand.handle(world, p);
            case "wchange" -> org.tbc.world.session.WeatherHandler.command(world, p, parts);
            case "holiday" -> world.events.command(world, p, parts);
            case "server info" -> org.tbc.world.BuildInfo.current().line();
            case "gm" -> GmMode.handle(world, p, parts);
            case "tele" -> {
                if (parts.length < 4) {
                    yield "Usage: .tele x y z [map]";
                }
                float x = Float.parseFloat(parts[1]);
                float y = Float.parseFloat(parts[2]);
                float z = Float.parseFloat(parts[3]);
                int mapId = parts.length >= 5 ? Integer.parseInt(parts[4]) : p.mapId;
                Teleports.teleport(world, p, mapId, x, y, z, p.o);
                yield "Teleported.";
            }
            default -> "Unknown command.";
        };
    }
}
