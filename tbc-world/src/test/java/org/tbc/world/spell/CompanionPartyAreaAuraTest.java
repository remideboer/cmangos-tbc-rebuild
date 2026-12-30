package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.companion.Companion;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Pet;
import org.tbc.world.entity.Player;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.session.PacketSink;
import org.tbc.world.session.WorldSession;
import org.tbc.world.world.PartyAreaAuraService;

import java.util.ArrayList;
import java.util.List;
import java.util.zip.Inflater;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * CMaNGOS AreaAura::Update AREA_AURA_PARTY / FillRaidOrPartyTargets: a pet's party aura
 * hits its master and the master's other pets; same-subgroup party members and their pets
 * too. Strangers and non-party auras stay off the roster.
 * Devotion Aura 465 (APPLY_AREA_AURA_PARTY, 30 yd). Frost Armor 168 is a self aura.
 */
class CompanionPartyAreaAuraTest {
    @Test
    void updatePartyAreaAurasWhenCompanionCastsDevotionShouldBuffOwnerAndRoster() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Player ally = livingPlayer(2, 3f, 0f);
        Player otherSubgroup = livingPlayer(3, 4f, 0f);
        Player stranger = livingPlayer(4, 2f, 1f);
        Group group = new Group();
        group.members.add(owner);
        group.members.add(ally);
        group.members.add(otherSubgroup);
        group.subgroups.put(otherSubgroup.guid, 1);
        owner.group = group;
        ally.group = group;
        otherSubgroup.group = group;

