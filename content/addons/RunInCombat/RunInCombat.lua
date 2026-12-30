-- A character in walk mode runs as long as it is in combat. The server does that, because an add-on may not turn walking
-- on or off; this is only the checkbox for it, under Interface Options, tab AddOns.

local PREFIX = "RunInCombat"

local function wanted()
    return not (RunInCombatDB and RunInCombatDB.off)
end

local function tell()
    SendAddonMessage(PREFIX, wanted() and "On" or "Off", "WHISPER", UnitName("player"))
end

local panel = CreateFrame("Frame", "RunInCombatOptions", UIParent)
panel.name = "Run in Combat"
panel:Hide()

local title = panel:CreateFontString(nil, "ARTWORK", "GameFontNormalLarge")
title:SetPoint("TOPLEFT", 16, -16)
title:SetText(panel.name)

local box = CreateFrame("CheckButton", "RunInCombatCheckButton", panel, "UICheckButtonTemplate")
box:SetPoint("TOPLEFT", title, "BOTTOMLEFT", -2, -12)
local label = getglobal("RunInCombatCheckButtonText")
label:SetText("A walking character runs in combat")

local note = panel:CreateFontString(nil, "ARTWORK", "GameFontHighlightSmall")
note:SetPoint("TOPLEFT", box, "BOTTOMLEFT", 2, -8)

box:SetScript("OnClick", function(self)
    RunInCombatDB = { off = not self:GetChecked() or nil }
    tell()
end)

local function show(allowed)
    box:SetChecked(wanted())
    if allowed then
        box:Enable()
        label:SetTextColor(1, 0.82, 0)
        note:SetText("It counts from the next fight on. After the fight you walk again.")
    else
        box:Disable()
        label:SetTextColor(0.5, 0.5, 0.5)
        note:SetText("The server has this turned off, see the Settings tab of the launcher.")
    end
end

local events = CreateFrame("Frame")
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("CHAT_MSG_ADDON")
events:SetScript("OnEvent", function(self, event, prefix, message)
    if event == "PLAYER_ENTERING_WORLD" then
        show(true)
        tell()
    elseif prefix == PREFIX and (message == "Allowed" or message == "Disabled") then
        show(message == "Allowed")
    end
end)

InterfaceOptions_AddCategory(panel)
