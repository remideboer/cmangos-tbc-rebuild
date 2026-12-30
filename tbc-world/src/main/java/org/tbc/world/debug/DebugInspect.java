package org.tbc.world.debug;

import org.tbc.world.HunterBeastControl;
import org.tbc.world.combat.MeleeTable;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.world.PetCombat;
import org.tbc.world.world.World;

import java.util.List;
import java.util.Locale;

/**
 * What the debug tools can tell about the running world: who is online, the state of a player with its companions and
 * pet, the last packets. It only reads.
 *
 * <p>Changes when: a tool has to show something else.
 * <p>Works with: {@link DebugMcpRpc} (the tools that ask), {@link DebugPacketRing} (the packets), {@link DebugJson}
 * (writes the answer).
 */
public final class DebugInspect {
    private static final float FLOOR_YARDS = 8f;

    private DebugInspect() {
    }

    public static String worldStatus(World world) {
        int online = world == null ? 0 : world.maps.playersOnline().size();
        boolean enable = DebugMcpHost.listening() || (world != null && world.config.debugMcpEnable());
        int port = world == null ? WorldConfigPort.DEFAULT : world.config.debugMcpPort();
        boolean hunter = world != null && world.config.hunterBeastControlSpells();
        boolean cross = world != null && world.config.crossFactionNeutral();
        return "{\"online\":" + online
                + ",\"debugMcpEnable\":" + enable
                + ",\"debugMcpPort\":" + port
                + ",\"hunterBeastControlSpells\":" + hunter
                + ",\"crossFactionNeutral\":" + cross
                + "}";
    }

    public static String listOnline(World world) {
        StringBuilder b = new StringBuilder();
        b.append("{\"players\":[");
        boolean first = true;
        if (world != null) {
            for (Player p : world.maps.playersOnline()) {
                if (!first) {
                    b.append(',');
                }
                first = false;
                b.append("{\"name\":").append(DebugJson.quote(p.name))
                        .append(",\"guid\":").append(p.guid)
                        .append(",\"clazz\":").append(p.clazz)
                        .append(",\"level\":").append(p.level)
                        .append(",\"map\":").append(p.mapId)
                        .append('}');
            }
        }
        b.append("]}");
        return b.toString();
    }

