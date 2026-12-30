package org.tbc.world.spell;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.CreateSecondaries;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.entity.Unit;
import org.tbc.world.map.GameMap;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-735 to 738: which spell comes out of an item that picks one, and on whom it lands. */
class ItemTricksTest {
    private static final int SELF = 1;
    private static final int FOE = 6;
    private static final int ANYONE = 25;
    private static final int PARTY_MEMBER = 57;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int DUMMY = SpellEngine.EFFECT_DUMMY;
    private static final int SCRIPT = SpellEngine.EFFECT_SCRIPT;
    private static final int HEALTH = 1_000;
    private static final int OUTLAND = 530;
    private static final int NAGRAND = 3518;

    /** A cast that everyone sees: the spell and the first one it hits. */
    private record Go(int spell, long target) {
    }

    private double roll;
    private final SpellEngine spells = new SpellEngine(() -> roll, SpellWiring.defaults().alwaysSucceedSkillRolls());
    private final Player p = new Player();
    private final Creature foe = new Creature();
    private final GameMap map = new GameMap(OUTLAND, 0);
    private final List<Go> seen = new ArrayList<>();

    @BeforeEach
    void people() {
        p.guid = 7L;
        p.race = 1;
        p.mapId = OUTLAND;
        p.zoneId = NAGRAND;
        ready(p);
        map.add(p);
        foe.guid = 20L;
        ready(foe);
        map.add(foe);
    }

    private void ready(Unit u) {
        u.setInt(UpdateFields.UNIT_FIELD_MAXHEALTH, HEALTH);
        u.setHealth(HEALTH);
    }

    private void item(int spell, int effect, int target, int... outcomes) {
        spell(spell, effect, 0, target);
        p.spells.add(spell);
        for (int outcome : outcomes) {
            spell(outcome, AURA, SpellEngine.SPELL_AURA_DUMMY, target);
        }
    }

