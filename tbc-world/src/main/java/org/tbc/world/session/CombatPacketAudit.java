package org.tbc.world.session;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.DbcFile;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Guard and lab trace for spell references in S2C combat / spell-log packets.
 * <ul>
 *   <li>Guard (always on once Spell.dbc is loaded): one WARN per (opcode, spellId) when a spell id
 *   that is not in the client's Spell.dbc goes to a client. The 8606 combat log cannot resolve such
 *   an id (CMaNGOS keeps spell_template server-side spells off the wire).</li>
 *   <li>Trace ({@code LogOutboundPackets = 1}): every such packet whose source or target is a
 *   HIGHGUID_PET unit (pet / companion body) with spell id, GUIDs and hex.</li>
 * </ul>
 * Layouts: client-re/notes/p5-combat-log.md, combat-death.md; spec combat-log.md / spell.md.
 *
 * <p>Changes when: the client gets another packet that names a spell or a pet.
 * <p>Works with: {@link OutboundPacketTrace} (shows it every packet that leaves), {@code WorldBootstrap} (loads
 * Spell.dbc into it), {@link DbcFile} (reads that file).
 */
public final class CombatPacketAudit {
    private static final Logger log = LoggerFactory.getLogger(CombatPacketAudit.class);
    private static final long HIGH_PET = 0xF140L;
    private static final int HEX_MAX = 96;

    private static volatile Set<Integer> clientSpells = Set.of();
    private static final Set<Long> warned = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger unknownSent = new AtomicInteger();
    private static final Set<Long> warnedPets = ConcurrentHashMap.newKeySet();
    private static final AtomicInteger petWithoutNumber = new AtomicInteger();

    /** Spell id and the source / target GUIDs a combat-log packet references (0 if absent). */
    public record Refs(int spellId, long source, long target) {
    }

    private CombatPacketAudit() {
    }

    /** Spell.dbc ids (field 0). Missing file → guard stays off (empty set). */
    public static int loadSpellDbc(Path spellDbc) {
        if (spellDbc == null || !Files.isRegularFile(spellDbc)) {
            log.warn("CombatPacketAudit: {} not found; client-spell guard off", spellDbc);
            return 0;
        }
        try {
            DbcFile f = DbcFile.load(spellDbc);
            Set<Integer> ids = new HashSet<>();
            for (int[] row : f.records) {
                ids.add(row[0]);
            }
            setClientSpells(ids);
            return ids.size();
        } catch (Exception e) {
            log.warn("CombatPacketAudit: {} unreadable: {}", spellDbc, e.getMessage());
            return 0;
        }
    }

    public static void setClientSpells(Set<Integer> ids) {
        clientSpells = ids == null ? Set.of() : Set.copyOf(ids);
        warned.clear();
        unknownSent.set(0);
        warnedPets.clear();
        petWithoutNumber.set(0);
    }

    /** Combat packets naming a HIGHGUID_PET unit whose GUID has pet number 0 (bits 24-47). */
    public static int petWithoutNumber() {
        return petWithoutNumber.get();
    }

    /** True when the guard is off or the id is in the client's Spell.dbc. */
    public static boolean isClientSpell(int spellId) {
        Set<Integer> ids = clientSpells;
        return ids.isEmpty() || ids.contains(spellId);
    }

    /** Packets with a client-unknown spell id since the last {@link #setClientSpells}. */
    public static int unknownSent() {
        return unknownSent.get();
    }

