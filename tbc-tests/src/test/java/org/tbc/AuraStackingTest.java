package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Group;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraPairs;
import org.tbc.world.spell.AuraSlots;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-401 to 404: which buffs and debuffs end when another one lands. */
class AuraStackingTest extends NpcScriptFixture {
    private static final int STANCE = 2457;
    private static final int MIGHT = 19740;
    private static final int WISDOM = 19742;
    private static final int DEVOTION = 465;
    private static final int RETRIBUTION = 7294;
    private static final int FLASK = 17626;
    private static final int BATTLE_ELIXIR = 17538;
    private static final int GUARDIAN_ELIXIR = 11348;
    private static final int WELL_FED = 33254;
    private static final int FORTITUDE = 71_001;
    private static final int FORTITUDE_2 = 71_002;
    private static final int SCROLL = 71_003;
    private static final int WEAKNESS = 71_004;
    private static final int ROAR = 71_005;
    private static final int PRIEST = 6;
    private static final int STAMINA = 2;
    private static final int SELF = 1;
    private static final int FRIEND = 21;
    private static final int ENEMY = 6;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int PARTY = SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY;
    private static final int BOUNCED = 0x08;

    private Creature other;

    @BeforeEach
    void spells() {
        other = npc(35, 5);
        for (int spell : new int[] {MIGHT, WISDOM, FLASK, BATTLE_ELIXIR, GUARDIAN_ELIXIR, WELL_FED}) {
            spell(spell, AURA, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 10);
            p.spells.add(spell);
        }
        buff(FORTITUDE, PRIEST, 0x8, 3, STAMINA);
        buff(FORTITUDE_2, PRIEST, 0x8, 8, STAMINA);
        buff(SCROLL, 0, 0, 5, STAMINA);
        world.spells.rules.stacking.putRank(FORTITUDE, FORTITUDE, 1);
        world.spells.rules.stacking.putRank(FORTITUDE_2, FORTITUDE, 2);
        curse(WEAKNESS, 5, 0x8000);
        curse(ROAR, 7, 0x8);
    }

    private void buff(int id, int family, long flags, int amount, int stat) {
        world.spells.catalog.putTemplate(id, AURA, AuraEngine.SPELL_AURA_MOD_STAT, 0, 0, amount, amount, 40f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, stat, 0, 0);
        row(id, family, flags, AuraEngine.SPELL_AURA_MOD_STAT, amount, stat, FRIEND);
    }

    private void curse(int id, int family, long flags) {
        spell(id, AURA, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, -20);
        row(id, family, flags, AuraEngine.SPELL_AURA_MOD_ATTACK_POWER, -20, 0, ENEMY);
    }

