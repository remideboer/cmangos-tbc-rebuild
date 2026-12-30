package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.world.ai.NpcEvents;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Posture;
import org.tbc.world.entity.Unit;
import org.tbc.world.instance.InstanceScript;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.SpellEngine;
import org.tbc.world.world.CreatureCasts;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/lua-scripts.md: bosses in Lua and the scenes they play (TP-SL34-971 to 979). */
class BossLuaScriptTest extends LuaScriptFixture {
    private static final int OTHER = 60_051;
    private static final int RAISE = 99_110;
    private static final int HEAL = 99_111;

    /** TP-SL34-971 */
    @Test
    void bossesShouldListenAlsoWhenTheScriptsOfTheOwnerAreOff() throws Exception {
        Files.writeString(bosses.resolve("boss.lua"),
                "creature(60050, { on_aggro = function(self) self:yell('Boss') end })");
        write("creature(60050, { on_aggro = function(self) self:yell('Owner') end })");
        start("Scripts.Dir = " + dir + "\nScripts.BossDir = " + bosses + "\n");
        Creature c = scripted(5);
        hit(c);
        assertEquals(List.of("Boss"), chat(c));
        String said = command(".reload scripts");
        assertTrue(said.contains("Scripts are off") && said.contains("Bosses loaded: 1 files, 1 kinds of NPC, 1 in"), said);
    }

    /** TP-SL34-972 */
    @Test
    void ownerShouldChangeABossAndAMistakeOfTheOwnerShouldLeaveTheBossesAlone() throws Exception {
        Files.writeString(bosses.resolve("boss.lua"),
                "creature(60050, { on_emote = function(self) self:yell('Boss') end })");
        script("creature(60050, { on_emote = function(self) self:yell('Owner') end })");
        Creature c = scripted(5);
        wave(c);
        assertEquals(List.of("Owner"), chat(c));
        reload("");
        wave(c);
        assertEquals(List.of("Boss"), chat(c));
        Files.writeString(bosses.resolve("boss.lua"),
                "creature(60050, { on_emote = function(self) self:yell('Better') end })");
        String said = reload("creature(");
        assertTrue(said.contains("Scripts not loaded, nothing changed.") && said.contains("Bosses loaded: 1"), said);
        wave(c);
        assertEquals(List.of("Better"), chat(c));
    }

    /** TP-SL34-973 */
    @Test
    void bossShouldWaitForItsSignalAndThenComeAndFight() {
        script("""
                creature(60050, {
                  on_reset = function(self) self:passive() end,
                  on_signal = function(self, name)
                    if name == "come" then
                      self:yell("Coming")
                      self:move_to(%s, %s, %s)
                    end
                  end,
                  on_arrive = function(self) self:yell("Here") self:fight_on() end,
                  on_aggro = function(self, enemy) self:yell("Now, " .. enemy:name()) end,
                })""".formatted(p.x + 5, p.y, p.z));
        Creature c = scripted(20);
        c.extraFlags &= ~Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT;
        run(3_000);
        assertEquals(List.of(), chat(c));
        assertTrue(!c.inCombat && c.distance2d(p) > 18, "it waits, although it sees the player");
        NpcEvents.signal(c, "other", null);
        NpcEvents.signal(c, "come", null);
        run(1_000);
        assertEquals(List.of("Coming"), chat(c));
        run(4_000);
        assertEquals(List.of("Coming", "Here", "Now, Hero"), chat(c));
        assertTrue(c.inCombat);
        run(3_000);
        assertTrue(p.health() < 500_000, "and it hits");
    }

