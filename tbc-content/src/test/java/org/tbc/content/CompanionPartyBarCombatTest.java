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

/**
 * TP-SL34-1355 to 1359: in a fight the client refuses an add-on every change of a protected frame, with a line in the chat.
 * The frames here refuse and count as the client does, and the pet frame asks PetFrame_Update as the stock one does.
 */
class CompanionPartyBarCombatTest {
    private final LuaState lua = new LuaState();

    @BeforeEach
    void loadWithProtectedFrames() throws Exception {
        try (InputStream in = getClass().getResourceAsStream("/addons/fake-client.lua")) {
            lua.eval(new String(in.readAllBytes(), StandardCharsets.UTF_8), "@fake-client.lua");
        }
        lua.eval("""
                fight = nil
                function InCombatLockdown() return fight end
                function UnitIsVisible(unit) return UnitExists(unit) end
                local function guard(frame, name)
                    for _, call in ipairs({ "Show", "Hide", "SetPoint", "ClearAllPoints", "SetAttribute" }) do
                        local free = frame[call]
                        frame[call] = function(self, ...)
                            if fight and not stockRuns then
                                table.insert(blocked, name .. ":" .. call .. "()")
                            else
                                free(self, ...)
                            end
                        end
                    end
                    frame:Hide()
                    return frame
                end
                local create = CreateFrame
                function CreateFrame(kind, name, parent, template)
                    local frame = create(kind, name)
                    return template == "SecureActionButtonTemplate" and guard(frame, name) or frame
                end
                errors = {}
                function UIErrorsFrame:AddMessage(text) table.insert(errors, text) end
                PetFrame = guard(newWidget(), "PetFrame")
                PetActionBarFrame = guard(newWidget(), "PetActionBarFrame")
                ActionButton1 = guard(newWidget(), "ActionButton1")
                ActionButton1.action = 1
                function ActionButton1:GetName() return "ActionButton1" end
                ActionButton1Icon = { SetTexture = function(self, texture) self.texture = texture end }
                actions = {}
                function GetActionTexture(action) return actions[action] end
                function ActionButton_Update()
                    if actions[this.action] then this:Show() else this:Hide() end
                    ActionButton1Icon:SetTexture(actions[this.action])
                end
                drawn = 0
                function PetFrame_Update()
                    if UnitIsVisible("pet") then
                        if this:IsShown() then drawn = drawn + 1 else this:Show() end
                    else
                        this:Hide()
                    end
                end
                secure[PetFrame_Update] = true
                function seen() return PetFrame:IsShown() and PetFrame.alpha ~= 0 end
                function unitPet(name)
                    units.pet = name and { name = name } or nil
                    this = PetFrame
                    callStock("PetFrame_Update")
                    this = nil
                    fire(frames.CompanionPartyBarEvents, "OnEvent", "UNIT_PET", "player")
                end
                function companion(slot, name)
                    receive("State;" .. slot .. ";" .. (name and "1;" .. name .. string.rep(";0,0", 10) .. ";1;1;1;0" or "0"))
                end
                function endFight()
                    fight = nil
                    fire(frames.CompanionPartyBarEvents, "OnEvent", "PLAYER_REGEN_ENABLED")
                end
                function wait(seconds) fire(frames.CompanionPartyBarEvents, "OnUpdate", seconds) end
                """);
        Path addon = Path.of(System.getProperty("user.dir"))
                .resolve("../content/addons/CompanionPartyBar/CompanionPartyBar.lua").normalize();
        lua.eval(Files.readString(addon), "@CompanionPartyBar.lua");
        lua.eval("frames.CompanionPartyBarEvents.elapsed = 0 fire(frames.CompanionPartyBarEvents, 'OnEvent', 'PLAYER_LOGIN') companion(1) receive('OwnPet;0')");
    }

    @AfterEach
    void close() {
        lua.close();
    }

    private void assertLua(String expected, String expression) {
        assertEquals(expected, lua.eval("return tostring(" + expression + ")").toLuaString(), expression);
    }

    private void assertNothingRefused() {
        assertLua("", "table.concat(blocked, ' ')");
    }

    @Test
    void aCompanionCalledInAFightIsOnTheBarAtOnceAndNothingIsRefused() {
        lua.eval("fight = 1 unitPet('Alt') companion(1, 'Alt') receive('OwnPet;0') wait(1)");

        assertNothingRefused();
        assertLua("false", "seen()");
        assertLua("true", "CompanionPartyBarFrame:IsShown() and CompanionPartyBarPortrait1:IsShown()");
        // An order from the menu goes out as outside a fight.
        lua.eval("""
                rows = {}
                function UnitGUID() return "0x1" end
                function GetSpellInfo() end
                function UIDropDownMenu_Initialize(_, init) init(1) end
                function UIDropDownMenu_AddButton(info) table.insert(rows, info) end
                function ToggleDropDownMenu() end
                sent = {}
                fire(CompanionPartyBarPortrait1, 'OnClick', 'RightButton')
                for _, row in ipairs(rows) do if row.text == 'Attack' then row.func() end end
                """);
        assertLua("Action;1;1;0x1", "table.concat(sent, ' ')");
        assertNothingRefused();

        lua.eval("PetActionBarFrame.shown = true endFight()");
        assertLua("false", "PetFrame:IsShown()");
        assertLua("false", "PetActionBarFrame:IsShown()");
    }

    @Test
    void aCompanionThatLeavesInAFightLeavesTheFramesAsTheyShouldBe() {
        lua.eval("unitPet('Alt') companion(1, 'Alt') fight = 1 unitPet(nil) companion(1) wait(1)");
        assertNothingRefused();
        lua.eval("endFight()");
        assertLua("false", "PetFrame:IsShown()");
    }

