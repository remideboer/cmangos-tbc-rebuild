package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreatureAddon;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.gm.GmMode;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellGrowth;
import org.tbc.world.spell.SpellEngine;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Creatures that sneak: the client gets to see them from close by and in front only. */
class NpcStealthTest extends NpcScriptFixture {
    private static final int STALKER = 60_400;
    private static final int SNEAK = 42_001;
    private static final int FRIENDLY = 35;
    /** AuraInterruptFlags of Sneak: a hostile spell, damage, looting, an attack. */
    private static final int SNEAK_ENDS = 0x1803;
    private static final int UNTIL_CANCELLED = -1;

    @BeforeEach
    void sneak() {
        p.level = 10;
        spell(SNEAK, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_MOD_STEALTH, 25);
        world.spells.rules.noteDuration(SNEAK, UNTIL_CANCELLED);
        world.spells.rules.endings.putFlags(world.spells, SNEAK, SNEAK_ENDS);
        world.spells.rules.breaks.putAlways(SNEAK);
        world.spells.rules.growth.put(SNEAK, new SpellGrowth.Row(1, 1, 0, false, 0f, 0f, 0f));
    }

    private Creature stalker(int faction, float away) {
        world.objectMgr.creatures.put(STALKER, new CreatureTemplate(STALKER, "Stalker", 1, faction, HEALTH, 10, 0,
                "", "", 0));
        world.objectMgr.models.addons.byEntry.put(STALKER, new CreatureAddon(0, 0, 1, 0, List.of(SNEAK)));
        return place(STALKER, away);
    }

    private boolean inView(Creature c) {
        return client.session().hasSeen(c.guid);
    }

    private void stand(float x, float o) {
        client.heartbeat(world, x, p.y, p.z, o);
    }

    /** TP-SL34-293: level 10 against 25 points: 30 + 9 x 5 - 25 = 50 points, or 15 yards. */
    @Test
    void aSneakingCreatureShowsFromCloseByOnly() {
        Creature c = stalker(FRIENDLY, 20);
        stand(p.x, 0f);
        run(2_500);
        assertTrue(c.hasAura(SNEAK));
        assertFalse(inView(c), "20 yards is too far");

        client.clear();
        stand(p.x + 8, 0f);
        run(2_500);
        assertTrue(inView(c), "12 yards is close enough");
        assertTrue(client.opcodes.contains(Opcodes.SMSG_UPDATE_OBJECT)
                || client.opcodes.contains(Opcodes.SMSG_COMPRESSED_UPDATE_OBJECT));

        client.clear();
        stand(p.x - 8, 0f);
        run(2_500);
        assertFalse(inView(c), "out of sight again");
        assertEquals(c.guid, new WowBuffer(packets(Opcodes.SMSG_DESTROY_OBJECT).getFirst()).getU64());
    }

    /** TP-SL34-294: nobody sees a sneaking creature behind their back. */
    @Test
    void aSneakingCreatureBehindThePlayerIsNotSeen() {
        Creature c = stalker(FRIENDLY, 8);
        stand(p.x, (float) Math.PI);
        run(2_500);
        assertFalse(inView(c));

        stand(p.x, 0f);
        run(2_500);
        assertTrue(inView(c), "it stands in front now");
    }

    /** TP-SL34-295: who can see the hidden sees it from any distance; a stunned player finds nobody. */
    @Test
    void detectingTheHiddenSeesFurtherAndAStunnedPlayerSeesNothing() {
        Creature c = stalker(FRIENDLY, 30);
        stand(p.x, 0f);
        run(2_500);
        assertFalse(inView(c));
        p.concealment.applyDetectStealth(true);
        run(2_500);
        assertTrue(inView(c));

        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, p.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_STUNNED);
        run(2_500);
        assertFalse(inView(c));
    }

    /** TP-SL34-296: its first blow ends the stealth, and the client sees it from the moment it attacks. */
    @Test
    void itShowsItselfWhenItAttacksAndHidesAgainAtHome() {
        Creature c = stalker(FRIENDLY, 2);
        stand(p.x, (float) Math.PI);
        run(2_500);
        assertFalse(inView(c), "behind the player");

        world.engage(c, p);
        run(100);
        assertTrue(inView(c), "it fights");
        run(4_000);
        assertFalse(c.hasAura(SNEAK), "its first blow ended the stealth");

        c.relocate(p.x + 4, p.y, p.z, 0);
        world.enterEvadeMode(map, c, org.tbc.world.ai.EventAi.NOOP);
        run(6_000);
        assertTrue(c.hasAura(SNEAK));
        assertFalse(inView(c), "it hides behind the player again");
    }

    /** TP-SL34-297: damage uncovers it for everybody around. */
    @Test
    void damageUncoversIt() {
        Creature c = stalker(FRIENDLY, 8);
        stand(p.x, (float) Math.PI);
        run(2_500);
        assertFalse(inView(c));
        world.creatureCast(c, c, BUFF);
        run(300);
        assertTrue(c.hasAura(SNEAK), "Sneak outlasts a spell of its own");
        c.setHealth(HEALTH - 100);
        run(200);
        assertFalse(c.hasAura(SNEAK));
        assertTrue(inView(c));
    }

    /** TP-SL34-298: a game master sees everything, until GM mode goes off. */
    @Test
    void aGameMasterSeesIt() {
        Creature c = stalker(FRIENDLY, 30);
        stand(p.x, 0f);
        run(2_500);
        assertFalse(inView(c));
        GmMode.set(world, p, true);
        assertTrue(inView(c));
        GmMode.set(world, p, false);
        run(2_500);
        assertFalse(inView(c));
    }

    /** TP-SL34-299: the owner keeps seeing a cat that prowls. */
    @Test
    void theOwnerSeesAPetThatHides() {
        Creature c = npc(FRIENDLY, 30);
        c.setGuid(UpdateFields.UNIT_FIELD_SUMMONEDBY, p.guid);
        assertTrue(inView(c));
        world.creatureCast(c, c, SNEAK);
        assertTrue(c.hasAura(SNEAK));
        assertTrue(inView(c));
        run(2_500);
        assertTrue(inView(c));
    }

    /** TP-SL34-300: Sneak has no points per level; Prowl grows with the level of the cat. */
    @Test
    void stealthOfACreatureGrowsOnlyWhereTheSpellSaysSo() {
        Creature c = stalker(FRIENDLY, 8);
        run(300);
        assertEquals(25, c.concealment.stealthStrength(0));

        world.spells.rules.growth.put(SNEAK, new SpellGrowth.Row(1, 1, 0, false, 5f, 0f, 0f));
        Creature grown = stalker(FRIENDLY, 8);
        run(300);
        assertEquals(10, grown.level);
        assertEquals(25 + 9 * 5, grown.concealment.stealthStrength(0));
    }

    /** TP-SL34-301: a creature that comes into view on its way goes on walking on the client. */
    @Test
    void aCreatureThatComesIntoViewKeepsWalking() {
        Creature c = stalker(MONSTER, 25);
        stand(p.x, (float) Math.PI);
        run(300);
        world.engage(c, p);
        run(1_000);
        client.session().destroyObject(c.guid, new byte[8]);
        client.clear();
        run(100);
        assertTrue(inView(c), "who fights is seen at once");
        WowBuffer move = new WowBuffer(packets(Opcodes.SMSG_MONSTER_MOVE).getFirst());
        assertEquals(c.guid, move.getPackedGuid());
        assertEquals(c.x, move.getFloat(), 1f, "from where it is now");
        assertTrue(packets(Opcodes.SMSG_MONSTER_MOVE).getFirst().length > 40, "a path, not a stop");
    }
}