    /** Called for every S2C packet from {@link OutboundPacketTrace#take}. */
    static void onSend(Player recipient, int opcode, byte[] payload, boolean trace) {
        if (trace) {
            tracePetState(recipient, opcode, payload);
        }
        Refs r = refs(opcode, payload);
        if (r == null) {
            return;
        }
        String who = recipient == null ? "-" : recipient.name;
        checkPetNumber(r.source(), opcode, who);
        checkPetNumber(r.target(), opcode, who);
        if (r.spellId() != 0 && !isClientSpell(r.spellId())) {
            unknownSent.incrementAndGet();
            if (warned.add(((long) opcode << 32) | (r.spellId() & 0xFFFFFFFFL))) {
                log.warn("client-unknown spell {} in {} (0x{}) source={} target={} to={} hex={}",
                        r.spellId(), Opcodes.name(opcode), Integer.toHexString(opcode),
                        hex16(r.source()), hex16(r.target()), who, hex(payload));
            }
        }
        if (trace && (isPet(r.source()) || isPet(r.target()))) {
            log.info("CLEU-REF {} (0x{}) spell={} known={} source={} target={} to={} hex={}",
                    Opcodes.name(opcode), Integer.toHexString(opcode), r.spellId(), isClientSpell(r.spellId()),
                    hex16(r.source()), hex16(r.target()), who, hex(payload));
        }
    }

    /**
     * Lab: PET-REF lines for melee start/stop and object updates of a pet/companion, so a capture
     * shows its sheath (UNIT_FIELD_BYTES_2) and virtual ranged item next to the CLEU-REF shots.
     */
    private static void tracePetState(Player recipient, int opcode, byte[] payload) {
        String who = recipient == null ? "-" : recipient.name;
        try {
            if (opcode == Opcodes.SMSG_ATTACKSTART || opcode == Opcodes.SMSG_ATTACKSTOP) {
                int[] off = {0};
                long attacker = opcode == Opcodes.SMSG_ATTACKSTART ? u64(payload, off) : packed(payload, off);
                long victim = opcode == Opcodes.SMSG_ATTACKSTART ? u64(payload, off) : packed(payload, off);
                if (isPet(attacker) || isPet(victim)) {
                    log.info("PET-REF {} attacker={} victim={} to={}", Opcodes.name(opcode), hex16(attacker),
                            hex16(victim), who);
                }
                return;
            }
            if (opcode != Opcodes.SMSG_UPDATE_OBJECT && opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT) {
                return;
            }
            byte[] body = payload;
            if (opcode == Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT && payload.length > 4) {
                java.util.zip.Inflater inf = new java.util.zip.Inflater();
                inf.setInput(payload, 4, payload.length - 4);
                byte[] out = new byte[(payload[0] & 0xFF) | (payload[1] & 0xFF) << 8 | (payload[2] & 0xFF) << 16
                        | (payload[3] & 0xFF) << 24];
                inf.inflate(out);
                inf.end();
                body = out;
            }
            // Packed pet guid ends in 0x40 0xF1 (HIGHGUID_PET bytes 6-7).
            for (int i = 0; i + 1 < body.length; i++) {
                if ((body[i] & 0xFF) == 0x40 && (body[i + 1] & 0xFF) == 0xF1) {
                    log.info("PET-REF {} size={} to={} hex={}", Opcodes.name(opcode), body.length, who,
                            hexLong(body));
                    return;
                }
            }
        } catch (Exception e) {
            log.debug("PET-REF skipped {}: {}", Opcodes.name(opcode), e.getMessage());
        }
    }

    private static String hexLong(byte[] p) {
        StringBuilder sb = new StringBuilder();
        int n = Math.min(p.length, 1024);
        for (int i = 0; i < n; i++) {
            sb.append(String.format("%02X", p[i] & 0xFF));
        }
        return p.length > n ? sb.append("..").toString() : sb.toString();
    }

