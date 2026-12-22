package org.tbc.world.content;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.api.Test;
import org.tbc.world.combat.Factions;
import org.tbc.world.combat.Relations;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** creature_template → runtime state through the real spawn path (Creature::UpdateEntry fields). */
class CreatureTemplateFieldsTest {
    private static final int UNINTERACTIBLE = Unit.UNIT_FLAG_UNINTERACTIBLE;

    /** One template row and the state a spawn of it must have. */
    record Case(String what, int entry, int faction, int unitFlags, int extraFlags, String aiName,
                boolean visible, boolean initiatesAttack, boolean playerCanAttack) {
        @Override
        public String toString() {
            return what;
        }
    }

    static Stream<Case> cases() {
        return Stream.of(
                new Case("normal mob (Kobold Vermin)", 6, 7, 0, 0, "", true, true, true),
                new Case("friendly NPC (alliance faction)", 1000, 12, 0, 0, "", true, true, false),
                new Case("quest NPC immune to players", 1001, 7, Unit.UNIT_FLAG_IMMUNE_TO_PLAYER, 0, "",
                        true, true, false),
                new Case("invisible trigger", 1002, 7, UNINTERACTIBLE, Creature.CREATURE_EXTRA_FLAG_INVISIBLE,
                        "NullAI", false, false, false),
                new Case("non-selectable bunny (Wretched Crate Trigger flags)", 17047, 7,
                        UNINTERACTIBLE | Unit.UNIT_FLAG_IMMUNE_TO_NPC, 0, "", true, false, false));
    }

    private static CreatureTemplate template(Case k) {
        return new CreatureTemplate(k.entry(), k.what(), 11686, k.faction(), 100, 5, 0, "", "", 0,
                "", "", 0, 0, 0, 0, 10, 0, 0, 0, 1f, 1f, 0,
                k.aiName(), k.extraFlags(), 1f, 3f, 2000, 1.5f, 0, 0, 0,
                org.tbc.world.map.CreatureGrounding.DEFAULT_INHABIT);
    }

    private static Player player() {
        Player p = new Player();
        p.guid = 1;
        p.level = 5;
        p.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 100);
        p.setHealth(100);
        p.faction = 1;
        p.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        p.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        return p;
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void spawnShouldApplyTheTemplateFields(Case k) {
        ObjectMgr m = new ObjectMgr();
        m.creatures.put(k.entry(), template(k));
        if (k.unitFlags() != 0) {
            m.models.unitFlags.put(k.entry(), k.unitFlags());
        }
        Creature c = m.spawnCreature(k.entry(), 530, 0, 0, 0, 0, null);
        Factions factions = Factions.seeded();
        c.faction = k.faction();
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, k.faction());