    private void spell(int id, int effect, int aura, int target) {
        spells.catalog.putTemplate(id, effect, aura, 0, 0, 0, 0, 100f, 0, 0, 0, 60_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {target, 0, 0}, new int[3]));
    }

    /** What comes after the spell of the item itself. */
    private List<Go> use(int spell, Unit target, double chance) {
        roll = chance;
        seen.clear();
        WowBuffer at = new WowBuffer(16);
        at.putU32(SpellCastTargets.UNIT);
        at.putPackedGuid(target.guid);
        assertTrue(spells.cast(p, map, target.guid, spell, 1, new WowBuffer(at.array()), (op, payload) -> {
            if (op == Opcodes.SMSG_SPELL_GO) {
                WowBuffer b = new WowBuffer(payload);
                b.getPackedGuid();
                b.getPackedGuid();
                int id = b.getU32();
                b.getU16();
                b.getU32();
                seen.add(new Go(id, b.getU8() == 0 ? 0 : b.getU64()));
            }
        }));
        assertEquals(spell, seen.get(0).spell());
        return List.copyOf(seen.subList(1, seen.size()));
    }

    private static List<Go> on(Unit who, int spell) {
        return List.of(new Go(spell, who.guid));
    }

    /** TP-SL34-735 */
    @Test
    void everyOutcomeOfADrinkIsAsLikelyAsTheNext() {
        item(16589, DUMMY, SELF, 16595, 16593, 16591);
        assertEquals(on(p, 16595), use(16589, p, 0.0));
        assertEquals(on(p, 16593), use(16589, p, 0.4));
        assertEquals(on(p, 16591), use(16589, p, 0.7));
        assertTrue(p.hasAura(16591));

        item(23453, DUMMY, SELF, 23441, 23446);
        assertEquals(on(p, 23446), use(23453, p, 0.16), "one in six ends up elsewhere");
        assertEquals(on(p, 23441), use(23453, p, 0.17));

        item(42287, DUMMY, SELF, 42289, 42288);
        assertEquals(on(p, 42289), use(42287, p, 0.65));
        assertEquals(on(p, 42288), use(42287, p, 0.66));
    }

    /** TP-SL34-736 */
    @Test
    void aCostumeFitsTheOneWhoWearsIt() {
        item(8213, DUMMY, SELF, 8219, 8220, 8221, 8222);
        assertEquals(on(p, 8219), use(8213, p, 0.0));
        assertEquals(on(p, 8221), use(8213, p, 0.5));
        p.gender = 1;
        assertEquals(on(p, 8220), use(8213, p, 0.0));
        assertEquals(on(p, 8222), use(8213, p, 0.5));

        Player friend = new Player();
        friend.guid = 8L;
        ready(friend);
        map.add(friend);
        item(24717, SCRIPT, PARTY_MEMBER, 24708, 24709);
        assertEquals(on(friend, 24708), use(24717, friend, 0.0), "the friend is a man");
        assertEquals(List.of(), use(24717, foe, 0.0), "not for a creature");

        item(24194, SCRIPT, SELF, 24105, 24107);
        assertEquals(on(p, 24105), use(24194, p, 0.0));
        p.race = 3;
        assertEquals(on(p, 24107), use(24194, p, 0.0));
        p.race = 2;
        assertEquals(List.of(), use(24194, p, 0.0), "no tribute of an orc to Uther");
    }

    /** TP-SL34-737 */
    @Test
    void aGnomishGadgetMayBackfire() {
        item(13006, DUMMY, ANYONE, 13003, 13004, 13010);
        assertEquals(on(p, 13004), use(13006, foe, 0.02));
        assertEquals(on(p, 13010), use(13006, foe, 0.05));
        assertEquals(on(foe, 13004), use(13006, foe, 0.08));
        assertEquals(on(foe, 13010), use(13006, foe, 0.11));
        assertEquals(on(p, 13003), use(13006, foe, 0.23));
        assertFalse(foe.hasAura(13003));
        assertEquals(on(foe, 13003), use(13006, foe, 0.24));
        assertTrue(foe.hasAura(13003));

        item(13120, DUMMY, ANYONE, 16566, 13119, 13099);
        assertEquals(on(p, 16566), use(13120, foe, 0.01));
        assertEquals(on(foe, 13119), use(13120, foe, 0.03));
        assertEquals(on(foe, 13099), use(13120, foe, 0.04));

        item(13180, DUMMY, ANYONE, 13181);
        assertEquals(List.of(), use(13180, foe, 0.09), "nothing happens");
        assertEquals(on(foe, 13181), use(13180, foe, 0.15));

        item(30507, DUMMY, FOE, 30501, 30504);
        assertEquals(on(foe, 30501), use(30507, foe, 0.79));
        assertEquals(on(foe, 30504), use(30507, foe, 0.8));
    }

    /** TP-SL34-738 */
    @Test
    void aMagicBroomIsAsFastAsTheRiderCanHandle() {
        item(47977, SCRIPT, SELF, 42680, 42683, 42667, 42668);
        spells.rules.mounts.putFlies(42667);
        spells.rules.mounts.putFlies(42668);
        assertEquals(List.of(), use(47977, p, 0.0), "who never learned to ride");
        rides(75);
        assertEquals(on(p, 42680), use(47977, p, 0.0));
        rides(150);
        assertEquals(on(p, 42683), use(47977, p, 0.0));
        rides(225);
        assertEquals(on(p, 42667), use(47977, p, 0.0));
        rides(300);
        assertEquals(on(p, 42668), use(47977, p, 0.0));
        p.mapId = 0;
        assertEquals(on(p, 42683), use(47977, p, 0.0), "Azeroth has no sky for it");
    }

    private void rides(int skill) {
        p.skills.setSkill(0, CreateSecondaries.SKILL_RIDING, skill, 300);
    }

    /** TP-SL34-738 */
    @Test
    void freshHollyTurnsAMountIntoAReindeerOfTheSameSpeed() {
        item(25860, DUMMY, SELF, 25858, 25859, 44824, 44825, 44827);
        assertEquals(List.of(), use(25860, p, 0.0), "on foot");
        assertEquals(on(p, 25858), ridden(AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 60));
        assertEquals(on(p, 25859), ridden(AuraEngine.SPELL_AURA_MOD_INCREASE_MOUNTED_SPEED, 100));
        assertEquals(on(p, 44824), ridden(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, 60));
        assertEquals(on(p, 44825), ridden(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, 280));
        assertEquals(on(p, 44827), ridden(AuraEngine.SPELL_AURA_MOD_FLIGHT_SPEED_MOUNTED, 310));
    }

    private List<Go> ridden(int speedAura, int speed) {
        int mount = 458;
        spells.catalog.putTemplate(mount, AURA, AuraEngine.SPELL_AURA_MOUNTED, 0, 0, 0, 0, 0f, 0, 0, 0, 60_000,
                AURA, speedAura, speed, speed, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        TriggeredSpells.land(spells, p, p, spells.catalog.info(mount), 1L);
        assertTrue(p.hasAura(mount));
        List<Go> after = use(25860, p, 0.0);
        assertFalse(p.hasAura(mount));
        return after;
    }
}