    public static String inspectPlayer(World world, String name) {
        Player p = find(world, name);
        if (p == null) {
            return "{\"error\":\"not online\"}";
        }
        StringBuilder spells = new StringBuilder();
        spells.append('[');
        for (int i = 0; i < p.spells.size(); i++) {
            if (i > 0) {
                spells.append(',');
            }
            spells.append(p.spells.get(i));
        }
        spells.append(']');
        Pet pet = p.pet;
        String petJson = pet == null ? "null" : ("{\"guid\":" + pet.guid
                + ",\"entry\":" + pet.entry
                + ",\"name\":" + DebugJson.quote(pet.name)
                + ",\"level\":" + pet.level
                + ",\"summoned\":" + pet.summoned
                + ",\"petType\":" + pet.petType
                + petPlace(PetCombat.body(world, p, pet))
                + "}");
        return "{\"name\":" + DebugJson.quote(p.name)
                + ",\"now\":" + world.nowMs()
                + ",\"guid\":" + p.guid
                + ",\"clazz\":" + p.clazz
                + ",\"level\":" + p.level
                + ",\"map\":" + p.mapId
                + ",\"x\":" + p.x
                + ",\"y\":" + p.y
                + ",\"z\":" + p.z
                + ",\"o\":" + p.o
                + ",\"runSpeed\":" + p.runSpeed()
                + ",\"mount\":" + p.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID)
                + ",\"skillBeastMastery\":" + p.skills.skillValue(HunterBeastControl.SKILL_BEAST_MASTERY)
                + ",\"hitBonus\":" + p.weaponHitChance(Unit.BASE_ATTACK)
                + ",\"missOnVictim\":" + missOnVictim(world, p)
                + ",\"spells\":" + spells
                + ",\"summon\":" + p.getGuid(UpdateFields.UNIT_FIELD_SUMMON)
                + ",\"controllingPet\":" + p.isControllingPet()
                + ",\"pet\":" + petJson
                + ",\"attackers\":" + attackersJson(world, p)
                + ",\"companions\":" + companionsJson(world, p)
                + "}";
    }

    private static String petPlace(Creature body) {
        return body == null ? "" : ",\"x\":" + body.x + ",\"y\":" + body.y;
    }

    /** The chance, from 0 to 1, that the main hand misses the target of {@code p}; null without a target. */
    private static Double missOnVictim(World world, Player p) {
        Unit victim = world.maps.unitByGuid(world.mapOf(p), p.victim);
        return victim == null ? null : MeleeTable.missChance(p, victim, false);
    }

    /** Every creature that is after {@code p}: where it is, and how many yards above the floor; null where no floor is known. */
    private static String attackersJson(World world, Player p) {
        return world.mapOf(p).creatures.values().stream().filter(c -> c.alive() && c.victim == p.guid).map(c -> {
            float floor = world.surfaces().floorInRange(c.mapId, c.x, c.y, c.z, FLOOR_YARDS);
            return "{\"guid\":\"" + Long.toHexString(c.guid) + "\",\"name\":" + DebugJson.quote(c.name)
                    + ",\"x\":" + c.x + ",\"y\":" + c.y + ",\"z\":" + c.z
                    + ",\"off\":" + (Float.isNaN(floor) ? "null" : String.valueOf(c.z - floor)) + "}";
        }).collect(java.util.stream.Collectors.joining(",", "[", "]"));
    }

    /** Active companions: identity, ammo and follow state (lab: stuck / callout checks). */
    static String companionsJson(World world, Player owner) {
        StringBuilder out = new StringBuilder("[");
        if (owner.companions != null) {
            for (org.tbc.world.companion.Companion c : owner.companions) {
                Player snap = c == null ? null : c.snapshot();
                if (snap == null) {
                    continue;
                }
                org.tbc.world.entity.Creature body = c.worldBody();
                if (out.length() > 1) {
                    out.append(',');
                }
                out.append("{\"name\":").append(DebugJson.quote(snap.name))
                        .append(",\"guid\":").append(snap.guid)
                        .append(",\"clazz\":").append(snap.clazz)
                        .append(",\"level\":").append(snap.level)
                        .append(",\"ammoId\":").append(snap.getInt(UpdateFields.PLAYER_AMMO_ID))
                        .append(",\"ammo\":").append(org.tbc.world.combat.AutoShot.ammoCount(world, snap))
                        .append(",\"items\":").append(snap.items.size())
                        .append(",\"followBlocked\":").append(c.followBlocked);
                if (body != null) {
                    out.append(",\"bodyGuid\":").append(body.guid)
                            .append(",\"x\":").append(body.x)
                            .append(",\"y\":").append(body.y)
                            .append(",\"z\":").append(body.z)
                            .append(",\"health\":").append(body.health())
                            .append(",\"mana\":").append(body.power())
                            .append(",\"mount\":").append(body.getInt(UpdateFields.UNIT_FIELD_MOUNTDISPLAYID))
                            .append(",\"inCombat\":").append(body.inCombat);
                }
                out.append('}');
            }
        }
        return out.append(']').toString();
    }

    public static String recentPackets(World world, String name, int limit) {
        if (name != null && !name.isEmpty() && find(world, name) == null
                && DebugPacketRing.recent(name, 1).isEmpty()) {
            return "{\"error\":\"not online\"}";
        }
        List<DebugPacketRing.Row> rows = DebugPacketRing.recent(name, limit <= 0 ? 20 : limit);
        StringBuilder b = new StringBuilder();
        b.append("{\"packets\":[");
        for (int i = 0; i < rows.size(); i++) {
            DebugPacketRing.Row r = rows.get(i);
            if (i > 0) {
                b.append(',');
            }
            b.append("{\"who\":").append(DebugJson.quote(r.who()))
                    .append(",\"dir\":").append(DebugJson.quote(r.dir()))
                    .append(",\"opcode\":").append(r.opcode())
                    .append(",\"name\":").append(DebugJson.quote(r.name()))
                    .append(",\"len\":").append(r.payloadLen())
                    .append('}');
        }
        b.append("]}");
        return b.toString();
    }

    static Player find(World world, String name) {
        if (world == null || name == null || name.isEmpty()) {
            return null;
        }
        String want = name.toLowerCase(Locale.ROOT);
        for (Player p : world.maps.playersOnline()) {
            if (p.name != null && p.name.toLowerCase(Locale.ROOT).equals(want)) {
                return p;
            }
        }
        return null;
    }

    /** Avoid importing WorldConfig in a default-port fallback used by tests with a live World. */
    private static final class WorldConfigPort {
        static final int DEFAULT = org.tbc.world.world.WorldConfig.DEFAULT_DEBUG_MCP_PORT;
    }
}
