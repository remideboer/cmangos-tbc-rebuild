package org.tbc.content;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.luava.runtime.LuaState;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The add-on itself, run in a client of a few lines: what it sends when the player drops an item on a companion. */
class CompanionPartyBarDropTest {
    private final LuaState lua = new LuaState();

    @BeforeEach
    void loadWithTwoCompanions() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/addons/fake-client.lua")) {
            lua.eval(new String(in.readAllBytes(), StandardCharsets.UTF_8), "@fake-client.lua");
        }
        Path addon = Path.of(System.getProperty("user.dir"))
                .resolve("../content/addons/CompanionPartyBar/CompanionPartyBar.lua").normalize();
        lua.eval(Files.readString(addon), "@CompanionPartyBar.lua");
        lua.eval("""
                receive("Slots;4;0")
                local bar = string.rep(";0,0", 10)
                receive("State;1;1;Alt" .. bar .. ";1;1;1;0")
                receive("State;2;1;Bruin" .. bar .. ";1;1;4;0")
                units.player = { name = "Hero", player = true }
                units.companion = { name = "Bruin" }
                put(0, 1, "sword") put(0, 2, "sword") put(2, 3, "cloth")
                """);
    }

    @AfterEach
    void close() {
        lua.close();
    }

    @Test
    void draggedOntoThePortrait() {
        lua.eval("PickupContainerItem(0, 1) fire(CompanionPartyBarPortrait1, 'OnReceiveDrag')");
        assertSent("Give;1;0;23;0");
        assertEquals("nil", lua.eval("return tostring(CursorHasItem())").toLuaString());
    }

    @Test
    void draggedOntoTheButtonOverThePortrait() {
        // The press is in the bag and the release above the portrait, so the button hears no press of its own.
        lua.eval("PickupContainerItem(0, 1) fire(CompanionPartyBarTarget2, 'OnReceiveDrag')");
        assertSent("Give;2;0;23;0");
        assertEquals("nil", lua.eval("return tostring(CursorHasItem())").toLuaString());
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertEquals("target Bruin", lua.eval("return sent[#sent]").toLuaString());
    }

    @Test
    void clickedOntoThePortraitShouldGiveAndNotTarget() {
        lua.eval("PickupContainerItem(2, 3) clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertSent("Give;2;20;2;0");
        assertEquals("Give;2;20;2;0", lua.eval("return sent[#sent]").toLuaString());
    }

    @Test
    void clickOnThePortraitWithoutAnItemShouldStillTarget() {
        lua.eval("PickupContainerItem(2, 3) clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertEquals("target Bruin", lua.eval("return sent[#sent]").toLuaString());
    }

    @Test
    void anItemGivenWithoutAWholeClickShouldNotStopTheNextOne() {
        lua.eval("PickupContainerItem(2, 3) fire(CompanionPartyBarTarget2, 'OnMouseDown', 'LeftButton')");
        assertSent("Give;2;20;2;0");
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertEquals("target Bruin", lua.eval("return sent[#sent]").toLuaString());
    }

    @Test
    void anItemGivenWithoutAWholeClickShouldNotStopTheSelectionInAFight() {
        lua.eval("PickupContainerItem(2, 3) fire(CompanionPartyBarTarget2, 'OnMouseDown', 'LeftButton')");
        lua.eval("fire(frames.CompanionPartyBarEvents, 'OnEvent', 'PLAYER_REGEN_DISABLED')");
        assertEquals("macro", lua.eval("return CompanionPartyBarTarget2:GetAttribute('type1')").toLuaString());
    }

    @Test
    void draggedOntoTheCompanionInTheWorld() {
        lua.eval("PickupContainerItem(0, 1) units.mouseover = units.companion fire(WorldFrame, 'OnReceiveDrag')");
        assertSent("Give;2;0;23;0");
    }

    @Test
    void clickedOntoTheCompanionInTheWorld() {
        lua.eval("""
                PickupContainerItem(0, 1) units.mouseover = units.companion
                fire(WorldFrame, 'OnMouseDown', 'LeftButton') now = 0.2 fire(WorldFrame, 'OnMouseUp', 'LeftButton')
                """);
        assertSent("Give;2;0;23;0");
    }

    @Test
    void turningTheCameraShouldKeepTheItem() {
        lua.eval("""
                PickupContainerItem(0, 1) units.mouseover = units.companion
                fire(WorldFrame, 'OnMouseDown', 'LeftButton') now = 2 fire(WorldFrame, 'OnMouseUp', 'LeftButton')
                """);
        assertSent("");
        assertEquals("1", lua.eval("return tostring(CursorHasItem())").toLuaString());
    }

    @Test
    void droppedOnTheTargetFrame() {
        lua.eval("PickupContainerItem(0, 1) units.target = units.companion DropItemOnUnit('target')");
        assertSent("Give;2;0;23;0");
    }

    @Test
    void droppedOnSomebodyElseShouldStayTheBusinessOfTheClient() {
        lua.eval("""
                PickupContainerItem(0, 1)
                units.target = { name = "Hogger" } DropItemOnUnit('target')
                units.target = { name = "Bruin", player = true } DropItemOnUnit('target')
                fire(WorldFrame, 'OnReceiveDrag')
                """);
        assertSent("");
        assertEquals("1", lua.eval("return tostring(CursorHasItem())").toLuaString());
    }

    @Test
    void splitStackShouldGoAsThatPartAndAWholeStackAfterItWhole() {
        lua.eval("SplitContainerItem(2, 3, 5) fire(CompanionPartyBarPortrait1, 'OnReceiveDrag')");
        lua.eval("PickupContainerItem(2, 3) fire(CompanionPartyBarPortrait1, 'OnReceiveDrag')");
        assertSent("Give;1;20;2;5 Give;1;20;2;0");
    }

    @Test
    void anotherLockedItemShouldNotBeTakenForTheOneOnTheCursor() {
        lua.eval("lock(0, 1) PickupContainerItem(2, 3) fire(CompanionPartyBarPortrait1, 'OnReceiveDrag')");
        assertSent("Give;1;20;2;0");
    }

    @Test
    void tradeWindowShouldOfferTheItemInACarriedBagAndNotTheBag() {
        lua.eval("PickupContainerItem(2, 3) fire(CompanionPartyBarTradeSlot4, 'OnReceiveDrag')");
        assertSent("GiveItem;20;2;4");
    }

    /** TP-COMP-033 */
    @Test
    void giftThatArrivedShouldBeInTheChatOnce() {
        lua.eval("chat = {} PickupContainerItem(0, 1) fire(CompanionPartyBarPortrait1, 'OnReceiveDrag')");
        assertChat("");
        lua.eval("receive('Given;0;23;1') receive('Given;0;23;1')");
        assertChat("Traded sword with Alt.");
    }

    /** TP-COMP-033 */
    @Test
    void giftOfAStackShouldTellHowMany() {
        lua.eval("chat = {} SplitContainerItem(2, 3, 5) fire(CompanionPartyBarPortrait2, 'OnReceiveDrag')");
        lua.eval("receive('Given;20;2;5')");
        assertChat("Traded clothx5 with Bruin.");
    }

    private void assertChat(String lines) {
        assertEquals(lines, lua.eval("return table.concat(chat, ' ')").toLuaString());
    }

    private void assertSent(String gives) {
        assertEquals(gives, lua.eval("return gives()").toLuaString());
    }
}
