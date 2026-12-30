package org.tbc;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.map.CreatureGrounding;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.AreaTargets;
import org.tbc.world.spell.AuraEngine;
import org.tbc.world.spell.AuraTargets;
import org.tbc.world.spell.ProcRules;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** TP-SL34-542 to 547: the totems and wards of creatures, and what Stoneclaw Totem does to whoever strikes it. */
class EnemyTotemTest extends NpcScriptFixture {
    private static final int FIRE = 63;
    private static final int EARTH = 81;
    private static final int WARD = 121;
    private static final int TYPE_TOTEM = 11;
    private static final int HEALING_WARD = 75_001;
    private static final int SCORCHING = 75_002;
    private static final int EARTHGRAB = 75_003;
    private static final int STRENGTH = 75_004;
    private static final int STONECLAW = 75_005;
    private static final int WARD_AURA = 75_101;
    private static final int WARD_HEAL = 75_102;
    private static final int SCORCH = 75_103;
    private static final int GRAB = 75_104;
    private static final int STRONG = 75_105;
    private static final int CLAW_AURA = 75_106;
    private static final int CLAW_STUN = 75_107;
    private static final int AURA = SpellEngine.EFFECT_APPLY_AURA;
    private static final int TICK = AuraEngine.SPELL_AURA_PERIODIC_TRIGGER_SPELL;
    private static final int SELF = 1;
    private static final int ENEMY = 6;
    private static final int AROUND = 22;
    private static final int FOES = 15;
    private static final int FRIENDS = 30;
    private static final int TAKE_ANY_DAMAGE = 0x100000;
    private static final int LASTS_MS = 20_000;
    private static final int HEAL = 100;
    private static final int FULL = 500_000;

    @TempDir
    Path dir;

