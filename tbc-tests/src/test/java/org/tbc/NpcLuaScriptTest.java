package org.tbc;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tbc.common.Conf;
import org.tbc.common.WowBuffer;
import org.tbc.world.ai.EventAi;
import org.tbc.world.content.CreatureTemplate;
import org.tbc.world.entity.Creature;
import org.tbc.world.entity.Unit;
import org.tbc.world.net.wow8606.Opcodes;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.spell.NpcSpellRules;
import org.tbc.world.spell.SpellEngine;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/lua-scripts.md: what a player sees of an NPC with a script (TP-SL34-960 to 968). */
class NpcLuaScriptTest extends NpcScriptFixture {
    private static final int ENTRY = 60_050;
    private static final int WAVE = 101;
    private static final int EMOTE_WAVE = 3;

    @TempDir
    Path dir;

    /** TP-SL34-960 */
    @Test
    void npcShouldAnswerAWaveAndFightByItsScript() {
        script("""
                creature(60050, {
                  on_emote = function(self, player, emote)
                    if emote == TEXT_EMOTE.WAVE then
                      self:emote(EMOTE.WAVE)
                      self:say("Hello " .. player:name() .. ", level " .. player:level())
                    end
                  end,
                  on_aggro = function(self, enemy)
                    self:yell("Die, " .. enemy:name() .. "!")
                    self:every(3000, 3000, function() return self:cast(self:victim(), 99101) end)
                  end,
                })""");
        Creature c = scripted(5);
        wave(c);
        assertEquals(List.of(EMOTE_WAVE), gestures(c.guid));
        assertTrue(heard(c, "Hello Hero, level 1"));

        hit(c);
        assertTrue(heard(c, "Die, Hero!"));
        run(2_800);
        assertEquals(0, casts(c, BOLT));
        run(6_400);
        assertEquals(3, casts(c, BOLT));
        assertEquals(3, packets(Opcodes.SMSG_SPELLNONMELEEDAMAGELOG).size(), "each of them hurts");
    }

    /** TP-SL34-961 */
    @Test
    void withTheSettingOffNothingShouldChange() throws Exception {
        Files.writeString(dir.resolve("one.lua"), "creature(60050, { on_aggro = function(self) self:yell('x') end })");
        start("Scripts.Dir = " + dir + "\n");
        Creature c = scripted(5);
        hit(c);
        run(1_000);
        assertEquals(List.of(), chat(c));
        assertTrue(command(".reload scripts").contains("Scripts are off"));
    }