    /** TP-SL34-974 */
    @Test
    void bossShouldSeemToDieAndGetUpAgain() {
        spell(RAISE, SpellEngine.EFFECT_HEAL, 0, 500);
        script("""
                creature(60050, {
                  on_reset = function(self) self:cannot_die(true) end,
                  on_aggro = function(self) self:every(500, 500, function()
                    if not self.data.down then return self:cast(self:victim(), 99101) end end) end,
                  on_last_stand = function(self) self.data.down = true self:play_dead(1326) end,
                  on_spell_hit = function(self, caster, spell)
                    if spell == 99110 then
                      self:pose(POSE.STAND)
                      self:yell("At your side!")
                      self:after(2000, function() self:cannot_die(false) self.data.down = false self:fight_on() end)
                    end
                  end,
                })""");
        Creature c = scripted(3);
        hit(c);
        run(1_100);
        c.setHealth(0);
        run(200);
        assertEquals(1, c.health());
        assertTrue(c.alive() && c.inCombat && p.inCombat, "the fight goes on");
        assertEquals(Posture.UNIT_STAND_STATE_DEAD, c.posture.standState());
        assertTrue((c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_UNINTERACTIBLE) != 0);
        assertEquals(0, p.victim, "the player no longer swings at it");
        client.clear();
        int health = p.health();
        run(5_000);
        assertEquals(health, p.health());
        assertEquals(0, casts(c, BOLT));
        assertEquals(1, c.health());

        new CreatureCasts(world, map).cast(c, c, RAISE);
        run(1_000);
        assertEquals(List.of("At your side!"), chat(c));
        assertEquals(Posture.UNIT_STAND_STATE_STAND, c.posture.standState());
        assertEquals(health, p.health(), "it stands, but does not fight yet");
        run(4_000);
        assertTrue(casts(c, BOLT) >= 1 && p.health() < health, "it fights again");
        assertEquals(0, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) & Unit.UNIT_FLAG_UNINTERACTIBLE);
        spellKill(c);
        assertFalse(c.alive());
    }

    /** TP-SL34-975 */
    @Test
    void belowAHealthShouldHappenOnceAndAgainWhenItCouldNot() {
        script("""
                creature(60050, { on_aggro = function(self)
                  local tries = 0
                  self:when_below(30, function()
                    tries = tries + 1
                    if tries < 3 then return false end
                    self:text_emote("%s becomes enraged!")
                    self:yell("Try " .. tries)
                  end)
                end })""");
        Creature c = scripted(5);
        hit(c);
        c.setHealth(HEALTH * 31 / 100);
        run(3_000);
        assertEquals(List.of(), chat(c));
        c.setHealth(HEALTH * 30 / 100);
        run(800);
        assertEquals(List.of(), chat(c));
        run(3_000);
        assertEquals(List.of("%s becomes enraged!", "Try 3"), said(c));
    }

    @Test
    void phaseShouldGoBeforeAHealThatIsDue() {
        spell(HEAL, SpellEngine.EFFECT_HEAL, 0, 5_000);
        script("""
                creature(60050, { on_aggro = function(self)
                  self:every(1000, 1000, function() return self:cast(self, 99111) end)
                  self:when_below(50, function() self:yell("Phase") end)
                end })""");
        Creature c = scripted(5);
        hit(c);
        run(900);
        c.setHealth(HEALTH / 2);
        run(1_000);
        assertEquals(List.of("Phase"), chat(c));
    }

    @Test
    void onlyANameWithoutAnyScriptShouldBeReportedAsUnknown() throws Exception {
        Files.writeString(bosses.resolve("boss.lua"), "creature('boss_in_a_file', {})");
        world.scripts.create("boss_in_a_file");
        world.scripts.create("boss_nowhere");
        start("Scripts.BossDir = " + bosses + "\n");
        String log = logged(org.tbc.world.script.ScriptRegistry.class, ch.qos.logback.classic.Level.WARN, () -> {
            world.scripts.reportMissing();
            world.scripts.create("boss_later");
        });
        assertTrue(log.contains("boss_nowhere") && log.contains("boss_later"), log);
        assertFalse(log.contains("boss_in_a_file"), log);
    }

    /** TP-SL34-976 */
    @Test
    void bossShouldCallItsGuardsAndHealThemAndSignalThem() {
        spell(HEAL, SpellEngine.EFFECT_HEAL, 0, 2_000);
        script("""
                creature(60050, { on_aggro = function(self)
                  self:call_help(40, {60051})
                  self:signal(self:find(60051), "protect me")
                  self:signal(self:find(12345), "nobody")
                  self:every(1000, 1000, function()
                    local friend = self:wounded_friend(40, 5000)
                    return friend ~= nil and self:cast(friend, 99111)
                  end)
                end })
                creature(60051, { on_signal = function(self, name, from)
                  self:yell(name .. " " .. from:name() .. tostring(self:in_combat()))
                end })""");
        Creature guard = scripted(OTHER, 20);
        Creature c = scripted(5);
        guard.setFaction(PACK);
        c.setFaction(PACK);
        hit(c);
        run(500);
        assertTrue(guard.inCombat);
        assertEquals(List.of("protect me Actortrue"), chat(guard));
        guard.setHealth(3_000);
        run(2_000);
        assertTrue(guard.health() > 4_000, "health " + guard.health());
    }

    /** TP-SL34-977 */
    @Test
    void casterShouldTurnToBlowsOnlyWhileItsVictimStandsBesideIt() {
        script("""
                creature(60050, { on_aggro = function(self)
                  self:fight_from(25, {99101}, { melee_when_close = true })
                  self:every(1000, 1000, function() self:yell(self:at_range() and "far" or "near") end)
                end })""");
        Creature c = scripted(20);
        world.engage(c, p);
        run(2_100);
        assertEquals(List.of("far", "far"), chat(c));
        assertTrue(c.distance2d(p) > 18, "it stays: " + c.distance2d(p));
        place(c.x - 2);
        client.clear();
        run(2_100);
        assertEquals(List.of("near", "near"), chat(c));
        place(c.x - 15);
        client.clear();
        run(2_100);
        assertTrue(chat(c).contains("far"));
        assertTrue(c.distance2d(p) > 10, "it does not come after the player: " + c.distance2d(p));
    }

    /** TP-SL34-978 */
    @Test
    void afterALostFightTheBossShouldBeAsItWas() {
        script("""
                creature(60050, {
                  on_reset = function(self) self:say("Ready") end,
                  on_aggro = function(self) self:cannot_die(true) self:stop_fighting() self:pose(POSE.KNEEL) end,
                })""");
        Creature c = scripted(4);
        run(1_000);
        hit(c);
        int health = p.health();
        run(3_000);
        assertEquals(health, p.health(), "it kneels and does not hit");
        assertEquals(Posture.UNIT_STAND_STATE_KNEEL, c.posture.standState());
        world.combat.evade(c, null);
        run(3_000);
        assertEquals(List.of("Ready", "Ready"), chat(c));
        assertEquals(Posture.UNIT_STAND_STATE_STAND, c.posture.standState());
        assertTrue(c.combatMovement && c.meleeEnabled && !c.unkillable);
        reload("");
        hit(c);
        run(5_000);
        assertTrue(p.health() < health, "an ordinary NPC again");
    }

    /** TP-SL34-979 */
    @Test
    void dungeonAndBossShouldHearEachOtherAndTimersShouldKeepTimeOutsideAFight() {
        List<String> heard = new ArrayList<>();
        map.instance = new InstanceScript(world, map) {
            @Override
            public void onSignal(Creature from, String name) {
                heard.add(from.name + " " + name);
                NpcEvents.signal(from, "answer", null);
            }
        };
        script("""
                creature(60050, {
                  on_emote = function(self) self:signal_dungeon("fallen") self:say("Told") end,
                  on_signal = function(self, name, from)
                    self:say(name .. tostring(from))
                    self:every(300, 300, function() self:say("Tick") end)
                  end,
                })""");
        Creature c = scripted(5);
        wave(c);
        assertEquals(List.of("Actor fallen"), heard);
        assertEquals(List.of("Told", "answernil"), chat(c), "its own event ends first");
        client.clear();
        run(1_500);
        assertEquals(5, chat(c).size());
    }

    @Test
    void mistakesInTheNewCallsShouldNameTheLine() {
        String[][] wrong = {
                {"self:move_to('x')", "move_to: argument 1 must be a unit"},
                {"self:move_to(1, 2)", "move_to: argument 3 must be a number"},
                {"self:cannot_die()", "cannot_die: argument 1 must be true or false"},
                {"self:when_below(0, print)", "when_below: argument 1 must be a whole number from 1 to 99"},
                {"self:call_help(20, 5)", "call_help: argument 2 must be a list of ids in braces"},
                {"self:pose(9)", "pose: argument 1 must be a whole number from 0 to 8"},
                {"who:has_aura(5555555)", "has_aura: there is no spell 5555555"},
                {"self:fight_from(5, {99101}, {close = true})", "fight_from: unknown option close"}};
        for (String[] w : wrong) {
            script("creature(60050, { on_emote = function(self, who)\n" + w[0] + "\nend })");
            Creature c = scripted(5);
            String log = logged(() -> wave(c));
            assertTrue(log.contains("one.lua:2: " + w[1]), () -> w[0] + " -> " + log);
        }
    }

    /** The world of the player reads exactly these files at every start. */
    @Test
    void shippedBossesShouldLoad() {
        start("Scripts.BossDir = " + Path.of("..", "content", "bosses").toAbsolutePath() + "\n");
        String said = command(".reload scripts");
        assertTrue(said.contains("Bosses loaded"), said);
    }

    private void place(float x) {
        float ox = p.x;
        p.relocate(x, p.y, p.z, p.o);
        map.reindex(p, ox, p.y);
    }
}
