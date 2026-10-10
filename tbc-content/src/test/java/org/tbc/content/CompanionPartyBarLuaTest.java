package org.tbc.content;

import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanionPartyBarLuaTest {
    private static final Pattern FOUR_ARGUMENT_SET_TEXTURE =
            Pattern.compile("SetTexture\\([^\\r\\n,]+,[^\\r\\n,]+,[^\\r\\n,]+,[^\\r\\n,)]+\\)");

    @Test
    void companionPartyBarWhenLoadedByTbcClientShouldUseCompatibleTextureApi() throws Exception {
        String lua = Files.readString(addonLua());

        assertFalse(FOUR_ARGUMENT_SET_TEXTURE.matcher(lua).find(),
                "TBC 2.4.3 SetTexture accepts RGB only; alpha must use SetAlpha");
        assertTrue(lua.indexOf("CompanionPartyBarDB = CompanionPartyBarDB or {}")
                        < lua.indexOf("CreateFrame("),
                "SavedVariables must initialize before frame construction");
    }

    @Test
    void companionPartyBarWhenInitialEnableIsMissedShouldRetryAndExposeSyncStatus() throws Exception {
        String lua = Files.readString(addonLua());

        assertFalse(lua.contains("strsplit("), "parse all ten slots without relying on vararg strsplit");
        assertTrue(lua.contains("local function splitState(message)"));
        assertTrue(lua.contains("requestState()") && lua.contains("syncElapsed"),
                "inactive OnUpdate must retry the state request");
        assertTrue(lua.contains("command == \"status\""));
        assertTrue(lua.contains("CompanionPartyBarDB.lastState"));
    }

    @Test
    void companionPartyBarWhenActiveShouldForceFrameOnScreenAboveStockUi() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("bar:SetClampedToScreen(true)"));
        assertTrue(lua.contains("bar:SetFrameStrata(\"HIGH\")"));
        assertTrue(lua.contains("bar:SetAlpha(1)"));
        assertTrue(lua.contains("command == \"show\""));
        assertTrue(lua.contains("bar:SetPoint(\"TOPLEFT\", UIParent, \"TOPLEFT\""));
    }

    @Test
    void companionPartyBarButtonsShouldRenderAboveBarWithVisibleLabels() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("button:SetFrameLevel(bar:GetFrameLevel() + 2)"));
        assertTrue(lua.contains("buttonBackground:SetTexture(0.12, 0.12, 0.12)"));
        assertTrue(lua.contains("label:SetPoint(\"CENTER\", button, \"CENTER\""));
        assertTrue(lua.contains("label:SetTextColor(1, 1, 1)"));
        assertTrue(lua.contains("button:Show()"));
    }

    @Test
    void companionPartyBarWhenBuildingButtonsShouldUseLua51MathAndReportBuildErrors() throws Exception {
        String lua = Files.readString(addonLua());

        assertFalse(lua.contains("math.mod("), "Lua 5.1 (WoW 2.x) has no math.mod; use %");
        assertTrue(lua.contains("CompanionPartyBarDB.buildError"));
        assertTrue(lua.contains("CompanionPartyBarDB.buttonsBuilt"));
    }

    @Test
    void companionPartyBarWhenSpellSlotRightClickedShouldToggleAutocastAndHighlightEdge() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("\"RightButtonUp\""));
        assertTrue(lua.contains("\"Autocast;\""));
        assertTrue(lua.contains("border:SetVertexColor(1, 0.82, 0)"));
    }

    @Test
    void companionPartyBarWhenActiveShouldExposeTradeButton() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("send(\"Trade\")") || lua.contains("sendTrade()"));
        assertTrue(lua.contains("SetText(\"Trade\")"));
        assertTrue(lua.contains("ADDON .. \"Trade\""));
    }

    @Test
    void companionPartyBarTradeShouldUseAddonDepositUiNotStockTradeFrame() throws Exception {
        String lua = Files.readString(addonLua());

        assertFalse(lua.contains("ShowUIPanel(TradeFrame)"),
                "companion deposit must not open stock TradeFrame (offline alt crash/cancel)");
        assertTrue(lua.contains("TradeUI;"));
        assertTrue(lua.contains("send(\"TradeAccept\")"));
        assertTrue(lua.contains("GiveItem;"));
        assertTrue(lua.contains("GiveGold;"));
        assertTrue(lua.contains("ADDON .. \"TradeFrame\""));
        assertTrue(lua.contains("Companion deposit"));
    }

    @Test
    void companionPartyBarDepositShouldExposeTenSlotsWithDragShiftClear() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("DEPOSIT_SLOTS = 10") || lua.contains("local DEPOSIT_SLOTS = 10"));
        assertTrue(lua.contains("TradeSlot;"));
        assertTrue(lua.contains("GiveClear;"));
        assertTrue(lua.contains("clearTradeSlots"));
        assertTrue(lua.contains("OnReceiveDrag"));
        assertTrue(lua.contains("findLockedContainerItem"));
        assertTrue(lua.contains("IsShiftKeyDown"));
        assertTrue(lua.contains("ADDON .. \"TradeSlot\""));
    }

    @Test
    void companionPartyBarWhenTradeDoneShouldMatchFullPrefixSoSlotsClear() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("string.sub(message, 1, 10) == \"TradeDone;\""),
                "TradeDone; is 10 chars; shorter prefix never clears deposit slots after Accept");
        assertTrue(lua.contains("handleTradeDone") && lua.contains("clearTradeSlots()"));
    }

    @Test
    void companionPartyBarWhenIdleShouldExposeSummonMenuWithPortraitAndDismiss() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("SetText(\"Summon\")"));
        assertTrue(lua.contains("SetText(\"Dismiss\")"));
        assertTrue(lua.contains("send(\"Summon;\""));
        assertTrue(lua.contains("send(\"Dismiss\")") || lua.contains("sendDismiss()"));
        assertTrue(lua.contains("send(\"Roster\")") || lua.contains("requestRoster()"));
        assertTrue(lua.contains("TemporaryPortrait-"));
        assertTrue(lua.contains("handleRoster"));
        assertTrue(lua.contains("ADDON .. \"Roster\""));
    }

    @Test
    void companionPartyBarRosterShouldStayOpenThroughIdleStateSync() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("Do not hideRoster here")
                        || lua.contains("must not close an open summon menu"),
                "deactivate must not close an open roster on State;0 sync");
        assertTrue(lua.contains("not rosterIsOpen()") || lua.contains("rosterIsOpen()"),
                "OnUpdate must skip enable spam while roster is open");
        assertTrue(lua.contains("SetPoint(\"TOPRIGHT\", summonButton, \"BOTTOMRIGHT\"")
                        || lua.contains("TOPRIGHT\", summonButton"),
                "roster must hang under Summon for a continuous mouse path");
        assertTrue(lua.contains("EnableMouse(true)"));
        assertTrue(lua.contains("ROSTER_WIDTH") || lua.contains("SetWidth(220)"));
    }

    private static Path addonLua() {
        Path lua = Path.of(System.getProperty("user.dir"))
                .resolve("../content/addons/CompanionPartyBar/CompanionPartyBar.lua")
                .normalize();
        if (!Files.isRegularFile(lua)) {
            lua = Path.of("d:/projecten/wow/tbc-server/content/addons/CompanionPartyBar/CompanionPartyBar.lua");
        }
        assertTrue(Files.isRegularFile(lua), "missing " + lua.toAbsolutePath());
        return lua;
    }
}