        Creature caster = companionBody(owner, 0, 10, 1f, 0f);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f);
        Creature allyPet = companionBody(ally, 0, 12, 3f, 1f);
        Creature mob = livingCreature(50, 1f, 1f);

        GameMap map = new GameMap(0, 0);
        map.add(owner);
        map.add(ally);
        map.add(otherSubgroup);
        map.add(stranger);
        map.add(caster);
        map.add(mate);
        map.add(allyPet);
        map.add(mob);

        eng.apply(caster, caster, eng.catalog.info(SpellEngine.DEVOTION_AURA), 1_000L);
        PartyAreaAuraService.update(List.of(map), eng);

        assertTrue(caster.hasAura(SpellEngine.DEVOTION_AURA));
        assertPartyBuff(owner);
        assertPartyBuff(mate);
        assertPartyBuff(ally);
        assertPartyBuff(allyPet);
        assertNoPartyBuff(otherSubgroup);
        assertNoPartyBuff(stranger);
        assertNoPartyBuff(mob);

        mate.relocate(40f, 0f, 0f, 0f);
        PartyAreaAuraService.update(List.of(map), eng);
        assertNoPartyBuff(mate);
        assertPartyBuff(owner);
        assertPartyBuff(ally);
    }

    @Test
    void updatePartyAreaAurasWhenCompanionSelfAuraShouldNotSpreadToRoster() {
        SpellEngine eng = new SpellEngine();
        Player owner = livingPlayer(1, 0f, 0f);
        Creature caster = companionBody(owner, 0, 10, 1f, 0f);
        Creature mate = companionBody(owner, 1, 11, 2f, 0f);
        Creature mob = livingCreature(50, 1f, 1f);
        Player stranger = livingPlayer(4, 2f, 0f);

        GameMap map = new GameMap(0, 0);
        map.add(owner);
        map.add(stranger);
        map.add(caster);
        map.add(mate);
        map.add(mob);

        eng.apply(caster, caster, eng.catalog.info(SpellEngine.FROST_ARMOR), 1_000L);
        eng.apply(mob, mob, eng.catalog.info(SpellEngine.DEVOTION_AURA), 1_000L);
        PartyAreaAuraService.update(List.of(map), eng);

        assertTrue(caster.hasAura(SpellEngine.FROST_ARMOR));
        assertFalse(owner.hasAura(SpellEngine.FROST_ARMOR));
        assertFalse(mate.hasAura(SpellEngine.FROST_ARMOR));
        assertFalse(stranger.hasAura(SpellEngine.FROST_ARMOR));
        assertNoPartyBuff(owner);
        assertNoPartyBuff(mate);
        assertNoPartyBuff(stranger);
        assertTrue(mob.hasAura(SpellEngine.DEVOTION_AURA));
    }

    /**
     * TP-COMP-023 — a player's party aura copies onto their companions and same-subgroup
     * allies' companions (CMaNGOS GetPet). Other subgroup, strangers, and out-of-range pets stay clear.
     */
    @Test
    void updatePartyAreaAurasWhenPlayerDevotionShouldBuffOwnAndAllyCompanions() {
        SpellEngine eng = new SpellEngine();
        Player paladin = livingPlayer(1, 0f, 0f);
        Player ally = livingPlayer(2, 3f, 0f);
        Player otherSubgroup = livingPlayer(3, 4f, 0f);
        Player stranger = livingPlayer(4, 5f, 0f);
        Group group = new Group();
        group.members.add(paladin);
        group.members.add(ally);
        group.members.add(otherSubgroup);
        group.subgroups.put(otherSubgroup.guid, 1);
        paladin.group = group;
        ally.group = group;
        otherSubgroup.group = group;

        Creature ownPet = companionBody(paladin, 0, 10, 1f, 0f);
        Creature allyPet = companionBody(ally, 0, 12, 3f, 1f);
        Creature otherPet = companionBody(otherSubgroup, 0, 13, 4f, 1f);

        GameMap map = new GameMap(0, 0);
        map.add(paladin);
        map.add(ally);
        map.add(otherSubgroup);
        map.add(stranger);
        map.add(ownPet);
        map.add(allyPet);
        map.add(otherPet);

        eng.apply(paladin, paladin, eng.catalog.info(SpellEngine.DEVOTION_AURA), 1_000L);
        PartyAreaAuraService.update(List.of(map), eng);

        assertPartyBuff(ally);
        assertPartyBuff(ownPet);
        assertPartyBuff(allyPet);
        assertNoPartyBuff(otherSubgroup);
        assertNoPartyBuff(otherPet);
        assertNoPartyBuff(stranger);

        ownPet.relocate(40f, 0f, 0f, 0f);
        PartyAreaAuraService.update(List.of(map), eng);
        assertNoPartyBuff(ownPet);
        assertPartyBuff(ally);
        assertPartyBuff(allyPet);

        AuraRemoval.unapply(eng, paladin, SpellEngine.DEVOTION_AURA);
        paladin.auras.clear();
        PartyAreaAuraService.update(List.of(map), eng);
        assertNoPartyBuff(ally);
        assertNoPartyBuff(allyPet);
    }

    /** TP-COMP-023 — ungrouped caster still buffs their own pet inside the aura radius. */
    @Test
    void updatePartyAreaAurasWhenUngroupedPlayerDevotionShouldBuffOwnCompanion() {
        SpellEngine eng = new SpellEngine();
        Player paladin = livingPlayer(1, 0f, 0f);
        Creature near = companionBody(paladin, 0, 10, 1f, 0f);
        Creature far = companionBody(paladin, 1, 11, 40f, 0f);
        GameMap map = new GameMap(0, 0);
        map.add(paladin);
        map.add(near);
        map.add(far);

        eng.apply(paladin, paladin, eng.catalog.info(SpellEngine.DEVOTION_AURA), 1_000L);
        PartyAreaAuraService.update(List.of(map), eng);

        assertPartyBuff(near);
        assertNoPartyBuff(far);
    }

    /**
     * TP-COMP-023 — the owner sees the companion's aura slot and resistance, then the clear
     * when the pet leaves range. Creatures have no SMSG_UPDATE_AURA_DURATION.
     */
    @Test
    void updatePartyAreaAurasWhenPlayerDevotionShouldShowOnCompanion() {
        SpellEngine eng = new SpellEngine();
        Player paladin = livingPlayer(1, 0f, 0f);
        Capture sink = new Capture();
        paladin.session = new WorldSession(sink, 1);
        Creature ownPet = companionBody(paladin, 0, 10, 1f, 0f);
        GameMap map = new GameMap(0, 0);
        map.add(paladin);
        map.add(ownPet);

        eng.apply(paladin, paladin, eng.catalog.info(SpellEngine.DEVOTION_AURA), 1_000L);
        sink.clear();
        PartyAreaAuraService.update(List.of(map), eng);

        assertTrue(updateFor(sink, ownPet.guid, SpellEngine.DEVOTION_AURA),
                "apply update missing aura " + SpellEngine.DEVOTION_AURA);
        assertTrue(updateFor(sink, ownPet.guid, 55), "apply update missing resistance 55");
        assertTrue(extraAura(sink, Opcodes.SMSG_SET_EXTRA_AURA_INFO, SpellEngine.DEVOTION_AURA));
        assertFalse(sink.ops.contains(Opcodes.SMSG_UPDATE_AURA_DURATION));

        ownPet.relocate(40f, 0f, 0f, 0f);
        sink.clear();
        PartyAreaAuraService.update(List.of(map), eng);

        assertTrue(updateFor(sink, ownPet.guid), "drop update missing companion");
        assertTrue(extraAura(sink, Opcodes.SMSG_CLEAR_EXTRA_AURA_INFO, SpellEngine.DEVOTION_AURA));
        assertNoPartyBuff(ownPet);
    }

    private static boolean updateFor(Capture sink, long guid, int... values) {
        byte[] packed = packedGuid(guid);
        for (int i = 0; i < sink.ops.size(); i++) {
            byte[] raw = updatePayload(sink.ops.get(i), sink.payloads.get(i));
            if (raw == null || indexOf(raw, packed) < 0) {
                continue;
            }
            boolean all = true;
            for (int value : values) {
                if (!containsLe32(raw, value)) {
                    all = false;
                    break;
                }
            }
            if (all) {
                return true;
            }
        }
        return false;
    }

    private static boolean extraAura(Capture sink, int opcode, int spellId) {
        for (int i = 0; i < sink.ops.size(); i++) {
            if (sink.ops.get(i) == opcode && containsLe32(sink.payloads.get(i), spellId)) {
                return true;
            }
        }
        return false;
    }

    private static byte[] updatePayload(int opcode, byte[] payload) {
        if (opcode == Opcodes.SMSG_UPDATE_OBJECT) {
            return payload;
        }
        if (opcode != Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT || payload == null || payload.length < 4) {
            return null;
        }
        int size = (payload[0] & 0xFF) | ((payload[1] & 0xFF) << 8)
                | ((payload[2] & 0xFF) << 16) | ((payload[3] & 0xFF) << 24);
        if (size <= 0 || size > 1_000_000) {
            return null;
        }
        try {
            Inflater inflater = new Inflater();
            inflater.setInput(payload, 4, payload.length - 4);
            byte[] out = new byte[size];
            inflater.inflate(out);
            inflater.end();
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static byte[] packedGuid(long guid) {
        int mask = 0;
        int n = 0;
        byte[] bytes = new byte[8];
        for (int i = 0; i < 8; i++) {
            int b = (int) ((guid >>> (8 * i)) & 0xFF);
            if (b != 0) {
                mask |= 1 << i;
                bytes[n++] = (byte) b;
            }
        }
        byte[] packed = new byte[n + 1];
        packed[0] = (byte) mask;
        System.arraycopy(bytes, 0, packed, 1, n);
        return packed;
    }

    private static boolean containsLe32(byte[] data, int value) {
        if (data == null) {
            return false;
        }
        for (int i = 0; i + 3 < data.length; i++) {
            int v = (data[i] & 0xFF)
                    | ((data[i + 1] & 0xFF) << 8)
                    | ((data[i + 2] & 0xFF) << 16)
                    | ((data[i + 3] & 0xFF) << 24);
            if (v == value) {
                return true;
            }
        }
        return false;
    }

    private static int indexOf(byte[] data, byte[] needle) {
        if (data == null || needle.length == 0 || data.length < needle.length) {
            return -1;
        }
        for (int i = 0; i <= data.length - needle.length; i++) {
            boolean match = true;
            for (int j = 0; j < needle.length; j++) {
                if (data[i + j] != needle[j]) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return i;
            }
        }
        return -1;
    }

    private static final class Capture implements PacketSink {
        final List<Integer> ops = new ArrayList<>();
        final List<byte[]> payloads = new ArrayList<>();

        void clear() {
            ops.clear();
            payloads.clear();
        }

        @Override
        public void send(int opcode, byte[] payload) {
            ops.add(opcode);
            payloads.add(payload);
        }

        @Override
        public void close() {
        }
    }

    private static void assertPartyBuff(org.tbc.world.entity.Unit unit) {
        assertTrue(unit.hasAura(SpellEngine.DEVOTION_AURA));
        assertEquals(55, unit.getInt(UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE));
    }

    private static void assertNoPartyBuff(org.tbc.world.entity.Unit unit) {
        assertFalse(unit.hasAura(SpellEngine.DEVOTION_AURA));
        assertEquals(0, unit.getInt(UpdateFields.UNIT_FIELD_RESISTANCEBUFFMODSPOSITIVE));
    }

    private static Player livingPlayer(long guid, float x, float y) {
        Player p = new Player();
        p.guid = guid;
        p.mapId = 0;
        p.relocate(x, y, 0f, 0f);
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        return p;
    }

    private static Creature livingCreature(long guid, float x, float y) {
        Creature c = new Creature();
        c.guid = guid;
        c.mapId = 0;
        c.relocate(x, y, 0f, 0f);
        c.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        c.setHealth(100);
        return c;
    }

    /** Owner slot body. Summoned-by the owner, same as CompanionService.spawnWorldBody. */
    private static Creature companionBody(Player owner, int slot, long guid, float x, float y) {
        Creature body = livingCreature(guid, x, y);
        body.pet = true;
        body.playerControlledPet = true;
        body.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, owner.guid);
        Pet pet = new Pet();
        pet.guid = guid;
        Player snap = new Player();
        snap.guid = guid + 1_000;
        Companion companion = new Companion(snap.guid, snap, pet);
        companion.setWorldBody(body);
        owner.companions[slot] = companion;
        if (slot == 0) {
            owner.companion = companion;
        }
        return body;
    }
}
