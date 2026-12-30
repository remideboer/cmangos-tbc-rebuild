package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.bdd.WowClientDouble;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.Account;
import org.tbc.world.world.World;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** TP-SL34-149: a spell that gives rage or mana fills the bar of the client, so that it allows the next spell. */
class PowerGainTest {
    private static final int BLOODRAGE = 2687;
    private static final int POTION = 99_401;

    private World world;
    private WowClientDouble client;
    private Player p;

    @BeforeEach
    void warrior() {
        world = World.inMemory();
        client = new WowClientDouble();
        client.connect(new Account(1, "PLAYER", new byte[40], 3, 1, "Win", "x86"));
        client.login(world, world.characters.create(1, "Hero", 1, Player.CLASS_WARRIOR, 0, 1, 1, 1, 1, 0,
                world.objectMgr).guid);
        p = client.session().player();
    }

    @Test
    void bloodrageShowsItsRage() {
        assertEquals(0, p.rageGains.rage());
        cast(BLOODRAGE, 100, Player.POWER_RAGE);
        assertEquals(100, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER2));
    }

    /** A druid in bear form drinks a mana potion: the mana grows, the rage does not. */
    @Test
    void thePowerIsTheOneOfTheSpell() {
        p.setInt(UpdateFields.UNIT_FIELD_MAXPOWER1, 1_000);
        p.setInt(UpdateFields.UNIT_FIELD_POWER1, 950);
        cast(POTION, 200, Player.POWER_MANA);
        assertEquals(1_000, client.valuesField(p.guid, UpdateFields.UNIT_FIELD_POWER1));
        assertEquals(0, p.rageGains.rage());
    }

    private void cast(int spell, int amount, int power) {
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_ENERGIZE, 0, 1, 0, amount, amount, 0f, 0, 0, 60_000, 0,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, power, 0, 0);
        p.spells.add(spell);
        client.clear();
        client.castSpell(world, spell, 1, p.guid);
    }
}