    /** With a configuration, so that every roll is a roll. */
    @Override
    World create() {
        try {
            Path conf = Files.writeString(dir.resolve("world.conf"), "TickMetrics = 0\n");
            return new World(Conf.load(conf, null), null, null, null);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @BeforeEach
    void spells() {
        world.spells.rules.summons.put(WARD, 1, 0);
        totem(HEALING_WARD, WARD, WARD_AURA);
        totem(SCORCHING, FIRE, SCORCH);
        totem(EARTHGRAB, FIRE, GRAB);
        totem(STRENGTH, EARTH, STRONG);
        totem(STONECLAW, EARTH, CLAW_AURA);
        put(WARD_AURA, AURA, TICK, 1, 0, 3_000, WARD_HEAL, SELF, 0);
        put(WARD_HEAL, SpellEngine.EFFECT_HEAL, 0, HEAL, 0, 0, 0, AROUND, FRIENDS);
        put(SCORCH, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 40, 1_000, 0, 0, ENEMY, 0);
        // A resisted spell would leave nothing to see.
        for (int spell : new int[] {SCORCH, GRAB, CLAW_STUN}) {
            world.spells.rules.resists.put(spell, 0, 0, 0, 0, 0);
        }
        put(GRAB, AURA, AuraEngine.SPELL_AURA_MOD_ROOT, 0, 0, 0, 0, AROUND, FOES);
        put(STRONG, SpellEngine.EFFECT_APPLY_AREA_AURA_PARTY, AuraEngine.SPELL_AURA_MOD_RESISTANCE, 50, 0, 0, 0, SELF, 0);
        world.spells.rules.area.putPartyAura(STRONG, 20f);
        put(CLAW_AURA, AURA, TICK, 1, 0, 60_000, CLAW_STUN, SELF, 0);
        put(CLAW_STUN, AURA, AuraEngine.SPELL_AURA_MOD_STUN, 0, 0, 0, 0, ENEMY, 0);
        world.spells.rules.procRules.put(new ProcRules.Rule(CLAW_AURA, "Stoneclaw", 1, true, TAKE_ANY_DAMAGE, 100, 0, 0, 0,
                0, List.of(new ProcRules.Effect(SpellEngine.SPELL_AURA_PROC_TRIGGER_SPELL, CLAW_STUN, 0, 0L)),
                ProcRules.Event.NONE));
    }

    private void totem(int spell, int property, int casts) {
        int entry = spell + 200;
        CreatureTemplate t = new CreatureTemplate(entry, "Totem " + spell, 1, MONSTER, 500, 1, 0, "", "", 0,
                "", "", 0, 0, 0, 0, TYPE_TOTEM, 0, 0, 0, 1f, 1f, 0, "TotemAI", 0, 1f, 3f, 2_000, 1.5f, 0, 0, 0,
                CreatureGrounding.DEFAULT_INHABIT);
        world.objectMgr.creatures.put(entry, t);
        world.spells.catalog.putTemplate(spell, SpellEngine.EFFECT_SUMMON, 0, 8, 0, 2_000, 2_000, 0f, 0, 0, 0, LASTS_MS,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, entry, 0, 0);
        world.spells.rules.summons.bind(spell, entry, property);
        world.spells.rules.totems.put(entry, casts);
    }

    private void put(int id, int effect, int aura, int amount, int castMs, int everyMs, int trigger, int a, int b) {
        world.spells.catalog.putTemplate(id, effect, aura, 32, 0, amount, amount, 30f, castMs, 0, 0, 3_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, trigger, 1, 0, 0, everyMs, 0, 0, 0);
        world.spells.rules.auraTargets.put(id, new AuraTargets.Row(0, 0, 0, new int[] {effect, 0, 0},
                new int[] {a, 0, 0}, new int[] {b, 0, 0}));
        world.spells.rules.area.put(id, new AreaTargets.Row(new int[] {a, 0, 0}, new int[] {b, 0, 0},
                new float[] {b == 0 ? 0f : 20f, 0f, 0f}, new int[3], new float[] {1f, 1f, 1f}, 0, false, false));
    }

    private Creature drop(Creature shaman, int spell) {
        new CreatureCasts(world, map).cast(shaman, shaman, spell);
        return (Creature) shaman.lastSummon();
    }

    private Creature calm(float away) {
        Creature c = npc(PACK, away);
        c.setHealth(HEALTH / 2);
        return c;
    }

    /** TP-SL34-542 */
    @Test
    void aHealingWardHealsTheFriendsOfItsShamanAndNobodyElse() {
        Creature shaman = calm(30);
        Creature friend = calm(35);
        Creature stranger = npc(MONSTER, 32);
        stranger.setHealth(HEALTH / 2);
        p.setHealth(FULL / 2);
        Creature ward = drop(shaman, HEALING_WARD);
        assertTrue(ward.totem);
        assertEquals(2_000, ward.health(), "the amount of the spell is its health, not a number of wards");
        run(3_200);
        assertEquals(HEALTH / 2 + HEAL, shaman.health());
        assertEquals(HEALTH / 2 + HEAL, friend.health());
        assertEquals(HEALTH / 2, stranger.health());
        assertTrue(p.health() < FULL / 2 + HEAL, "at most what a player regains by itself");
    }

    /** TP-SL34-543 */
    @Test
    void aScorchingTotemShootsAtThePlayer() {
        Creature shaman = npc(MONSTER, 25);
        Creature totem = drop(shaman, SCORCHING);
        run(1_500);
        assertTrue(p.health() < FULL);
        assertTrue(casts(totem, SCORCH) > 0);
    }

    /** TP-SL34-544 */
    @Test
    void anEarthgrabTotemHoldsWhoeverIsNearOnce() {
        Creature shaman = npc(MONSTER, 10);
        drop(shaman, EARTHGRAB);
        run(200);
        assertTrue(p.hasAura(GRAB));
        assertFalse(shaman.hasAura(GRAB));
        run(4_000);
        assertFalse(p.hasAura(GRAB));
    }

    /** TP-SL34-545 */
    @Test
    void theTotemsOfAShamanGoWithIt() {
        Creature shaman = npc(PACK, 30);
        int before = shaman.getInt(UpdateFields.UNIT_FIELD_RESISTANCES);
        Creature first = drop(shaman, STRENGTH);
        run(1_500);
        assertEquals(before + 50, shaman.getInt(UpdateFields.UNIT_FIELD_RESISTANCES));
        Creature second = drop(shaman, STRENGTH);
        assertEquals(before, shaman.getInt(UpdateFields.UNIT_FIELD_RESISTANCES), "its strength goes with the first");
        assertFalse(map.creatures.containsKey(first.guid), "one of each element");
        Creature ward = drop(shaman, HEALING_WARD);
        Creature other = drop(shaman, HEALING_WARD);
        assertTrue(map.creatures.containsKey(ward.guid) && map.creatures.containsKey(other.guid), "wards have no place");
        shaman.setHealth(0);
        run(200);
        for (Creature gone : Set.of(second, ward, other)) {
            assertFalse(map.creatures.containsKey(gone.guid));
        }
    }

    /** TP-SL34-546 */
    @Test
    void stoneclawTotemStunsWhoeverStrikesIt() {
        p.spells.add(STONECLAW);
        client.castSpell(world, STONECLAW, 1, p.guid);
        Creature totem = map.creatures.values().stream().filter(c -> c.totem).findFirst().orElseThrow();
        Creature foe = npc(MONSTER, 0);
        foe.relocate(totem.x + 1, totem.y, totem.z, (float) Math.PI);
        foe.setFloat(UpdateFields.UNIT_FIELD_MINDAMAGE, 5f);
        foe.setFloat(UpdateFields.UNIT_FIELD_MAXDAMAGE, 5f);
        world.combat.threat.hit(totem, foe, 1_000_000, world.spells.catalog.info(SCORCH), true);
        boolean stunned = false;
        for (int i = 0; i < 150 && !stunned; i++) {
            run(100);
            stunned = foe.hasAura(CLAW_STUN);
        }
        assertTrue(stunned);
        assertTrue(totem.health() < 2_000);
        assertFalse(p.hasAura(CLAW_STUN));
    }
}
