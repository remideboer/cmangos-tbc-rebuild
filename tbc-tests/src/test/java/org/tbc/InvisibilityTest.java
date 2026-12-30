package org.tbc;

import org.tbc.world.entity.Concealment;
import org.tbc.world.spell.AuraRemoval;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.content.CreatureAddon;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Drink;

import java.util.List;

/** TP-SL34-754 to 758: who sees an invisible creature. */
class InvisibilityTest extends NpcScriptFixture {
    private static final int FRIENDLY = 35;
    private static final int GHOSTLY = 17_622;
    private static final int VISIONS_OF_THE_PAST = 17_623;
    private static final int WEAK_VISIONS = 99_601;
    private static final int MAGE_LIKE = 99_602;
    private static final int FADING = 66;
    private static final int INVISIBILITY = 32_612;
    private static final int PINK = 36_440;
    private static final int ALE = 99_603;
    private static final int PAST = 4;
    private static final int ORDINARY = 0;
    private static final int DRUNK = 6;

    @BeforeEach
    void spells() {
        aura(GHOSTLY, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 1_000, PAST);
        aura(VISIONS_OF_THE_PAST, AuraEngine.SPELL_AURA_MOD_INVISIBILITY_DETECTION, 1_000, PAST);
        aura(WEAK_VISIONS, AuraEngine.SPELL_AURA_MOD_INVISIBILITY_DETECTION, 100, PAST);
        aura(MAGE_LIKE, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 340, ORDINARY);
        aura(PINK, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 50, DRUNK);
        spell(ALE, SpellEngine.EFFECT_INEBRIATE, 0, 60);
    }

    /** TP-SL34-754: Caer Darrow is empty until the Spectral Essence. */
    @Test
    void theDeadShouldShowOnlyToWhoSeesThePast() {
        Creature citizen = wearing(GHOSTLY, FRIENDLY);
        run(1_200);
        assertFalse(sees(citizen));
        give(WEAK_VISIONS);
        run(1_200);
        assertFalse(sees(citizen), "too weak");
        give(VISIONS_OF_THE_PAST);
        run(1_200);
        assertTrue(sees(citizen));
        AuraRemoval.cancel(p, VISIONS_OF_THE_PAST);
        AuraRemoval.unapply(world.spells, p, VISIONS_OF_THE_PAST);
        run(1_200);
        assertFalse(sees(citizen), "gone when the essence wears off");
        p.gmMode = true;
        run(1_200);
        assertTrue(sees(citizen));
    }

    /** TP-SL34-755 */
    @Test
    void anUnseenEnemyShouldLeaveThePlayerAlone() {
        Creature ghost = wearing(GHOSTLY, MONSTER);
        run(2_000);
        assertFalse(ghost.inCombat);
        assertFalse(p.inCombat);
        give(VISIONS_OF_THE_PAST);
        run(2_000);
        assertTrue(ghost.inCombat);
        assertTrue(sees(ghost));
    }

    /** TP-SL34-756 */
    @Test
    void aDrinkerShouldSeePinkElekksUntilSober() {
        Creature elekk = wearing(PINK, FRIENDLY);
        run(1_200);
        assertFalse(sees(elekk));
        client.clear();
        cast(ALE);
        run(1_200);
        assertTrue(sees(elekk));
        assertEquals(60 * 256, client.valuesField(p.guid, UpdateFields.PLAYER_BYTES_3) & 0xFFFE);
        assertTrue(p.drunkenness.drunkValue() >= 12_800);
        client.clear();
        Drink.soberUp(map, p, world.nowMs());
        for (int i = 0; i < 12; i++) {
            world.advanceMs(10_000);
            Drink.soberUp(map, p, world.nowMs());
        }
        assertEquals(48 * 256, client.valuesField(p.guid, UpdateFields.PLAYER_BYTES_3) & 0xFFFE);
        run(1_200);
        assertFalse(sees(elekk));
    }

    /** TP-SL34-757: "You can only see other invisible targets and those who can see invisible." */
    @Test
    void anInvisiblePlayerShouldLoseSightOfTheWorld() {
        Creature smith = npc(FRIENDLY, 3);
        run(1_200);
        assertTrue(sees(smith));
        give(MAGE_LIKE);
        run(1_200);
        assertFalse(sees(smith));
        AuraRemoval.cancel(p, MAGE_LIKE);
        AuraRemoval.unapply(world.spells, p, MAGE_LIKE);
        run(1_200);
        assertTrue(sees(smith));
    }

    /** TP-SL34-758: a mage fades for a few seconds before Invisibility hides the mage and ends the fight. */
    @Test
    void aFadingMageShouldBecomeInvisible() {
        world.spells.catalog.putTemplate(FADING, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_DUMMY, 1, 0, 1, 1, 0, 0, 0,
                0, 3_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        aura(INVISIBILITY, AuraEngine.SPELL_AURA_MOD_INVISIBILITY, 340, ORDINARY);
        give(FADING);
        assertEquals(Concealment.Visibility.ON, p.concealment.visibility());
        AuraRemoval.cancel(p, FADING);
        AuraRemoval.unapply(world.spells, p, FADING);
        run(4_000);
        assertFalse(p.hasAura(INVISIBILITY), "cancelled in time");
        give(FADING);
        run(3_500);
        assertFalse(p.hasAura(FADING));
        assertTrue(p.hasAura(INVISIBILITY));
        assertEquals(Concealment.Visibility.GROUP_INVISIBILITY, p.concealment.visibility());
    }

    /** It stands a few yards away, and the client has not been told about it. */
    private Creature wearing(int aura, int faction) {
        Creature first = npc(faction, 3);
        map.remove(first);
        world.objectMgr.models.addons.byEntry.put(first.entry, new CreatureAddon(0, 0, 1, 0, List.of(aura)));
        Creature c = world.objectMgr.spawnCreature(first.entry, p.mapId, p.x + 3, p.y, p.z, (float) Math.PI,
                world.scripts);
        map.add(c);
        return c;
    }

    private void cast(int spell) {
        p.spells.add(spell);
        client.castSpell(world, spell, 1, p.guid);
    }

    private void aura(int id, int aura, int amount, int kind) {
        world.spells.catalog.putTemplate(id, SpellEngine.EFFECT_APPLY_AURA, aura, 1, 0, amount, amount, 0, 0, 0, 0, 600_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, kind, 0, 0);
    }

    private void give(int spell) {
        world.spells.apply(p, p, world.spells.catalog.info(spell), world.nowMs());
    }

    private boolean sees(Creature c) {
        return client.session().hasSeen(c.guid);
    }
}