    /** Spell/GUID references of a combat-log packet, or null for other opcodes / short payloads. */
    public static Refs refs(int opcode, byte[] p) {
        if (p == null) {
            return null;
        }
        try {
            int[] off = {0};
            switch (opcode) {
                case Opcodes.SMSG_SPELL_START: {
                    packed(p, off);
                    long caster = packed(p, off);
                    return new Refs(u32(p, off), caster, 0);
                }
                case Opcodes.SMSG_SPELL_GO: {
                    packed(p, off);
                    long caster = packed(p, off);
                    int spell = u32(p, off);
                    off[0] += 2 + 4;
                    int hits = p[off[0]++] & 0xFF;
                    long target = hits > 0 ? u64(p, off) : 0;
                    return new Refs(spell, caster, target);
                }
                case Opcodes.SMSG_SPELLNONMELEEDAMAGELOG:
                case Opcodes.SMSG_PERIODICAURALOG:
                case Opcodes.SMSG_SPELLHEALLOG:
                case Opcodes.SMSG_SPELLENERGIZELOG: {
                    long target = packed(p, off);
                    long caster = packed(p, off);
                    return new Refs(u32(p, off), caster, target);
                }
                case Opcodes.SMSG_SPELLLOGMISS: {
                    int spell = u32(p, off);
                    long caster = u64(p, off);
                    off[0] += 1;
                    int count = u32(p, off);
                    long target = count > 0 ? u64(p, off) : 0;
                    return new Refs(spell, caster, target);
                }
                case Opcodes.SMSG_ATTACKERSTATEUPDATE: {
                    off[0] += 4;
                    long attacker = packed(p, off);
                    return new Refs(0, attacker, packed(p, off));
                }
                case Opcodes.SMSG_PARTYKILLLOG: {
                    long killer = u64(p, off);
                    return new Refs(0, killer, u64(p, off));
                }
                case Opcodes.SMSG_SPELLLOGEXECUTE:
                case Opcodes.SMSG_SPELL_FAILURE:
                case Opcodes.SMSG_SPELL_FAILED_OTHER: {
                    long caster = packed(p, off);
                    return new Refs(u32(p, off), caster, 0);
                }
                default:
                    return null;
            }
        } catch (ArrayIndexOutOfBoundsException e) {
            return null;
        }
    }

    /** ObjectGuid(HIGHGUID_PET, pet_number, counter): pet number 0 cannot be resolved by the client. */
    static boolean petGuidWithoutNumber(long guid) {
        return isPet(guid) && ((guid >>> 24) & 0xFFFFFFL) == 0;
    }

    private static void checkPetNumber(long guid, int opcode, String who) {
        if (!petGuidWithoutNumber(guid)) {
            return;
        }
        petWithoutNumber.incrementAndGet();
        if (warnedPets.add(guid)) {
            log.warn("pet GUID {} without pet number in {} (0x{}) to={}",
                    hex16(guid), Opcodes.name(opcode), Integer.toHexString(opcode), who);
        }
    }

    static boolean isPet(long guid) {
        return (guid >>> 48) == HIGH_PET;
    }

    private static long packed(byte[] p, int[] off) {
        int mask = p[off[0]++] & 0xFF;
        long guid = 0;
        for (int bit = 0; bit < 8; bit++) {
            if ((mask & (1 << bit)) != 0) {
                guid |= ((long) (p[off[0]++] & 0xFF)) << (8 * bit);
            }
        }
        return guid;
    }

    private static int u32(byte[] p, int[] off) {
        int o = off[0];
        off[0] += 4;
        return (p[o] & 0xFF) | (p[o + 1] & 0xFF) << 8 | (p[o + 2] & 0xFF) << 16 | (p[o + 3] & 0xFF) << 24;
    }

    private static long u64(byte[] p, int[] off) {
        long lo = u32(p, off) & 0xFFFFFFFFL;
        long hi = u32(p, off) & 0xFFFFFFFFL;
        return lo | (hi << 32);
    }

    private static String hex16(long guid) {
        return String.format("%016X", guid);
    }

    static String hex(byte[] p) {
        StringBuilder sb = new StringBuilder();
        int n = Math.min(p.length, HEX_MAX);
        for (int i = 0; i < n; i++) {
            sb.append(String.format("%02X", p[i] & 0xFF));
        }
        if (p.length > n) {
            sb.append("..");
        }
        return sb.toString();
    }
}
