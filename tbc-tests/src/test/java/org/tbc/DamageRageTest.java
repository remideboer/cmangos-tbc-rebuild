package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.world.classless.ClasslessConfig;
import org.tbc.world.companion.CompanionBehavior;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.DirectDamage;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.MeleeHitService;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-663 to 665: a warrior, bear or Hero gets rage from the damage it takes. */
class DamageRageTest extends NpcScriptFixture {
    private static final int BERSERKER_RAGE = 18_499;
    private static final int SHIELD = 99_830;
    private static final int ALL_SCHOOLS = 127;
    private static final int RAGE = UpdateFields.UNIT_FIELD_POWER2;
    /** Damage 20 at level 1, in tenths. */
    private static final int FROM_BOLT = 66;

    private Creature foe;

    @BeforeEach
    void enemy() {
        foe = npc(MONSTER, 3);
        foe.setInt(UpdateFields.UNIT_FIELD_BASEATTACKTIME, 60_000);
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 20f);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 20f);
        p.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.rageGains.setRage(0);
    }

    /** TP-SL34-663 */
    @Test
    void aBlowAndASpellMakeAWarriorAngry() {
        MeleeHitService.applyCreatureVsPlayer(world, foe, p);
        int fromBlow = p.rageGains.rage();
        assertTrue(fromBlow > 0);
        assertEquals(fromBlow, client.valuesField(p.guid, RAGE));
        p.rageGains.setRage(0);
        bolt(foe, p);
        assertEquals(FROM_BOLT, client.valuesField(p.guid, RAGE));
        p.auras.add(new Unit.Aura(BERSERKER_RAGE, 0, 1, 0, 0, 0, 0, p.guid));
        p.rageGains.setRage(0);
        bolt(foe, p);
        assertEquals(86, p.rageGains.rage(), "30 percent more");
        p.rageGains.setRage(990);
        bolt(foe, p);
        assertEquals(Player.POWER_RAGE_MAX, p.rageGains.rage());
    }

    /** TP-SL34-664 */
    @Test
    void whatAShieldAbsorbsAndWhatAMageTakesGivesNoRage() {
        p.shields.addSchoolAbsorb(SHIELD, 500, ALL_SCHOOLS);
        int before = p.health();
        bolt(foe, p);
        assertEquals(before, p.health());
        assertEquals(0, p.rageGains.rage());
        p.shields.removeSchoolAbsorb(SHIELD, ALL_SCHOOLS);
        DirectDamage.deal(world.spells, p, p, world.spells.catalog.info(BOLT));
        assertTrue(p.health() < before);
        assertEquals(0, p.rageGains.rage(), "nor does what the warrior does to itself");
        p.usePower(Player.POWER_MANA);
        bolt(foe, p);
        assertEquals(0, p.rageGains.rage());
        p.clazz = ClasslessConfig.CLASS_CLASSLESS;
        bolt(foe, p);
        assertEquals(FROM_BOLT, p.rageGains.rage(), "a Hero has every bar");
    }

    /** TP-SL34-665 */
    @Test
    void aCompanionThatIsHitGetsRageAndThePlayerSeesIt() {
        Player alt = world.characters.create(client.session().account().id(), "Helper", 1, Player.CLASS_WARRIOR, 0, 1, 1,
                1, 1, 0, world.objectMgr);
        world.characters.save(alt);
        world.companions.summon(world, p, "Helper");
        Creature body = p.companion.worldBody();
        CompanionBehavior.tick(world, p, 100);
        body.setInt(RAGE, 0);
        body.setInt(UpdateFields.UNIT_FIELD_RESISTANCES, 0);
        p.companion.snapshot().rageGains.setRage(0);
        bolt(foe, body);
        assertEquals(FROM_BOLT, body.getInt(RAGE));
        client.clear();
        CompanionBehavior.tick(world, p, 100);
        assertTrue(p.companion.snapshot().rageGains.rage() > 0);
        assertEquals(p.companion.snapshot().rageGains.rage(), client.valuesField(body.guid, RAGE));
    }

    private void bolt(Creature from, Unit at) {
        client.clear();
        new CreatureCasts(world, map).cast(from, at, BOLT);
    }
}
