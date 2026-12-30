package org.tbc;

import org.tbc.world.world.Account;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Player;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.World;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;

/** TP-SL34-765 and 766: what Curse of Doom does besides its damage. */
class CurseOfDoomTest extends NpcScriptFixture {
    private static final int DOOM = 603;
    private static final int DOOMGUARD_COMES = 18662;
    private static final int DOOMGUARD = 11859;
    private static final int HOSTILE = 14;
    private static final int NEUTRAL = 7;
    private static final int WILD = 66;
    private static final Account FOE = new Account(2, "FOE", new byte[40], 3, 1, "Win", "x86");

    @TempDir
    Path dir;

    /** One that rolls. */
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
    void learn() {
        world.objectMgr.creatures.put(DOOMGUARD, new CreatureTemplate(DOOMGUARD, "Doomguard", 1, HOSTILE, HEALTH, 1, 0,
                "EventAI", "", 0));
        world.spells.catalog.putTemplate(DOOMGUARD_COMES, SpellEngine.EFFECT_SUMMON, 0, 5, 0, 1, 1, 0, 0, 0, 0, 900_000,
                0, 0, 0, 0, 0, 0, 0, 0, 0, 0, DOOMGUARD, 0, 0);
        world.spells.catalog.putTemplate(DOOM, SpellEngine.EFFECT_APPLY_AURA, SpellEngine.SPELL_AURA_PERIODIC_DAMAGE, 5, 0, 50, 50,
                100f, 0, 0, 0, 60_000, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 60_000, 0, 0);
        world.spells.rules.summons.put(WILD, 0, 0);
        world.spells.rules.summons.bind(DOOMGUARD_COMES, DOOMGUARD, WILD);
    }

    /** TP-SL34-765: five in a hundred, so of three hundred some at least. */
    @Test
    void someWhoAreKilledByTheCurseShouldLetADoomguardInThatObeysNobody() {
        List<Creature> victims = IntStream.range(0, 300).mapToObj(i -> doomed()).toList();
        victims.forEach(v -> v.setHealth(1));
        run(61_000);
        assertTrue(victims.stream().noneMatch(Creature::alive));
        assertSomeCame();
    }

    /** TP-SL34-765 */
    @Test
    void whoDiesOfSomethingElseShouldLetItInJustAsWell() {
        List<Creature> victims = IntStream.range(0, 300).mapToObj(i -> doomed()).toList();
        victims.forEach(v -> v.setHealth(0));
        run(500);
        assertSomeCame();
    }

    /** TP-SL34-765 */
    @Test
    void withoutTheCurseNobodyShouldCome() {
        IntStream.range(0, 300).mapToObj(i -> npc(HOSTILE, 5)).toList().forEach(v -> v.setHealth(0));
        run(500);
        assertEquals(0, doomguards().size());
    }

    private Creature doomed() {
        Creature victim = npc(NEUTRAL, 5);
        world.spells.apply(p, victim, world.spells.catalog.info(DOOM), world.nowMs());
        assertTrue(victim.hasAura(DOOM));
        return victim;
    }

    private void assertSomeCame() {
        List<Creature> came = doomguards();
        assertTrue(!came.isEmpty() && came.size() < 60, came.size() + " came");
        for (Creature c : came) {
            assertTrue(client.sawCreateObject(c.guid));
            assertTrue(c.distance2d(p) < 15);
        }
        run(3_000);
        assertTrue(came.stream().anyMatch(c -> c.victim == p.guid), "it obeys nobody, and turns on the warlock");
    }

    private List<Creature> doomguards() {
        return map.creatures.values().stream().filter(c -> c.entry == DOOMGUARD).toList();
    }

    /** TP-SL34-766 */
    @Test
    void aPlayerShouldNotBeCursedWithDoom() {
        p.spells.add(DOOM);
        Player rival = enter(FOE, "Rival", 1).session().player();
        p.duel.duelOpponent = rival;
        rival.duel.duelOpponent = p;
        client.clear();
        client.castSpell(world, DOOM, 1, rival.guid);
        assertEquals(SpellEngine.SPELL_FAILED_BAD_TARGETS, client.payload(Opcodes.SMSG_CAST_RESULT)[4]);
        assertFalse(rival.hasAura(DOOM));
    }
}
