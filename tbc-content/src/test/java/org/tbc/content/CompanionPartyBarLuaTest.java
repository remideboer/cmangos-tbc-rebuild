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
    void companionPartyBarButtonsShouldMatchPetBarSquareSizeBesideVitals() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("SetFrameLevel(row.frame:GetFrameLevel() + 2)")
                        || lua.contains("SetFrameLevel(bar:GetFrameLevel() + 2)"),
                "action buttons must sit above the companion row/bar");
        assertTrue(lua.contains("buttonBackground:SetTexture(0.12, 0.12, 0.12)"));
        assertTrue(lua.contains("BUTTON_SIZE = 30") || lua.contains("local BUTTON_SIZE = 30"),
                "buttons must match PetActionButton 30×30 square");
        assertTrue(lua.contains("ACTION_LEFT") || lua.contains("VITAL_WIDTH"),
                "vitals left + action grid right to reduce row height");
        assertTrue(lua.contains("label:Hide()") || lua.contains("button.label:Hide()"),
                "icon-only squares like the stock pet bar");
        assertTrue(lua.contains("button:Show()"));
        assertTrue(lua.contains("Ability_Physical_Taunt")
                        && lua.contains("Spell_Nature_TimeStop")
                        && lua.contains("Ability_Racial_BloodRage"),
                "command icons must be the 8606 pet-bar textures");
        assertFalse(lua.contains("Ability_Hunter_Pet_Assist"),
                "WotLK pet-assist icon is not in the 8606 client");
        assertTrue(lua.contains("slotShown"), "empty spell slots must not keep a grid cell");
        assertTrue(lua.contains("headerRight"), "frame width follows the header, not a fixed plate");
        assertTrue(lua.contains("CheckButtonHilight") && lua.contains("commandState")
                        && lua.contains("reactState"),
                "the active follow/attack/stay and react mode must check like the stock pet bar");
        assertTrue(lua.contains("vitalMax"), "power bars with no pool must stay hidden");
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
        assertTrue(lua.contains("CreateFrame(\"StatusBar\""));
        assertTrue(lua.contains("Vital_health") || lua.contains("vitals[kind]"));
        assertTrue(lua.contains("fields[11]") && lua.contains("fields[12]") && lua.contains("fields[13]"),
                "handleVitals must parse level/xp/nextXp after power pairs");
        assertTrue(lua.contains(" Lv ") || lua.contains("\" Lv \""),
                "active row name must show companion level");
        assertTrue(lua.contains("0.58") || lua.contains("kind == \"xp\""),
                "xp bar needs purple tint");
    }

    @Test
    void companionPartyBarWhenActiveShouldExposeTradeButton() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("sendTrade") || lua.contains("Trade;"),
                "trade must send slotted Trade;<slot>");
        assertTrue(lua.contains("SetText(\"Trade\")"));
        assertTrue(lua.contains("ADDON .. \"Trade\""));
    }

    @Test
    void companionPartyBarWhenActiveShouldExposeTankHealerDpsRoleButtons() throws Exception {
        String lua = Files.readString(addonLua());

        assertTrue(lua.contains("sendRole") || lua.contains("Role;"),
                "role must send Role;<slot>;TANK|HEALER|DPS");
        assertTrue(lua.contains("ROLE_CYCLE") && lua.contains("TANK")
                && lua.contains("HEALER") && lua.contains("DPS"));
        assertTrue(lua.contains("roleBtns"), "Tank/Heal/DPS must be three visible buttons, not one cycle");
        assertTrue(lua.contains("refreshRoleButtons"));
        assertTrue(lua.contains("ROLE_LEFT") && lua.contains("NAME_MAX_W"),
                "roles must sit left of Trade chrome with a capped name width");
        assertTrue(lua.contains("TOPLEFT\", frame, \"TOPLEFT\", ROLE_LEFT"),
                "first role button anchors TOPLEFT so Tank/Heal are not clipped under Trade");
        assertTrue(lua.contains("handleRole"));
        assertTrue(lua.contains("ADDON .. \"Role\""));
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
        assertTrue(lua.contains("Summon;") && lua.contains("rosterCompanionSlot"),
                "summon must send slotted Summon;<slot>;name");
        assertTrue(lua.contains("sendDismiss") || lua.contains("Dismiss;"));
        assertTrue(lua.contains("send(\"Roster\")") || lua.contains("requestRoster()"));
        assertTrue(lua.contains("TemporaryPortrait-"));
        assertTrue(lua.contains("handleRoster"));
        assertTrue(lua.contains("ADDON .. \"Roster\""));
        assertTrue(lua.contains("NUM_COMPANIONS = 2") || lua.contains("NUM_COMPANIONS=2"),
                "toolbar must support two companion rows");
        assertTrue(lua.contains("Companion (right)") || lua.contains("buildCompanionRow"),
                "second row chrome for right-side companion");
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
