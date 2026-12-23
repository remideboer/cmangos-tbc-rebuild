package org.tbc.world.combat;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Unit::CalcArmorReducedDamage, checked against values worked out by hand. */
class ArmorTest {
    private final Player attacker = new Player();
    private final Creature victim = new Creature();

    private void armor(int attackerLevel, int armor) {
        attacker.level = attackerLevel;
        victim.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, armor);
    }

    @Test
    void lowLevelUsesTheLevelAsIs() {
        // 0.1*663 / (8.5*10+40) = 0.5304; 0.5304/1.5304 = 34.66%
        armor(10, 663);
        assertEquals(653, Armor.reduce(attacker, victim, 1_000));
    }

    @Test
    void above59TheLevelCountsHeavier() {
        // level 70 counts as 119.5: 0.1*7700 / 1055.75 = 0.7293; 42.17%
        armor(70, 7_700);
        assertEquals(578, Armor.reduce(attacker, victim, 1_000));
    }

    @Test
    void neverMoreThanThreeQuarters() {
        armor(1, 50_000);
        assertEquals(250, Armor.reduce(attacker, victim, 1_000));
    }

    @Test
    void aHitDoesAtLeastOne() {
        armor(1, 50_000);
        assertEquals(1, Armor.reduce(attacker, victim, 2));
        assertEquals(0, Armor.reduce(attacker, victim, 0));
    }

    @Test
    void magicIgnoresArmor() {
        armor(10, 663);
        assertEquals(653, Armor.reduce(attacker, victim, 1_000, 1));
        assertEquals(653, Armor.reduce(attacker, victim, 1_000, 0));
        assertEquals(1_000, Armor.reduce(attacker, victim, 1_000, 8));
    }

    @Test
    void withoutAttackerOrVictimNothingComesOff() {
        assertEquals(10, Armor.reduce(null, victim, 10));
        assertEquals(10, Armor.reduce(attacker, (Unit) null, 10));
    }

    @Test
    void whiteHitsLoseArmorBeforeTheyCrit() {
        armor(10, 663);
        MeleeTable.Result hit = MeleeTable.alwaysHit().rollOne(attacker, victim, 1_000, 1_000);
        assertEquals(653, hit.damage());
    }
}
