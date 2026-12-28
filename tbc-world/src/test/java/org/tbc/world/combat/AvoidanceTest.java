package org.tbc.world.combat;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.tbc.world.combat.MeleeTable.Outcome.BLOCK;
import static org.tbc.world.combat.MeleeTable.Outcome.DODGE;
import static org.tbc.world.combat.MeleeTable.Outcome.PARRY;

/** TP-SL34-1055 and 1056 (D-79): what a victim can do about a blow from the front, from behind, and while it is busy. */
class AvoidanceTest {
    private static final float AWAY = (float) Math.PI;
    private static final AbilityTable.Defenses ALL = new AbilityTable.Defenses(false, true, true, true, 0);
    private final Creature foe = creature();
    private final Player player = new Player();
    private final Creature companion = creature();

    private static Creature creature() {
        Creature c = new Creature();
        c.applyTemplate(6, "Kobold", 1, 7, 42, 10);
        c.level = 10;
        return c;
    }

    @BeforeEach
    void places() {
        foe.x = 2;
        foe.o = AWAY;
        for (Player p : new Player[] {player, companion.representedCharacter = new Player()}) {
            p.level = 10;
            p.setFloat(UpdateFields.PLAYER_DODGE_PERCENTAGE, 10f);
            p.setFloat(UpdateFields.PLAYER_PARRY_PERCENTAGE, 10f);
            p.setFloat(UpdateFields.PLAYER_BLOCK_PERCENTAGE, 10f);
        }
    }

    /** Every outcome of the swing in which the victim defends itself. */
    private static Set<MeleeTable.Outcome> seen(Unit attacker, Unit victim) {
        Set<MeleeTable.Outcome> out = EnumSet.noneOf(MeleeTable.Outcome.class);
        for (int i = 0; i < 1000; i++) {
            double roll = i / 1000.0;
            out.add(new MeleeTable(() -> roll, (min, max) -> min).rollOne(attacker, victim, 2, 2).outcome());
        }
        out.retainAll(EnumSet.of(DODGE, PARRY, BLOCK));
        return out;
    }

    private static Set<MeleeTable.Outcome> ability(Unit attacker, Unit victim) {
        Set<MeleeTable.Outcome> out = EnumSet.noneOf(MeleeTable.Outcome.class);
        for (int i = 0; i < 1000; i++) {
            switch (AbilityTable.roll(i / 1000.0, attacker, victim, false, ALL)) {
                case AbilityTable.DODGE -> out.add(DODGE);
                case AbilityTable.PARRY -> out.add(PARRY);
                case AbilityTable.BLOCK -> out.add(BLOCK);
                default -> { }
            }
        }
        return out;
    }

    private void both(Set<MeleeTable.Outcome> expected, Unit attacker, Unit victim, String when) {
        assertEquals(expected, seen(attacker, victim), "a swing " + when);
        assertEquals(expected, ability(attacker, victim), "an ability " + when);
    }

    /** TP-SL34-1055 */
    @Test
    void onlyACreatureDodgesABlowInTheBack() {
        Set<MeleeTable.Outcome> all = EnumSet.of(DODGE, PARRY, BLOCK);
        both(all, foe, player, "at a player from the front");
        both(all, foe, companion, "at a companion from the front");
        player.o = AWAY;
        companion.o = AWAY;
        both(Set.of(), foe, player, "in the back of a player");
        both(Set.of(), foe, companion, "in the back of a companion");

        player.o = 0;
        both(all, player, foe, "at an enemy from the front");
        foe.o = 0;
        both(Set.of(DODGE), player, foe, "in the back of an enemy");
        foe.o = AWAY;
        player.o = AWAY;
        both(Set.of(DODGE), player, foe, "by who looks the other way");
    }

    /** TP-SL34-1056 */
    @Test
    void whoIsStunnedOrCastsDoesNotDefendItself() {
        player.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_STUNNED);
        both(Set.of(), foe, player, "at a stunned player");
        player.setInt(UpdateFields.UNIT_FIELD_FLAGS, Unit.UNIT_FLAG_DISARMED);
        both(EnumSet.of(DODGE, BLOCK), foe, player, "at a disarmed player");
        player.setInt(UpdateFields.UNIT_FIELD_FLAGS, 0);
        player.castBar = true;
        both(Set.of(), foe, player, "at a player who casts");
        player.castBar = false;
        player.channeling = true;
        both(Set.of(), foe, player, "at a player who channels");
        player.channeling = false;
        foe.casting = new Creature.Casting(133, 0L, Long.MAX_VALUE);
        both(Set.of(), player, foe, "at an enemy who casts");
        foe.casting = null;
        foe.swingSchool = 4;
        assertEquals(EnumSet.of(DODGE, PARRY), seen(foe, player), "a shield does not stop fire");
    }
}