    /** TP-SL34-962 */
    @Test
    void scriptShouldAddToTheRowsOfTheNpcUnlessItReplacesThem() {
        String script = "creature(60050, { %s on_aggro = function(self) self:yell('Mine') end })";
        world.objectMgr.eventAiStore.put(ENTRY,
                row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, 0)));
        script(script.formatted(""));
        Creature c = scripted(5);
        hit(c);
        run(500);
        assertTrue(heard(c, "Mine"));
        assertEquals(1, casts(c, BOLT));
        world.combat.evade(c, null);
        run(5_000);

        client.clear();
        reload(script.formatted("replaces = true,"));
        hit(c);
        run(500);
        assertTrue(heard(c, "Mine"));
        assertEquals(0, casts(c, BOLT), "the rows are off");
        world.combat.evade(c, null);
        run(5_000);

        client.clear();
        reload("");
        hit(c);
        run(500);
        assertFalse(heard(c, "Mine"));
        assertEquals(1, casts(c, BOLT), "the rows are back");
    }

    /** TP-SL34-963 */
    @Test
    void reloadShouldChangeAnNpcInTheMiddleOfItsFight() {
        script("creature(60050, { on_aggro = function(self) self:every(1000, 1000, function() self:yell('Old') end) end })");
        Creature c = scripted(5);
        hit(c);
        run(2_100);
        assertEquals(List.of("Old", "Old"), chat(c));
        client.clear();
        assertTrue(reload("creature(60050, { on_aggro = function(self, e) self:yell('New ' .. e:name()) end })")
                .contains("Scripts loaded: 1 files, 1 kinds of NPC, 1 in the world."));
        run(2_100);
        assertEquals(List.of("New Hero"), chat(c));
    }

    /** TP-SL34-964 */
    @Test
    void reloadWithAMistakeShouldKeepTheOldScriptAndNameTheLine() {
        script("creature(60050, { on_emote = function(self) self:say('Old') end })");
        Creature c = scripted(5);
        for (String[] wrong : new String[][] {
                {"-- fine\ncreature(60050, {", "one.lua:2:"},
                {"\n\ncreature(60050, { on_agro = function() end })", "one.lua:3: creature: unknown event on_agro"},
                {"creature(60050, {})\ncreature(60050, {})", "one.lua:2: creature: 60050 already has a script in one.lua"},
                {"creature(60050, { on_kill = 3 })", "one.lua:1: creature: on_kill must be a function"},
                {"while true do end", "one.lua:1: instruction limit exceeded"}}) {
            String said = reload(wrong[0]);
            assertTrue(said.contains("nothing changed") && said.contains(wrong[1]), said);
            client.clear();
            wave(c);
            assertEquals(List.of("Old"), chat(c));
        }
    }

    /** TP-SL34-965 */
    @Test
    void anNpcWhoseScriptFailsThreeTimesShouldGetItsOwnBehaviourBack() {
        world.objectMgr.eventAiStore.put(ENTRY,
                row(EventAi.EVENT_AGGRO, 0, 0, 0, 0, 0, act(EventAi.ACTION_CAST, BOLT, EventAi.TARGET_HOSTILE, 0)));
        script("""
                creature(60050, { replaces = true,
                  on_aggro = function(self)
                    self:yell("Loop")
                    self:every(1000, 1000, function() while true do end end)
                  end })""");
        Creature c = scripted(5);
        hit(c);
        run(2_500);
        assertEquals(0, casts(c, BOLT));
        assertTrue(p.health() < 500_000, "it still hits, and the world goes on");
        run(1_500);
        assertEquals(1, casts(c, BOLT));
        assertEquals(List.of("Loop"), chat(c));
    }

    /** TP-SL34-966 */
    @Test
    void timersShouldStopWhenTheNpcGoesHomeOrDies() {
        script("""
                creature(60050, {
                  on_aggro = function(self) self:every(1000, 1000, function() self:yell("Tick") end) end,
                  on_evade = function(self) self:say("Home") end,
                  on_death = function(self, killer) self:say("By " .. killer:name()) self:after(100, function() self:say("Ghost") end) end,
                })""");
        Creature c = scripted(5);
        hit(c);
        run(1_100);
        world.combat.evade(c, null);
        run(3_000);
        assertEquals(List.of("Tick", "Home"), chat(c));
        client.clear();
        hit(c);
        run(1_100);
        c.setHealth(1);
        spellKill(c);
        run(3_000);
        assertEquals(List.of("Tick", "By Hero"), chat(c));
    }

    /** TP-SL34-967 */
    @Test
    void killByAScriptedSpellShouldBeReportedOnceAndAfterTheCast() {
        script("""
                creature(60050, {
                  on_aggro = function(self, enemy)
                    self:cast(enemy, 99101)
                    self:yell("Cast done")
                  end,
                  on_kill = function(self, victim) self:yell("Killed " .. victim:name()) end,
                })""");
        Creature c = scripted(5);
        p.setHealth(1);
        hit(c);
        run(1_000);
        assertFalse(p.alive());
        assertEquals(List.of("Cast done", "Killed Hero"), chat(c));
    }

    /** TP-SL34-968 */
    @Test
    void reloadShouldBeForTestersAndAdministratorsOnly() {
        p.gmLevel = 0;
        assertTrue(command(".reload scripts").contains("do not have access"));
    }

    /** What a script writes wrong while it runs is reported with its own line, not one of the server. */
    @Test
    void mistakesInACallShouldNameTheLineOfTheScript() {
        String[][] wrong = {
                {"self:cast(self, 'x')", "one.lua:2: cast: argument 2 must be a whole number from 1"},
                {"self:cast(self, 5555555)", "one.lua:2: cast: there is no spell 5555555"},
                {"self:cast(3, 99101)", "one.lua:2: cast: argument 1 must be a unit"},
                {"self:say('')", "one.lua:2: say: argument 1 must be a text of 1 to 255 characters"},
                {"self.say('x')", "one.lua:2: write a colon before say, as in self:say()"},
                {"self:every(50, 60, print)", "one.lua:2: every: argument 1 must be a whole number from 100 to 86400000"},
                {"self:every(500, 400, print)", "one.lua:2: every: argument 2 must be a whole number from 500 to 86400000"},
                {"self:after(500)", "one.lua:2: after: argument 2 must be a function"},
                {"self:random_enemy{top = true}", "one.lua:2: random_enemy: unknown option top"},
                {"self:fly()", "one.lua:2: attempt to call a nil value (method 'fly')"},
                {"for i = 1, 51 do self:after(100, print) end", "one.lua:2: an NPC can have 50 timers"},
                {"local s = 'x' while true do s = s .. s end", "one.lua:2: "}};
        for (String[] w : wrong) {
            script("creature(60050, { on_emote = function(self, who)\n" + w[0] + "\nend })");
            Creature c = scripted(5);
            assertTrue(logged(() -> wave(c)).contains(w[1]), () -> w[0] + " -> " + logged(() -> wave(c)));
        }
    }

    /** {@code return self:cast(...)} is a tail call, which has no frame of its own. */
    @Test
    void mistakeInATailCallShouldStillNameTheScript() {
        script("creature(60050, { on_emote = function(self) return self:emote('x') end })");
        Creature c = scripted(5);
        String log = logged(() -> wave(c));
        assertTrue(log.contains("one.lua") && log.contains("emote: argument 1 must be a whole number from 0"), log);
    }

    @Test
    void scriptShouldReachNothingOutsideItsNpc() {
        script("""
                local seen = {}
                for _, name in ipairs{"io", "java", "require", "package", "dofile", "loadfile", "debug", "luajava", "__host"} do
                  if _G[name] ~= nil then seen[#seen + 1] = name end
                end
                if os and (os.execute or os.remove or os.exit or os.getenv) then seen[#seen + 1] = "os" end
                creature(60050, { on_emote = function(self, who)
                  self:say("[" .. table.concat(seen, " ") .. "]")
                  for _, name in ipairs{"guid", "by", "getClass", "creature", "toString", "target"} do
                    local ok, member = pcall(function() return who._h[name] end)
                    local called, result = pcall(function() return self._h[name](self._h) end)
                    if ok and member ~= nil or called then self:say("reached " .. name) end
                  end
                  self:say(tostring(getmetatable(self)))
                end })""");
        Creature c = scripted(5);
        wave(c);
        assertEquals(List.of("[]", "false"), chat(c));
    }

    @Test
    void unitsShouldCompareAndGoAwayAsAScriptExpects() {
        script("""
                creature(60050, { on_emote = function(self, who)
                  self:say(tostring(who == self:victim()) .. tostring(self == self:victim()) .. tostring(who:is_player()))
                  self:say(string.format("%.0f %.0f", self:distance(who), self:health_pct()))
                  self:say(tostring(self:random_enemy{ except_top = true }))
                  self.data.who = who
                  self:after(1000, function()
                    self:say(tostring(self.data.who:name()) .. tostring(self:cast(self.data.who, 99101)))
                  end)
                end })""");
        Creature c = scripted(5);
        hit(c);
        wave(c);
        assertEquals(List.of("truefalsetrue", "5 100", "nil"), chat(c));
        c.motion.moveIdle();
        client.clear();
        world.combat.evade(c, null);
        wave(c);
        client.clear();
        Creature other = scripted(5);
        client.clear();
        map.players.remove(p.guid);
        other.npcScript.update(other, 0, new org.tbc.world.world.CreatureCasts(world, map));
        c.npcScript.update(c, 1_000, new org.tbc.world.world.CreatureCasts(world, map));
        map.players.put(p.guid, p);
        assertEquals("", logged(() -> { }), "no mistake for a unit that left");
    }

    /** A name without local stays in its file, and the second file cannot break the first. */
    @Test
    void filesShouldNotShareTheirNames() throws Exception {
        Files.writeString(dir.resolve("a.lua"),
                "word = 'A'\ncreature(60050, { on_emote = function(self) self:say(word) end })");
        script("word = 'B'\n__fire = nil\ncreature = nil");
        Creature c = scripted(5);
        wave(c);
        assertEquals(List.of("A"), chat(c));
    }

    /** The buff lands on the NPC itself, which is again a spell that hits it. */
    @Test
    void eventsThatCauseEachOtherShouldEnd() {
        script("creature(60050, { on_spell_hit = function(self) self:cast(self, 99102) end })");
        Creature c = scripted(5);
        String log = logged(() -> new org.tbc.world.world.CreatureCasts(world, map).cast(c, c, BUFF));
        assertTrue(log.contains("its events keep causing each other"), log);
        assertTrue(casts(c, BUFF) < 40, "casts: " + casts(c, BUFF));
    }

    /** By ScriptName, on top of or instead of the script that is part of the server. */
    @Test
    void scriptShouldReplaceABossByNameAndGiveItBack() {
        script("creature('boss_curator', { replaces = true, on_emote = function(self) self:yell('Mine') end })");
        world.objectMgr.creatures.put(ENTRY, new CreatureTemplate(ENTRY, "Curator", 1, MONSTER, HEALTH, 1, 0,
                "boss_curator", "", 0));
        Creature c = place(ENTRY, 5);
        assertEquals("EventAI", c.ai.aiName());
        wave(c);
        assertTrue(heard(c, "Mine"));
        reload("");
        assertEquals("ScriptedAI", c.ai.aiName());
        assertTrue(c.script != null && c.npcScript == null);
    }

    @Test
    void missingDirectoryShouldBeSaidAndRepaired() throws Exception {
        start("Scripts.Enable = 1\nScripts.Dir = " + dir.resolve("none") + "\n");
        assertTrue(command(".reload scripts").contains("There is no directory"));
        Files.createDirectory(dir.resolve("none"));
        assertTrue(command(".reload scripts").contains("0 kinds of NPC"));
    }

    /** What the script host wrote to the log as an error meanwhile. */
    private static String logged(Runnable body) {
        var logger = (ch.qos.logback.classic.Logger) org.slf4j.LoggerFactory.getLogger(
                org.tbc.world.scripting.ScriptHost.class);
        var lines = new ch.qos.logback.core.read.ListAppender<ch.qos.logback.classic.spi.ILoggingEvent>();
        lines.start();
        logger.addAppender(lines);
        try {
            body.run();
        } finally {
            logger.detachAppender(lines);
        }
        return lines.list.stream().filter(e -> e.getLevel() == ch.qos.logback.classic.Level.ERROR)
                .map(ch.qos.logback.classic.spi.ILoggingEvent::getFormattedMessage)
                .collect(java.util.stream.Collectors.joining("\n"));
    }

    /** TP-SL34-970 */
    @Test
    void casterShouldKeepItsDistanceWhileItsSpellWorksAndTheScriptIsThere() {
        String caster = """
                creature(60050, { on_aggro = function(self)
                  self:fight_from(40, {99101})
                  self:every(1000, 1000, function() return self:cast(self:victim(), 99101) end)
                end })""";
        script(caster);
        Creature c = scripted(20);
        world.engage(c, p);
        run(5_000);
        assertTrue(casts(c, BOLT) >= 3);
        assertTrue(c.distance2d(p) > 18, "it stays: " + c.distance2d(p));
        reload("");
        run(10_000);
        assertTrue(c.distance2d(p) < 6, "an ordinary NPC again: " + c.distance2d(p));

        reload(caster);
        world.combat.evade(c, null);
        run(20_000);
        world.spells.rules.npc.put(BOLT,
                new NpcSpellRules.Row(0f, 0, NpcSpellRules.PREVENTED_BY_SILENCE, 0, false, 0, false));
        c.setInt(UpdateFields.UNIT_FIELD_FLAGS, c.getInt(UpdateFields.UNIT_FIELD_FLAGS) | Unit.UNIT_FLAG_SILENCED);
        world.engage(c, p);
        run(11_500);
        assertTrue(c.distance2d(p) < 6, "silenced it comes over: " + c.distance2d(p));
    }

    /** The shipped test NPC, exactly as it is in the repository. */
    @Test
    void makasgarShouldGreetFightAndDie() throws Exception {
        spell(9532, SpellEngine.EFFECT_SCHOOL_DAMAGE, 0, 20);
        script(Files.readString(Path.of("..", "content", "scripts", "makasgar.lua")));
        Creature c = scripted(13157, 5);
        wave(c);
        assertEquals(List.of("Makasgar see you, Hero. Come closer, mon."), chat(c));
        assertEquals(List.of(EMOTE_WAVE), gestures(c.guid));
        client.clear();
        hit(c);
        run(15_000);
        assertEquals(List.of("You be sorry you came to my island!"), chat(c));
        assertTrue(casts(c, 9532) >= 2 && casts(c, 9532) <= 3, "bolts: " + casts(c, 9532));
        client.clear();
        c.setHealth(c.maxHealth() / 3);
        run(2_000);
        assertEquals(List.of("Makasgar not done with you yet!"), chat(c));
        client.clear();
        c.setHealth(1);
        spellKill(c);
        assertEquals(List.of("The spirits... they laughing..."), chat(c));
    }

    private void script(String source) {
        write(source);
        start("Scripts.Enable = 1\nScripts.Dir = " + dir + "\n");
    }

    private void start(String settings) {
        try {
            Path conf = dir.resolve("world.conf");
            Files.writeString(conf, settings);
            world.scripts.host.start(world, Conf.load(conf, null));
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private String reload(String source) {
        write(source);
        return command(".reload scripts");
    }

    private String command(String line) {
        client.clear();
        client.say(world, line);
        String answer = new String(client.payload(Opcodes.SMSG_MESSAGECHAT), StandardCharsets.UTF_8);
        client.clear();
        return answer;
    }

    private void wave(Creature c) {
        WowBuffer b = new WowBuffer(16);
        b.putU32(WAVE);
        b.putU32(0);
        b.putU64(c.guid);
        client.handle(world, Opcodes.CMSG_TEXT_EMOTE, b.array());
    }

    private void write(String source) {
        try {
            Files.writeString(dir.resolve("one.lua"), source);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    private Creature scripted(float away) {
        return scripted(ENTRY, away);
    }

    private Creature scripted(int entry, float away) {
        world.objectMgr.creatures.put(entry, new CreatureTemplate(entry, "Actor", 1, MONSTER, HEALTH, 1, 0,
                "EventAI", "", 0));
        Creature c = place(entry, away);
        c.extraFlags |= Creature.CREATURE_EXTRA_FLAG_NO_AGGRO_ON_SIGHT; // fights only when the test says so
        return c;
    }

    private void spellKill(Creature c) {
        c.setHealth(0);
        world.onCreatureKilledBySpell(p, c);
    }

    private boolean heard(Creature c, String line) {
        return chat(c).contains(line);
    }

    /** What this creature said and yelled, in order. */
    private List<String> chat(Creature c) {
        return packets(Opcodes.SMSG_MESSAGECHAT).stream().filter(b -> b[0] == 0x0C || b[0] == 0x0E)
                .map(b -> text(b)).toList();
    }

    /** SMSG_MESSAGECHAT of a monster: type, language, sender, 4 zero bytes, name, target, text, tag. */
    private static String text(byte[] packet) {
        WowBuffer b = new WowBuffer(packet);
        b.getU8();
        b.getU32();
        b.getU64();
        b.getU32();
        int name = b.getU32();
        for (int i = 0; i < name; i++) {
            b.getU8();
        }
        b.getU64();
        int length = b.getU32();
        byte[] line = new byte[length - 1];
        for (int i = 0; i < line.length; i++) {
            line[i] = (byte) b.getU8();
        }
        return new String(line, StandardCharsets.UTF_8);
    }
}
