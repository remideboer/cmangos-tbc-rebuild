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

    /**
     * TargetFrame_OnEvent calls UnitFrame_OnEvent and only then hides itself. A function that an add-on replaced taints
     * that call, and in combat the client refuses the Hide: the frame of a killed target stays with its last health.
     */
    @Test
    void sharedUnitFrameFunctionsShouldBeHookedAndNeverReplaced() throws Exception {
        String lua = Files.readString(addonLua());

        assertFalse(Pattern.compile("(?m)^\\s*(function\\s+)?(Unit|Target|Player)Frame_\\w+\\s*(=[^=]|\\()").matcher(lua).find());
        assertTrue(lua.contains("hooksecurefunc(\"UnitFrame_OnEvent\""));
        assertTrue(lua.contains("hooksecurefunc(\"UnitFrame_Update\""));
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
        assertTrue(lua.contains("PlayerPortrait"), "portraits hang under the player portrait");
        assertTrue(lua.contains("bar:SetPoint(\"TOPLEFT\", PlayerPortrait, \"BOTTOMLEFT\", 16, -2)"));
    }

    @Test
    void companionPartyBarPortraitsShouldSitUnderThePlayerFrame() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("PORTRAIT_SIZE = 28") || lua.contains("local PORTRAIT_SIZE = 28"));
        assertTrue(lua.contains("SetFrameLevel(bar:GetFrameLevel() + 2)"));
        assertTrue(lua.contains("row.button:Show()"));
        assertTrue(lua.contains("openCommandMenu"));
        assertTrue(lua.contains("\"RightButton\""));
        assertTrue(lua.contains("/targetexact "));
        assertTrue(lua.contains("Ability_Physical_Taunt")
                        && lua.contains("Spell_Nature_TimeStop")
                        && lua.contains("Ability_Racial_BloodRage"),
                "command icons must be the 8606 pet-bar textures");
        assertFalse(lua.contains("Ability_Hunter_Pet_Assist"),
                "WotLK pet-assist icon is not in the 8606 client");
        assertTrue(lua.contains("commandState") && lua.contains("reactState"),
                "the active follow/attack/stay and react mode must check in the menu");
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

        assertTrue(lua.contains("\"RightButton\""));
        assertTrue(lua.contains("\"Autocast;\""));
        assertTrue(lua.contains("IsShiftKeyDown"));
    }

    @Test
    void companionPartyBarWhenActiveShouldShowHealthManaRageFocusStatusBars() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("Vitals;"), "must handle CompanionBar Vitals addon messages");
        assertTrue(lua.contains("handleVitals"));
        assertTrue(lua.contains("VITAL_ORDER")
                        && lua.indexOf("\"health\"") < lua.indexOf("\"mana\"")
                        && lua.indexOf("\"mana\"") < lua.indexOf("\"rage\"")
                        && lua.indexOf("\"rage\"") < lua.indexOf("\"focus\"")
                        && lua.indexOf("\"focus\"") < lua.indexOf("\"xp\""),
                "bars must be ordered health, mana, rage, focus, xp");
        assertTrue(lua.contains("vitalValues"));
        assertTrue(lua.contains("portraitTooltip") || lua.contains("GameTooltip:AddLine"));
        assertTrue(lua.contains("fields[11]") && lua.contains("fields[12]") && lua.contains("fields[13]"),
                "handleVitals must parse level/xp/nextXp after power pairs");
        assertTrue(lua.contains(" Lv ") || lua.contains("\" Lv \""),
                "tooltip must show companion level");
        assertFalse(lua.contains("CreateFrame(\"StatusBar\""),
                "vitals stay on the tooltip, not a status-bar stack");
    }

    @Test
    void companionPartyBarWhenActiveShouldExposeTradeButton() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("sendTrade") || lua.contains("Trade;"),
                "trade must send slotted Trade;<slot>");
        assertTrue(lua.contains("\"Trade\""));
        assertTrue(lua.contains("ADDON .. \"TradeFrame\""));
    }

    /** TP-SL34-1220 */
    @Test
    void companionPartyBarWhenActiveShouldExposeWearUpgrades() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("addMenuButton(\"Wear upgrades\""));
        assertTrue(lua.contains("\"WearUpgrades;\" .. tostring(row.index)"));
    }

    @Test
    void companionPartyBarWhenActiveShouldExposeTankHealerDpsRoleButtons() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("sendRole") || lua.contains("Role;"),
                "role must send Role;<slot>;TANK|HEALER|DPS");
        assertTrue(lua.contains("ROLE_CYCLE") && lua.contains("TANK")
                && lua.contains("HEALER") && lua.contains("DPS"));
        assertTrue(lua.contains("ROLE_LABEL"), "Tank/Heal/DPS are menu lines on the portrait");
        assertTrue(lua.contains("handleRole"));
        assertTrue(lua.contains("openCommandMenu"));
        assertFalse(lua.contains("nextRole("), "role cycle helper must not remain — options are always visible");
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
        assertTrue(lua.contains("findCursorItem"));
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

        assertTrue(lua.contains("\"Summon\""));
        assertTrue(lua.contains("\"Dismiss\""));
        assertTrue(lua.contains("Summon;") && lua.contains("rosterCompanionSlot"),
                "summon must send slotted Summon;<slot>;name");
        assertTrue(lua.contains("sendDismiss") || lua.contains("Dismiss;"));
        assertTrue(lua.contains("send(\"Roster\")") || lua.contains("requestRoster()"));
        assertTrue(lua.contains("TemporaryPortrait-"));
        assertTrue(lua.contains("handleRoster"));
        assertTrue(lua.contains("ADDON .. \"Roster\""));
        assertTrue(lua.contains("NUM_COMPANIONS = 9"), "portraits must support a raid of ten");
        assertTrue(lua.contains("\"Slots;\"") && lua.contains("for i = 1, openPlaces do"),
                "the summon circle only shows for a place that the server has open");
        assertTrue(lua.contains("Raid;1") && lua.contains("Raid;0"));
        assertTrue(lua.contains("createPortrait"),
                "each companion is a portrait under the player frame");
    }

    @Test
    void companionPartyBarWhenOutShouldOfferGroupCommands() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("\"Center on me\""));
        assertTrue(lua.contains("\"Stop attacking\""));
        assertTrue(lua.contains("\"Dismiss all\""));
        assertTrue(lua.contains("send(\"Center\")"));
        assertTrue(lua.contains("send(\"StopAttack\")"));
        assertTrue(lua.contains("send(\"DismissAll\")"));
    }

    @Test
    void companionPartyBarWhenOutShouldOfferSavedParty() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("\"Save party\""));
        assertTrue(lua.contains("\"Summon party\""));
        assertTrue(lua.contains("send(\"SaveParty\")"));
        assertTrue(lua.contains("send(\"SummonParty\")"));
    }

    @Test
    void companionPartyBarWhenOutShouldHideStockPetFrame() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("PetFrame:Hide()"));
        assertTrue(lua.contains("hooksecurefunc(\"PetFrame_Update\""));
    }

    @Test
    void companionPartyBarRosterShouldStayOpenThroughIdleStateSync() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("Do not hideRoster here")
                        || lua.contains("must not close an open summon menu"),
                "deactivate must not close an open roster on State idle sync");
        assertTrue(lua.contains("not rosterIsOpen()") || lua.contains("rosterIsOpen()"),
                "OnUpdate must skip enable spam while roster is open");
        assertTrue(lua.contains("TOPRIGHT") && lua.contains("BOTTOMRIGHT"),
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
