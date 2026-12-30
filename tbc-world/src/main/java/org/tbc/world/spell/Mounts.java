package org.tbc.world.spell;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.MovementInfo;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine.SpellInfo;
import org.tbc.world.world.Broadcaster;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Where a player may ride or fly, what a rider cannot cast, and how the ride ends.
 *
 * <p>Changes when: it changes where or how somebody may ride.
 * <p>Works with: {@link SpellRules} (asks it at a cast), {@code CompanionRiding} (companions ride along),
 * {@link MovementInfo} (whether a rider swims), {@link AuraRemoval} (ends the ride).
 */
public final class Mounts {
    private static final Logger log = LoggerFactory.getLogger(Mounts.class);

    static final int SPELL_FAILED_AFFECTING_COMBAT = 0x00;
    static final int SPELL_FAILED_NOT_MOUNTED = 0x3C;
    static final int SPELL_FAILED_NOT_ON_TAXI = 0x3D;
    static final int SPELL_FAILED_NOT_SHAPESHIFT = 0x40;
    static final int SPELL_FAILED_NO_MOUNTS_ALLOWED = 0x4E;
    static final int SPELL_FAILED_ONLY_ABOVEWATER = 0x53;
    static final int SPELL_FAILED_REQUIRES_AREA = 0x60;

    /** Spell.dbc Attributes. */
    private static final int ATTR_ALLOW_WHILE_MOUNTED = 0x01000000;
    private static final int ATTR_NOT_IN_COMBAT = 0x10000000;
    private static final int ATTR_EX4_ONLY_FLYING_AREAS = 0x04000000;
    private static final int OUTLAND = 530;
    /**
     * Zones on the map of Outland that WorldMapArea.dbc counts to Azeroth: Eversong Woods, Ghostlands, Silvermoon,
     * Azuremyst Isle, Bloodmyst Isle, the Exodar and Quel'Danas.
     */
    private static final Set<Integer> AZEROTH_ON_530 = Set.of(3430, 3433, 3487, 3524, 3525, 3557, 4080);
    private static final int FORM_SHADOW = 28;
    private static final int FORM_STEALTH = 30;
    /** The forms that a rider may have. */
    private static final Set<Integer> RIDES_IN = Set.of(0, Unit.FORM_BATTLESTANCE, Unit.FORM_DEFENSIVESTANCE,
            Unit.FORM_BERSERKERSTANCE, FORM_SHADOW, FORM_STEALTH);

    private static final int REINDEER = 25858;
    private static final int REINDEER_FAST = 25859;
    private static final int REINDEER_FLYING = 44824;
    private static final int REINDEER_FLYING_280 = 44825;
    private static final int REINDEER_FLYING_310 = 44827;

    private final Set<Integer> onFootOnly = new HashSet<>();
    private final Set<Integer> flies = new HashSet<>();

    /** instance_template.mountAllowed 0. */
    public void putOnFootOnly(int map) {
        onFootOnly.add(map);
    }

    /** SPELL_ATTR_EX4_ONLY_FLYING_AREAS: flying mounts and Flight Form. */
    public void putFlies(int spell) {
        flies.add(spell);
    }

    /** Spell::CheckCast for a rider, in combat, and for the mount itself. True when the cast is refused. */
    boolean refuse(SpellEngine e, Player p, SpellInfo sp, int castCount, BiConsumer<Integer, byte[]> send) {
        int error = sp.id() == SpellEngine.LOGINEFFECT ? -1 : castError(e, p, sp);
        if (error < 0) {
            return false;
        }
        e.sendFail(send, sp.id(), error, castCount);
        return true;
    }

    /** -1: go ahead. "You are in combat" is number 0. */
    private int castError(SpellEngine e, Player p, SpellInfo sp) {
        int attributes = e.rules.traits.attributes(sp.id());
        if (p.mounted && (attributes & ATTR_ALLOW_WHILE_MOUNTED) == 0) {
            return p.taxiRide != null ? SPELL_FAILED_NOT_ON_TAXI : SPELL_FAILED_NOT_MOUNTED;
        }
        if (p.inCombat && (attributes & ATTR_NOT_IN_COMBAT) != 0) {
            return SPELL_FAILED_AFFECTING_COMBAT;
        }
        if (flies.contains(sp.id()) && !canFly(p) || !e.rules.scripts.worksHere(p, sp.id())) {
            return SPELL_FAILED_REQUIRES_AREA;
        }
        if (!carries(e, sp.id())) {
            return -1;
        }
        if (p.movement != null && (p.movement.moveFlags & MovementInfo.MOVEFLAG_SWIMMING) != 0) {
            return SPELL_FAILED_ONLY_ABOVEWATER;
        }
        if (onFootOnly.contains(p.mapId)) {
            return SPELL_FAILED_NO_MOUNTS_ALLOWED;
        }
        return ridesIn(p.shapeshiftForm()) ? -1 : SPELL_FAILED_NOT_SHAPESHIFT;
    }

