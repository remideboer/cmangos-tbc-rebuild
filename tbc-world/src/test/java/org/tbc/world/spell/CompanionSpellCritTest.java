package org.tbc.world.spell;

import org.junit.jupiter.api.Test;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-865: a heal of a companion is critical as often as that of its character, with the auras of the body on top. */
class CompanionSpellCritTest {
    private static final int MEND = 70_900;
    private static final int HOLY = 2;

    @Test
    void theHealOfACompanionCrits() {
        SpellEngine spells = new SpellEngine(() -> 0.5);
        spells.rules.traits.put(MEND, new SpellTraits.Trait(SpellTraits.MAGIC, 0, 0, 0));
        SpellEngine.SpellInfo mend = new SpellEngine.SpellInfo(MEND, SpellEngine.EFFECT_HEAL, 0, HOLY, 0, 100, 100, 40f);
        Creature body = new Creature();
        body.playerControlledPet = true;
        body.representedCharacter = new Player();
        body.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, 10_000);
        body.representedCharacter.setFloat(UpdateFields.PLAYER_SPELL_CRIT_PERCENTAGE1 + 1, 40f);

        int plain = healed(spells, body, mend);
        assertTrue(plain >= 100);
        body.adjustSpellCritChance(1, 20f);
        assertEquals(plain * 3 / 2, healed(spells, body, mend));
    }

    private static int healed(SpellEngine spells, Creature body, SpellEngine.SpellInfo mend) {
        body.setHealth(1);
        DirectHeal.heal(spells, body, body, mend);
        return body.health() - 1;
    }
}
