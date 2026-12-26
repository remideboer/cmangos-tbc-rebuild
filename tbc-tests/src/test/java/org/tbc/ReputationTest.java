package org.tbc;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.combat.FactionTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.ReputationMgr;
import org.tbc.world.entity.ReputationRules;
import org.tbc.world.net.wow8606.Opcodes;

/** The reputation pane while playing: whom the player selects or kills. */
class ReputationTest extends NpcScriptFixture {
    private static final int BLOODSAIL = 87;
    private static final int BLOODSAIL_LIST = 0;
    private static final int BOOTY_BAY = 21;
    private static final int BLOODSAIL_TEMPLATE = 119;

    @BeforeEach
    void factions() {
        ReputationRules rules = world.factions.reputations;
        rules.put(faction(BLOODSAIL, BLOODSAIL_LIST, -6500, ReputationMgr.FLAG_AT_WAR));
        rules.put(faction(BOOTY_BAY, ReputationMgr.LIST_BOOTY_BAY, 500, 0));
        world.factions.add(new FactionTemplate(new FactionTemplate.Identity(BLOODSAIL_TEMPLATE, BLOODSAIL, 0),
                new FactionTemplate.GroupMasks(0, 0, FactionTemplate.GROUP_PLAYER), FactionTemplate.FactionLists.empty()));
        p.reputations.begin(rules, p.race, p.clazz, true);
        client.clear();
    }

    private static ReputationRules.Faction faction(int id, int list, int base, int flags) {
        return new ReputationRules.Faction(id, list, new int[4], new int[4], new int[] {base, 0, 0, 0},
                new int[] {flags, 0, 0, 0}, 0, 0, 0, 7);
    }

    private Creature pirate() {
        Creature pirate = npc(BLOODSAIL_TEMPLATE, 2);
        world.factions.reputations.kills.put(pirate.entry, new ReputationRules.Kill(
                new ReputationRules.Bounty(BOOTY_BAY, 5, 7, false),
                new ReputationRules.Bounty(BLOODSAIL, -25, 7, false), false));
        return pirate;
    }

    /** TP-SL34-700 */
    @Test
    void selectingAPirateShowsTheBuccaneersInThePane() {
        Creature pirate = pirate();
        client.handle(world, Opcodes.CMSG_SET_SELECTION, guid(pirate));
        assertEquals(BLOODSAIL_LIST, new WowBuffer(client.payload(Opcodes.SMSG_SET_FACTION_VISIBLE)).getU32());
        client.clear();
        client.handle(world, Opcodes.CMSG_SET_SELECTION, guid(pirate));
        assertFalse(client.saw(Opcodes.SMSG_SET_FACTION_VISIBLE));
    }

    /** TP-SL34-701 */
    @Test
    void killingAPirateTellsTheClientBothStandings() {
        Creature pirate = pirate();
        pirate.level = p.level;
        pirate.setHealth(1);
        hit(pirate);
        assertFalse(pirate.alive());
        assertEquals(505, p.reputationStanding(BOOTY_BAY));
        assertEquals(-6525, p.reputationStanding(BLOODSAIL));
        assertEquals(2, packets(Opcodes.SMSG_SET_FACTION_STANDING).size());
        assertEquals(2, packets(Opcodes.SMSG_SET_FACTION_VISIBLE).size());
        WowBuffer first = new WowBuffer(packets(Opcodes.SMSG_SET_FACTION_STANDING).getFirst());
        first.getFloat();
        assertEquals(1, first.getU32());
        assertEquals(ReputationMgr.LIST_BOOTY_BAY, first.getU32());
        assertEquals(5, first.getU32(), "what was earned; the client adds the 500 of birth");
        assertTrue(p.dirty);
    }

    private static byte[] guid(Creature c) {
        WowBuffer out = new WowBuffer(8);
        out.putU64(c.guid);
        return out.array();
    }
}