    /** A bear or another animal does not sit on a horse; a stance, stealth and Shadowform do not matter. */
    public static boolean ridesIn(int form) {
        return RIDES_IN.contains(form);
    }

    /** SpellMgr::GetSpellAllowedInLocationError: the continent of Outland, or a game master. */
    private static boolean canFly(Player p) {
        return p.gmMode || p.mapId == OUTLAND && !AZEROTH_ON_530.contains(p.zoneId);
    }

    /** Spell::SelectMountByAreaAndSkill: {@code spells} for riding 75, 150, 225 and 300. 0 for who cannot ride. */
    int bySkill(SpellEngine e, Player p, int[] spells) {
        int skill = p.skillValue(CreateSecondaries.SKILL_RIDING);
        if (skill <= 0) {
            return 0;
        }
        dismount(e, p);
        int flying = spells[skill >= 300 ? 3 : 2];
        if (skill >= 225 && (!flies.contains(flying) || canFly(p))) {
            return flying;
        }
        return skill >= 150 ? spells[1] : spells[0];
    }

    /** The reindeer as fast as the mount that {@code p} sits on; 0 on foot. */
    int reindeer(SpellEngine e, Player p) {
        int running = 0;
        int flying = 0;
        for (Unit.Aura a : p.auras) {
            List<SpellInfo> extras = e.extraEffectsOf(a.spellId());
            for (int i = 0; carries(e, a.spellId()) && extras != null && i < extras.size(); i++) {
                SpellInfo x = extras.get(i);
                running = Math.max(running, x.aura() == AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED ? x.minDmg() : 1);
                flying = Math.max(flying, x.aura() == AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED ? x.minDmg() : 0);
            }
        }
        if (flying > 0) {
            return flying >= 310 ? REINDEER_FLYING_310 : flying >= 280 ? REINDEER_FLYING_280 : REINDEER_FLYING;
        }
        return running == 0 ? 0 : running >= 100 ? REINDEER_FAST : REINDEER;
    }

    private static boolean carries(SpellEngine e, int spell) {
        SpellInfo sp = e.info(spell);
        List<SpellInfo> extras = e.extraEffectsOf(spell);
        return sp != null && sp.aura() == AuraEngine.SPELL_AURA_MOUNTED
                || extras != null && extras.stream().anyMatch(x -> x.aura() == AuraEngine.SPELL_AURA_MOUNTED);
    }

    /** The player came to another map or zone: a dungeon has no room for a horse, and Azeroth no sky for a gryphon. */
    public void arrived(SpellEngine e, Player p) {
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (carries(e, a.spellId()) && onFootOnly.contains(p.mapId) || flies.contains(a.spellId()) && !canFly(p)) {
                AuraRemoval.drop(e, p, a.spellId(), sink(p));
            }
        }
    }

    /** Player::RemoveSpellsCausingAura(SPELL_AURA_MOUNTED) and Unit::Unmount. */
    public void dismount(SpellEngine e, Player p) {
        for (Unit.Aura a : List.copyOf(p.auras)) {
            if (carries(e, a.spellId())) {
                AuraRemoval.drop(e, p, a.spellId(), sink(p));
            }
        }
        if (p.mounted) {
            e.rules.sheets.touch(p);
            p.mount(0, false);
            left(e, p);
        }
    }

    /** Unit::Unmount of a rider: SMSG_DISMOUNT (packed guid) for everyone who sees it. */
    public void left(SpellEngine e, Unit rider) {
        GameMap map = e.rules.scripts.mapOf(rider);
        if (map != null) {
            WowBuffer b = new WowBuffer(9);
            b.putPackedGuid(rider.guid);
            Broadcaster.nearbyAndSelfSink(map, rider, GameMap.VISIBILITY).accept(Opcodes.SMSG_DISMOUNT, b.array());
        }
    }

    private static BiConsumer<Integer, byte[]> sink(Player p) {
        return p.session == null ? null : p.session::send;
    }

    void load(Connection c) {
        try (Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("SELECT map FROM instance_template WHERE mountAllowed = 0")) {
                while (rs.next()) {
                    putOnFootOnly(rs.getInt(1));
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT Id FROM spell_template WHERE AttributesEx4 & "
                    + ATTR_EX4_ONLY_FLYING_AREAS)) {
                while (rs.next()) {
                    putFlies(rs.getInt(1));
                }
            }
        } catch (Exception e) {
            log.warn("where players may ride not loaded: {}", e.getMessage());
        }
    }
}