    private void row(int id, int family, long flags, int aura, int amount, int misc, int target) {
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {AURA, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
        world.spells.rules.stacking.pairs.put(id, new AuraPairs.Row(new int[6], family, flags, 0, 1, 1, 1,
                new int[] {AURA, 0, 0}, new int[] {aura, 0, 0}, new int[] {misc, 0, 0}, new int[] {amount, 0, 0},
                new int[3], new int[] {target, 0, 0}, new int[3]));
        p.spells.add(id);
    }

    private void apply(Unit caster, Unit target, int spell) {
        world.spells.apply(caster, target, world.spells.catalog.info(spell), world.nowMs());
    }

    private static long casterOf(Unit unit, int spell) {
        return unit.auras.stream().filter(a -> a.spellId() == spell).findFirst().orElseThrow().casterGuid();
    }

    private int stamina() {
        return p.getInt(UpdateFields.UNIT_FIELD_STAT0 + STAMINA);
    }

    /** Without the stance a warrior starts in. */
    private static List<Integer> worn(Unit unit) {
        return unit.auras.stream().map(Unit.Aura::spellId).filter(spell -> spell != STANCE).sorted().toList();
    }

    @Test
    void aHigherRankTakesThePlaceOfTheLowerOne() {
        int bare = stamina();
        client.castSpell(world, FORTITUDE, 1, p.guid);
        assertEquals(bare + 3, stamina());
        int icon = UpdateFields.UNIT_FIELD_AURA + AuraSlots.slotOf(p, FORTITUDE);
        client.clear();
        client.castSpell(world, FORTITUDE_2, 1, p.guid);
        assertEquals(List.of(FORTITUDE_2), worn(p));
        assertEquals(bare + 8, stamina(), "not both ranks");
        assertEquals(FORTITUDE_2, client.valuesField(p.guid, icon), "one icon for the other");
    }

    @Test
    void aStrongerBuffOfSomebodyElseStays() {
        apply(other, other, FORTITUDE_2);
        client.clear();
        client.castSpell(world, FORTITUDE, 1, other.guid);
        assertEquals(BOUNCED, client.payload(Opcodes.SMSG_CAST_RESULT)[4], "a more powerful spell is already active");
        assertEquals(List.of(FORTITUDE_2), worn(other));

        apply(other, p, FORTITUDE_2);
        client.castSpell(world, FORTITUDE_2, 1, p.guid);
        assertEquals(p.guid, casterOf(p, FORTITUDE_2), "one that is as good is renewed");
    }

    @Test
    void aScrollGivesWayToAStrongerBuffAndDoesNotReplaceIt() {
        int bare = stamina();
        apply(p, p, SCROLL);
        apply(other, p, FORTITUDE_2);
        assertEquals(List.of(FORTITUDE_2), worn(p));
        apply(p, p, SCROLL);
        assertEquals(List.of(FORTITUDE_2), worn(p));
        assertEquals(bare + 8, stamina());
    }

    @Test
    void oneBlessingOfEachPaladin() {
        apply(p, p, MIGHT);
        apply(p, p, WISDOM);
        assertEquals(List.of(WISDOM), worn(p));
        apply(other, p, MIGHT);
        assertEquals(List.of(MIGHT, WISDOM), worn(p), "that of a second paladin");
    }

    @Test
    void aFlaskCountsAsBothElixirsAndFoodAsNeither() {
        apply(p, p, WELL_FED);
        apply(p, p, BATTLE_ELIXIR);
        apply(p, p, GUARDIAN_ELIXIR);
        assertEquals(3, worn(p).size());
        apply(p, p, FLASK);
        assertEquals(List.of(FLASK, WELL_FED), worn(p));
    }

    @Test
    void twoCursesThatLowerAttackPowerDoNotAddUp() {
        Creature enemy = npc(MONSTER, 8);
        apply(p, enemy, WEAKNESS);
        apply(other, enemy, ROAR);
        assertEquals(List.of(ROAR), worn(enemy));
    }

    @Test
    void twoPaladinsEachGiveTheirOwnAuraAndNeverTakeTurns() {
        for (int aura : new int[] {DEVOTION, RETRIBUTION}) {
            spell(aura, PARTY, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 55);
            world.spells.rules.area.putPartyAura(aura, 30f);
        }
        Player ally = enter(new World.Account(2, "FRIEND", new byte[40], 0, 1, "Win", "x86"), "Ally", 1).session().player();
        Group party = new Group();
        party.members.addAll(List.of(p, ally));
        p.group = party;
        ally.group = party;
        apply(p, p, DEVOTION);
        apply(ally, ally, DEVOTION);
        run(3_000);
        client.clear();
        run(3_000);
        assertEquals(p.guid, casterOf(p, DEVOTION));
        assertEquals(ally.guid, casterOf(ally, DEVOTION));
        assertFalse(client.saw(Opcodes.SMSG_UPDATE_AURA_DURATION), "nothing is put on again");

        apply(ally, ally, RETRIBUTION);
        run(3_000);
        assertEquals(List.of(DEVOTION, RETRIBUTION), worn(p));
        assertEquals(List.of(DEVOTION, RETRIBUTION), worn(ally));
    }

    @Test
    void whoBuffsByItselfDoesNotSwitchBackAndForth() {
        apply(other, p, MIGHT);
        assertFalse(improves(WISDOM), "it would end its own blessing");
        apply(other, p, FORTITUDE);
        assertTrue(improves(FORTITUDE_2));
        apply(p, p, FORTITUDE_2);
        assertFalse(improves(FORTITUDE));
        assertTrue(improves(WELL_FED));
    }

    private boolean improves(int spell) {
        return world.spells.rules.stacking.improves(world.spells, other, p, world.spells.catalog.info(spell));
    }
}
