package org.tbc.world.spell;

import org.tbc.world.combat.Factions;
import org.tbc.world.content.ChrStatic;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * TP-SL26-328 — SPELL_AURA_FACTION_OVERRIDE (243).
 * CMaNGOS HandleFactionOverride → setFaction(misc) / RestoreOriginalFaction.
 */
class AuraEngineFactionOverrideTest {
    /** Seeded monster template 14. */
    private static final SpellEngine.SpellInfo OVERRIDE_14 = new SpellEngine.SpellInfo(
            999243, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FACTION_OVERRIDE,
            0, 0, 0, 0, 0f, 14);

    @Test
    void applyAuraWhenFactionOverrideShouldSetFactionTemplate() {
        SpellEngine eng = new SpellEngine();
        eng.auras().setFactions(Factions.seeded());
        assertTrue(eng.auras().knownAura(AuraEngine.SPELL_AURA_FACTION_OVERRIDE));
        Player player = new Player();
        player.faction = ChrStatic.race(1).faction();
        player.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, player.faction);
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_0, 1);
        eng.apply(player, player, OVERRIDE_14);
        assertTrue(player.hasAura(999243));
        assertEquals(14, player.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(14, player.faction);
    }

    @Test
    void unapplyWhenFactionOverrideShouldRestoreRaceFaction() {
        SpellEngine eng = new SpellEngine();
        eng.auras().setFactions(Factions.seeded());
        Player player = new Player();
        int human = ChrStatic.race(1).faction();
        player.faction = human;
        player.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, human);
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_0, 1);
        eng.apply(player, player, OVERRIDE_14);
        eng.auras().unapply(player, OVERRIDE_14);
        assertEquals(human, player.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(human, player.faction);
    }

    @Test
    void unapplyWhenCreatureShouldRestoreTemplateFaction() {
        SpellEngine eng = new SpellEngine();
        eng.auras().setFactions(Factions.seeded());
        Creature mob = new Creature();
        mob.applyTemplate(6, "Kobold", 169, 7, 40, 1);
        eng.apply(new Player(), mob, OVERRIDE_14);
        assertEquals(14, mob.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        eng.auras().unapply(mob, OVERRIDE_14);
        assertEquals(7, mob.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        assertEquals(7, mob.faction);
    }

    @Test
    void applyWhenUnknownOrZeroMiscShouldNoOp() {
        SpellEngine eng = new SpellEngine();
        eng.auras().setFactions(Factions.seeded());
        Player player = new Player();
        player.faction = 1;
        player.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, 1);
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999244, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FACTION_OVERRIDE,
                0, 0, 0, 0, 0f, 0));
        assertEquals(1, player.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        eng.apply(player, player, new SpellEngine.SpellInfo(
                999245, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FACTION_OVERRIDE,
                0, 0, 0, 0, 0f, 999999));
        assertEquals(1, player.getInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE));
        new AuraEngine().apply(null, OVERRIDE_14);
        AuraEngine bare = new AuraEngine();
        bare.setFactions(null);
        bare.setFactions(Factions.seeded());
    }

    /**
     * TP-SL26-338 — CMaNGOS RemoveUnattackableTargets after faction flip.
     * Seeded template 25 is friendly to itself; override clears the former hostile creature.
     */
    @Test
    void applyWhenFactionOverrideShouldClearUnattackableCreatureAttacker() {
        SpellEngine eng = new SpellEngine();
        Factions fac = Factions.seeded();
        eng.auras().setFactions(fac);
        Player player = new Player();
        player.guid = 1;
        player.faction = ChrStatic.race(1).faction();
        player.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, player.faction);
        player.setInt(UpdateFields.UNIT_FIELD_BYTES_0, 1);
        player.setInt(UpdateFields.UNIT_FIELD_FLAGS, org.tbc.world.entity.Unit.UNIT_FLAG_PLAYER_CONTROLLED);
        Creature mob = new Creature();
        mob.guid = 10;
        mob.applyTemplate(6, "Hostile", 169, 25, 40, 1);
        player.addAttacker(mob);
        mob.victim = player.guid;
        mob.inCombat = true;
        mob.threatManager.add(player, 100f);
        assertTrue(player.attackers().contains(mob));
        assertTrue(mob.threatManager.contains(player.guid));

        SpellEngine.SpellInfo override25 = new SpellEngine.SpellInfo(
                999246, SpellEngine.EFFECT_APPLY_AURA, AuraEngine.SPELL_AURA_FACTION_OVERRIDE,
                0, 0, 0, 0, 0f, 25);
        eng.apply(player, player, override25);

        assertEquals(25, player.faction);
        assertTrue(player.attackers().isEmpty());
        assertEquals(0, mob.victim);
        assertFalse(mob.inCombat);
        assertFalse(mob.threatManager.contains(player.guid));
    }
}
