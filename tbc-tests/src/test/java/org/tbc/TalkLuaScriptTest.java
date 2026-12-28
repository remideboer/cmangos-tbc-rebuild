package org.tbc;

import org.junit.jupiter.api.Test;
import org.tbc.common.WowBuffer;
import org.tbc.world.content.Content;
import org.tbc.world.entity.Creature;
import org.tbc.world.net.wow8606.UpdateFields;
import org.tbc.world.net.wow8606.Opcodes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** docs/features/lua-scripts.md: conversations with an NPC that a script leads (TP-SL34-1046 to 1050). */
class TalkLuaScriptTest extends LuaScriptFixture {
    private static final int FRIENDLY = 35;

    private static final String TWO_PAGES = """
            creature(60050, {
              on_gossip = function(self, player)
                self:talk(player, "Hello " .. player:name(), {
                  { "Tell me more.", function()
                    self:talk(player, "This is all.", { { "Goodbye.", function() self:say("Farewell") end } })
                  end },
                  { "Never mind.", function() end },
                })
              end,
            })""";

    /** What the window of the client shows. */
    private record Page(long npc, int menu, int text, List<String> options, int quests) {
    }

    /** TP-SL34-1046 */
    @Test
    void playerShouldWalkThroughAConversation() {
        script(TWO_PAGES);
        Creature c = scripted(3);
        Page first = hello(c);
        assertEquals(c.guid, first.npc());
        assertEquals("Hello Hero", textOf(first));
        assertEquals(List.of("Tell me more.", "Never mind."), first.options());

        Page second = page(() -> pick(c, first, 0));
        assertEquals("This is all.", textOf(second));
        assertEquals(List.of("Goodbye."), second.options());
        assertEquals(0, closed(), "the window stays open for the next page");

        pick(c, second, 0);
        assertTrue(heard(c, "Farewell"));
        assertEquals(1, closed());
        assertEquals(0, packets(Opcodes.SMSG_GOSSIP_MESSAGE).size());
    }

    /** TP-SL34-1047 */
    @Test
    void staleOrDistantPicksShouldDoNothing() {
        script(TWO_PAGES);
        Creature c = scripted(3);
        Page first = hello(c);
        Page second = page(() -> pick(c, first, 0));
        client.clear();
        pick(c, first, 0);
        pick(c, second, 7);
        assertEquals(0, packets(Opcodes.SMSG_GOSSIP_MESSAGE).size(), "a page that is gone, an option that is not there");

        p.x += 60;
        pick(c, second, 0);
        assertEquals(List.of(), chat(c), "too far away");
        p.x -= 60;
        pick(c, second, 0);
        assertEquals(List.of("Farewell"), chat(c));
        pick(c, second, 0);
        assertEquals(List.of("Farewell"), chat(c), "an option counts once");
    }

    /** TP-SL34-1048 */
    @Test
    void withoutAPageOfTheScriptTheStandardMenuShouldOpen() {
        script("creature(60050, { on_gossip = function(self, player) if player:level() > 10 then self:talk(player, 'x') end end })");
        Creature c = scripted(3);
        assertTrue(hello(c).menu() < 0x4000_0000);

        reload("creature(60050, { on_gossip = function(self, player) self:talk(player, 'x', { { 'No function' } }) end })");
        String error = logged(() -> assertTrue(hello(c).menu() < 0x4000_0000, "also after a mistake"));
        assertTrue(error.contains("one.lua:1") && error.contains("options"), error);
    }

    /** TP-SL34-1049: the client asks for a text once and keeps it on disk under its number. */
    @Test
    void anotherTextShouldHaveAnotherNumber() {
        String script = "creature(60050, { on_gossip = function(self, player) self:talk(player, '%s') end })";
        script(script.formatted("Old"));
        Creature c = scripted(3);
        Page old = hello(c);
        assertEquals(List.of(), old.options());
        assertEquals(old.text(), hello(c).text());

        reload(script.formatted("New"));
        Page changed = hello(c);
        assertNotEquals(old.text(), changed.text());
        assertEquals("New", textOf(changed));
    }

    /** TP-SL34-1050: content/scripts/shav_cutiss.lua. */
    @Test
    void theBarberShouldTalkAndTrim() throws Exception {
        script(Files.readString(Path.of("../content/scripts/shav_cutiss.lua")));
        Creature c = scripted(190_012, 3);
        Page welcome = hello(c);
        assertEquals(List.of("A trim, please.", "What would suit me?", "Not today."), welcome.options());
        Page advice = page(() -> pick(c, welcome, 1));
        assertTrue(textOf(advice).startsWith("You are young"));
        Page again = page(() -> pick(c, advice, 0));
        assertEquals(welcome.text(), again.text());
        pick(c, again, 0);
        assertEquals(List.of("There. You look splendid, Hero."), chat(c));
        assertEquals(1, closed());
    }

    /** Somebody to talk to. */
    @Override
    Creature scripted(int entry, float away) {
        Creature c = super.scripted(entry, away);
        c.setInt(UpdateFields.UNIT_FIELD_FACTIONTEMPLATE, FRIENDLY);
        c.npcFlags = Content.UNIT_NPC_FLAG_GOSSIP;
        return c;
    }

    private Page hello(Creature c) {
        WowBuffer b = new WowBuffer(8);
        b.putU64(c.guid);
        return page(() -> client.handle(world, Opcodes.CMSG_GOSSIP_HELLO, b.array()));
    }

    private void pick(Creature c, Page page, int option) {
        WowBuffer b = new WowBuffer(16);
        b.putU64(c.guid);
        b.putU32(page.menu());
        b.putU32(option);
        client.handle(world, Opcodes.CMSG_GOSSIP_SELECT_OPTION, b.array());
    }

    private int closed() {
        return packets(Opcodes.SMSG_GOSSIP_COMPLETE).size();
    }

    /** The one page that {@code body} opens; earlier packets are forgotten. */
    private Page page(Runnable body) {
        client.clear();
        body.run();
        List<byte[]> sent = packets(Opcodes.SMSG_GOSSIP_MESSAGE);
        assertEquals(1, sent.size(), "one page");
        WowBuffer b = new WowBuffer(sent.get(0));
        long npc = b.getU64();
        int menu = b.getU32();
        int text = b.getU32();
        int count = b.getU32();
        List<String> options = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            assertEquals(i, b.getU32());
            b.getU8();
            b.getU8();
            b.getU32();
            options.add(b.getCString());
            b.getCString();
        }
        Page page = new Page(npc, menu, text, options, b.getU32());
        assertEquals(0, b.remaining());
        client.clear();
        return page;
    }

    /** CMSG_NPC_TEXT_QUERY, as the client does for a number that it does not know. */
    private String textOf(Page page) {
        WowBuffer b = new WowBuffer(12);
        b.putU32(page.text());
        b.putU64(page.npc());
        client.clear();
        client.handle(world, Opcodes.CMSG_NPC_TEXT_QUERY, b.array());
        WowBuffer answer = new WowBuffer(client.payload(Opcodes.SMSG_NPC_TEXT_UPDATE));
        assertEquals(page.text(), answer.getU32());
        answer.getU32();
        String text = answer.getCString();
        client.clear();
        return text;
    }
}