    @Test
    void theFrameOfAnOwnPetCalledInAFightIsThereAtOnceAndItsBarAfterIt() {
        lua.eval("companion(1, 'Alt') fight = 1 unitPet('Imp') receive('OwnPet;1')");
        assertNothingRefused();
        assertLua("true", "seen()");
        lua.eval("endFight()");
        assertLua("true", "seen() and PetActionBarFrame:IsShown()");
    }

    @Test
    void theFrameOfAnOwnPetThatWasOutStaysUpToDateAndGoesWithIt() {
        lua.eval("unitPet('Imp') receive('OwnPet;1') companion(1, 'Alt') drawn = 0 fight = 1 unitPet('Imp')");
        assertLua("1", "drawn");
        assertLua("true", "PetFrame:IsShown()");
        lua.eval("unitPet(nil)");
        assertNothingRefused();
        assertLua("false", "PetFrame:IsShown()");
        lua.eval("receive('OwnPet;0') endFight()");
        assertLua("false", "PetFrame:IsShown()");
    }

    @Test
    void theFirstClickAfterTheClientBroughtThePetFrameUpToDateSelects() {
        lua.eval("unitPet('Alt') companion(1, 'Alt') unitPet('Alt') sent = {} slashClick(CompanionPartyBarTarget1, 'LeftButton')");
        assertLua("target Alt", "table.concat(sent, ' ')");
        assertNothingRefused();
        assertLua("false", "seen()");
    }

    @Test
    void theFrameOfAnOwnPetIsThereWithoutACompanion() {
        lua.eval("unitPet('Alt') companion(1, 'Alt') unitPet(nil) companion(1) unitPet('Imp') receive('OwnPet;1')");
        assertLua("true", "seen()");
    }

    @Test
    void thePicturesOfTheActionBarChangeInAFightAndTheButtonsAfterIt() {
        lua.eval("fight = 1 actions[1] = 'Fireball' receive('Played;Alt')");
        assertNothingRefused();
        assertLua("Fireball", "ActionButton1Icon.texture");
        lua.eval("endFight()");
        assertLua("true", "ActionButton1:IsShown()");
    }

    @Test
    void aLeftClickSelectsTheCompanionAlsoInAFight() {
        lua.eval("companion(1, 'Alt') companion(2, 'Bruin') sent = {} clickSecure(CompanionPartyBarTarget1, 'LeftButton')");
        assertLua("target Alt", "table.concat(sent, ' ')");
        lua.eval("fire(frames.CompanionPartyBarEvents, 'OnEvent', 'PLAYER_REGEN_DISABLED') fight = 1 sent = {}");
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertLua("target Bruin", "table.concat(sent, ' ')");
        assertLua("0", "#errors");
        assertNothingRefused();
    }

    @Test
    void noCodeOfTheAddOnComesBeforeTheFirstClickSelects() {
        lua.eval("companion(1, 'Alt') fields = '' for k in pairs(CompanionPartyBarTarget1) do fields = fields .. k .. ' ' end");
        lua.eval("sent = {} slashClick(CompanionPartyBarTarget1, 'LeftButton')");
        assertLua("target Alt", "table.concat(sent, ' ')");
        lua.eval("after = '' for k in pairs(CompanionPartyBarTarget1) do after = after .. k .. ' ' end");
        assertLua("true", "fields == after and not string.find(fields, 'gave') and not string.find(fields, 'companion')");
        assertNothingRefused();
    }

    @Test
    void aCompanionCalledInAFightCanBeSelectedAfterIt() {
        lua.eval("fight = 1 companion(1, 'Alt') fire(CompanionPartyBarPortrait1, 'OnClick', 'LeftButton')");
        assertLua("You can select Alt here after the fight.", "errors[1]");
        assertLua("nil", "CompanionPartyBarTarget1");
        lua.eval("endFight() sent = {} clickSecure(CompanionPartyBarTarget1, 'LeftButton')");
        assertLua("target Alt", "table.concat(sent, ' ')");
        assertNothingRefused();
    }

    @Test
    void aClickInAFightIsForThePortraitThatThePlayerSees() {
        lua.eval("""
                companion(1, 'Alt') companion(2, 'Bruin') companion(3, 'Cole')
                shownFor = nil
                function UIDropDownMenu_Initialize(_, init) init(1) end
                function UIDropDownMenu_AddButton(info) if info.text == 'Attack' then shownFor = info.func end end
                function ToggleDropDownMenu() end
                function UnitGUID() return "0x1" end
                function GetSpellInfo() end
                fight = 1 companion(1) companion(2) wait(1)
                """);
        // Alt and Bruin left: the empty place comes first and Cole moves up under the button of Bruin.
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'RightButton') sent = {} shownFor()");
        assertLua("Action;3;1;0x1", "table.concat(sent, ' ')");
        lua.eval("clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertLua("You can select Cole here after the fight.", "errors[1]");
        assertNothingRefused();
        lua.eval("endFight()");
        assertLua("false", "CompanionPartyBarTarget2:IsShown()");
        lua.eval("sent = {} clickSecure(CompanionPartyBarTarget3, 'LeftButton')");
        assertLua("target Cole", "table.concat(sent, ' ')");
    }

    @Test
    void theButtonsFollowThePortraitAndGoWithTheCompanion() {
        lua.eval("companion(1, 'Alt') companion(2, 'Bruin') CompanionPartyBarPortrait2.x = 77 wait(1)");
        assertLua("77", "CompanionPartyBarTarget2.x");
        lua.eval("companion(2)");
        assertLua("false", "CompanionPartyBarTarget2:IsShown()");
        lua.eval("companion(2, 'Dora') sent = {} clickSecure(CompanionPartyBarTarget2, 'LeftButton')");
        assertLua("target Dora", "table.concat(sent, ' ')");
    }
}