        assertEquals(k.unitFlags(), c.getInt(UpdateFields.UNIT_FIELD_FLAGS), "UNIT_FIELD_FLAGS");
        assertEquals(k.visible(), CreatureTemplateFields.visibleToPlayers(c), "visible to players");
        assertEquals(k.initiatesAttack(), Relations.canInitiateAttack(c), "can initiate attack");
        assertEquals(k.playerCanAttack(), Relations.canAttack(player(), c, factions), "player can attack");
        if (!k.initiatesAttack()) {
            assertFalse(Relations.canAttackOnSight(c, player(), factions) && Relations.canInitiateAttack(c),
                    "no aggro on sight");
        }
        if ("NullAI".equals(k.aiName())) {
            assertEquals("NullCreatureAI", c.ai.getClass().getSimpleName());
        }
    }

    @Test
    void applyShouldKeepRuntimeBitsAndDynamicFlagsAlreadySet() {
        Creature c = new Creature();
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_IN_COMBAT | Unit.UNIT_FLAG_STUNNED);
        c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, 0x4);
        CreatureTemplate t = template(new Case("x", 1, 7, 0, 0, "", true, true, true));
        CreatureTemplateFields.apply(c, t, Unit.UNIT_FLAG_IMMUNE_TO_PLAYER, 0x20);
        assertEquals(Unit.UNIT_FLAG_IMMUNE_TO_PLAYER | Unit.UNIT_FLAG_IN_COMBAT, c.getInt(UpdateFields.UNIT_FIELD_FLAGS));
        assertEquals(0x4, c.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS));
    }

    @Test
    void reapplyOnRespawnShouldRestoreTemplateFlagsAndDropLifeChanges() {
        ObjectMgr m = new ObjectMgr();
        Case k = new Case("bunny", 17047, 7, UNINTERACTIBLE | Unit.UNIT_FLAG_IMMUNE_TO_NPC, 0, "", true, false, false);
        m.creatures.put(k.entry(), template(k));
        m.models.unitFlags.put(k.entry(), k.unitFlags());
        Creature c = m.spawnCreature(k.entry(), 530, 0, 0, 0, 0, null);
        // previous life: EventAI removed UNINTERACTIBLE, combat, skinned corpse, loot dynamic flag, gossip flag
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_IMMUNE_TO_NPC | Unit.UNIT_FLAG_IN_COMBAT
                | Unit.UNIT_FLAG_SKINNABLE | Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        c.setInt(UpdateFields.UNIT_DYNAMIC_FLAGS, 0x1);
        c.setInt(UpdateFields.UNIT_NPC_FLAGS, 0x1);
        CreatureTemplateFields.reapplyOnRespawn(m, c);
        assertEquals(k.unitFlags() | Unit.UNIT_FLAG_PLAYER_CONTROLLED, c.getInt(UpdateFields.UNIT_FIELD_FLAGS));
        assertEquals(0, c.getInt(UpdateFields.UNIT_DYNAMIC_FLAGS));
        assertEquals(0, c.getInt(UpdateFields.UNIT_NPC_FLAGS));
        assertFalse(Relations.canInitiateAttack(c), "trigger passive again after respawn");
    }

    @Test
    void applySummonShouldUseTemplateFlagsPlusPlayerControlledFromTheSummoner() {
        ObjectMgr m = new ObjectMgr();
        Case k = new Case("invisible summoned trigger", 1002, 7, UNINTERACTIBLE,
                Creature.CREATURE_EXTRA_FLAG_INVISIBLE, "", false, false, false);
        m.creatures.put(k.entry(), template(k));
        m.models.unitFlags.put(k.entry(), k.unitFlags());
        Creature summoned = new Creature();
        summoned.entry = k.entry();
        CreatureTemplateFields.applySummon(m, summoned, player());
        assertEquals(UNINTERACTIBLE | Unit.UNIT_FLAG_PLAYER_CONTROLLED, summoned.getInt(UpdateFields.UNIT_FIELD_FLAGS));
        assertFalse(CreatureTemplateFields.visibleToPlayers(summoned));
        Creature byNpc = new Creature();
        byNpc.entry = k.entry();
        CreatureTemplateFields.applySummon(m, byNpc, new Creature());
        assertEquals(UNINTERACTIBLE, byNpc.getInt(UpdateFields.UNIT_FIELD_FLAGS));
    }

    @Test
    void visibleToWhenGmModeShouldShowInvisibleCreaturesButNotRemovedCorpses() {
        Creature trigger = new Creature();
        trigger.invisible = true;
        Player gm = player();
        assertFalse(CreatureTemplateFields.visibleTo(trigger, gm));
        assertEquals("GM mode is ON.", org.tbc.world.gm.GmMode.handle(null, gm, new String[] {"gm", "on"}));
        assertTrue(gm.gmMode);
        assertTrue((gm.getInt(UpdateFields.PLAYER_FLAGS) & org.tbc.world.gm.GmMode.PLAYER_FLAGS_GM) != 0);
        assertTrue(CreatureTemplateFields.visibleTo(trigger, gm));
        assertTrue(CreatureTemplateFields.visibleUnit(trigger, gm));
        trigger.corpseRemoved = true;
        assertFalse(CreatureTemplateFields.visibleTo(trigger, gm));
        org.tbc.world.gm.GmMode.handle(null, gm, new String[] {"gm", "off"});
        assertFalse(gm.gmMode);
        assertEquals(0, gm.getInt(UpdateFields.PLAYER_FLAGS) & org.tbc.world.gm.GmMode.PLAYER_FLAGS_GM);
    }

    @Test
    void findingsShouldReportUnknownExtraFlagsRuntimeUnitFlagsAndUnknownFactions() {
        CreatureTemplate odd = template(new Case("odd", 5, 9999, 0, 0x40000, "", true, true, true));
        CreatureTemplate ok = template(new Case("ok", 6, 7, 0, 0x80, "", true, true, true));
        List<String> f = CreatureTemplateCheck.findings(Map.of(5, odd, 6, ok),
                Map.of(5, Unit.UNIT_FLAG_IN_COMBAT, 6, UNINTERACTIBLE), Factions.seeded());
        assertEquals(3, f.size(), f.toString());
        assertTrue(f.get(0).contains("0x40000"));
        assertTrue(f.get(1).contains("0x80000"));
        assertTrue(f.get(2).contains("unknown faction 9999"));
    }
}
