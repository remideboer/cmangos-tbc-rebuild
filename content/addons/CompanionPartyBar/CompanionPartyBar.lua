local ADDON = "CompanionPartyBar"
-- TBC SendAddonMessage rejects prefixes longer than 16 characters.
local PREFIX = "CompanionBar"
CompanionPartyBarDB = CompanionPartyBarDB or {}
CompanionPartyBarDB.loaded = true

local COMMAND_NAMES = {
    [1] = "Attack",
    [2] = "Follow",
    [3] = "Stay",
    [8] = "Aggressive",
    [9] = "Defensive",
    [10] = "Passive",
}

local COMMAND_ICONS = {
    [1] = "Interface\\Icons\\Ability_Hunter_Pet_Assist",
    [2] = "Interface\\Icons\\Ability_Tracking",
    [3] = "Interface\\Icons\\Ability_Hunter_Pet_Goto",
    [8] = "Interface\\Icons\\Ability_Racial_Cannibalize",
    [9] = "Interface\\Icons\\Ability_Defend",
    [10] = "Interface\\Icons\\Ability_Seal",
}

-- Race ids → TemporaryPortrait file names (TBC CharacterFrame).
local RACE_FILES = {
    [1] = "Human",
    [2] = "Orc",
    [3] = "Dwarf",
    [4] = "NightElf",
    [5] = "Scourge",
    [6] = "Tauren",
    [7] = "Gnome",
    [8] = "Troll",
    [10] = "BloodElf",
    [11] = "Draenei",
}

local CLASS_NAMES = {
    [1] = "Warrior",
    [2] = "Paladin",
    [3] = "Hunter",
    [4] = "Rogue",
    [5] = "Priest",
    [7] = "Shaman",
    [8] = "Mage",
    [9] = "Warlock",
    [11] = "Druid",
}

local events = CreateFrame("Frame", ADDON .. "Events")
local bar
local nameText
local summonButton
local dismissButton
local tradeButton
local rosterFrame
local tradeFrame
local tradeInfoText
local tradeGoldBox
local tradeNextSlot = 0
local buttons = {}
local slots = {}
local rosterRows = {}
local rosterData = {}
local active = false
local stockUpdatePending = false
local syncElapsed = 0
-- Forward decl: toggleRoster / createButton call ensureBar before its definition.
local ensureBar
local hideTradeFrame
local showTradeFrame

local function send(body)
    if not SendAddonMessage then
        return
    end
    local player = UnitName("player")
    if player then
        SendAddonMessage(PREFIX, body, "WHISPER", player)
    else
        SendAddonMessage(PREFIX, body)
    end
end

local function requestState()
    CompanionPartyBarDB.requestCount = (CompanionPartyBarDB.requestCount or 0) + 1
    CompanionPartyBarDB.lastRequest = "enable"
    send("enable")
end

local function requestRoster()
    send("Roster")
end

local function sendTrade()
    tradeNextSlot = 0
    send("Trade")
end

local function sendDismiss()
    send("Dismiss")
    if rosterFrame then
        rosterFrame:Hide()
    end
    if hideTradeFrame then
        hideTradeFrame()
    end
end

hideTradeFrame = function()
    if tradeFrame then
        tradeFrame:Hide()
    end
end

showTradeFrame = function(money, freeSlots)
    ensureBar()
    if not tradeFrame then
        return
    end
    CompanionPartyBarDB.lastTradeUi = "TradeUI;" .. tostring(money) .. ";" .. tostring(freeSlots)
    if tradeInfoText then
        tradeInfoText:SetText("Companion money: " .. tostring(money)
            .. "  Free slots: " .. tostring(freeSlots)
            .. "\nShift-click a bag item to give. Enter copper, then Accept.")
    end
    if tradeGoldBox then
        tradeGoldBox:SetText("0")
    end
    tradeNextSlot = 0
    tradeFrame:Show()
end

local function portraitPath(race, gender)
    local sex = (tonumber(gender) == 1) and "Female" or "Male"
    local raceFile = RACE_FILES[tonumber(race) or 0] or "Human"
    return "Interface\\CharacterFrame\\TemporaryPortrait-" .. sex .. "-" .. raceFile
end

local function applyStockPetBar()
    if not PetActionBarFrame then
        return
    end
    if InCombatLockdown and InCombatLockdown() then
        stockUpdatePending = true
        return
    end
    stockUpdatePending = false
    if active then
        PetActionBarFrame:Hide()
    elseif UnitExists("pet") then
        PetActionBarFrame:Show()
    end
end

local function defaultPosition()
    bar:ClearAllPoints()
    if GetNumPartyMembers() > 0 and PartyMemberFrame1 then
        bar:SetPoint("TOPLEFT", UIParent, "TOPLEFT", 180, -180)
    else
        bar:SetPoint("TOPLEFT", UIParent, "TOPLEFT", 220, -110)
    end
end

local function restorePosition()
    if CompanionPartyBarDB.point then
        bar:ClearAllPoints()
        bar:SetPoint(
            CompanionPartyBarDB.point,
            UIParent,
            CompanionPartyBarDB.relativePoint,
            CompanionPartyBarDB.x,
            CompanionPartyBarDB.y
        )
    else
        defaultPosition()
    end
end

local function savePosition()
    local point, _, relativePoint, x, y = bar:GetPoint()
    CompanionPartyBarDB.point = point
    CompanionPartyBarDB.relativePoint = relativePoint
    CompanionPartyBarDB.x = x
    CompanionPartyBarDB.y = y
end

-- CMaNGOS ActiveStates: ACT_ENABLED 0xC1 (autocast on), ACT_DISABLED 0x81 (autocast off).
local ACT_ENABLED = 193
local ACT_DISABLED = 129

local function isSpellSlot(slot)
    local data = slots[slot]
    return data ~= nil and data.action ~= 0
        and (data.actionType == ACT_ENABLED or data.actionType == ACT_DISABLED)
end

local function sendAction(slot)
    local target = UnitGUID("target") or "0"
    send("Action;" .. slot .. ";" .. target)
end

local function sendAutocast(slot)
    send("Autocast;" .. slot)
end

local function buttonTooltip(button)
    local slot = button.slot
    local data = slots[slot]
    if not data or data.action == 0 then
        return
    end
    GameTooltip:SetOwner(button, "ANCHOR_RIGHT")
    local command = COMMAND_NAMES[slot]
    if command then
        GameTooltip:SetText(command, 1, 1, 1)
        GameTooltip:AddLine("Companion command", 0.7, 0.7, 0.7)
    else
        local spellName, spellRank = GetSpellInfo(data.action)
        GameTooltip:SetText(spellName or ("Spell " .. data.action), 1, 1, 1)
        if spellRank and spellRank ~= "" then
            GameTooltip:AddLine(spellRank, 0.7, 0.7, 0.7)
        end
        if isSpellSlot(slot) then
            local state = data.actionType == ACT_ENABLED and "on" or "off"
            GameTooltip:AddLine("Autocast: " .. state .. " (right-click to toggle)", 0.7, 0.7, 0.7)
        end
    end
    GameTooltip:Show()
end

local function createButton(slot)
    local button = CreateFrame("Button", ADDON .. "Button" .. slot, bar)
    button:SetWidth(56)
    button:SetHeight(32)
    button:SetFrameLevel(bar:GetFrameLevel() + 2)
    button.slot = slot
    button:RegisterForClicks("LeftButtonUp", "RightButtonUp")

    local buttonBackground = button:CreateTexture(nil, "BACKGROUND")
    buttonBackground:SetAllPoints(button)
    buttonBackground:SetTexture(0.12, 0.12, 0.12)
    buttonBackground:SetAlpha(0.95)
    button.background = buttonBackground

    local icon = button:CreateTexture(nil, "ARTWORK")
    icon:SetPoint("TOPLEFT", button, "TOPLEFT", 2, -2)
    icon:SetPoint("BOTTOMRIGHT", button, "BOTTOMRIGHT", -2, 2)
    icon:SetTexCoord(0.07, 0.93, 0.07, 0.93)
    icon:SetAlpha(0.45)
    button.icon = icon

    local border = button:CreateTexture(nil, "OVERLAY")
    border:SetAllPoints(button)
    border:SetTexture("Interface\\Buttons\\UI-Quickslot2")
    button.border = border

    local highlight = button:CreateTexture(nil, "HIGHLIGHT")
    highlight:SetPoint("TOPLEFT", button, "TOPLEFT", 3, -3)
    highlight:SetPoint("BOTTOMRIGHT", button, "BOTTOMRIGHT", -3, 3)
    highlight:SetTexture("Interface\\Buttons\\ButtonHilight-Square")
    highlight:SetBlendMode("ADD")

    local label = button:CreateFontString(nil, "OVERLAY", "GameFontNormalSmall")
    label:SetPoint("CENTER", button, "CENTER", 0, 0)
    label:SetWidth(52)
    label:SetTextColor(1, 1, 1)
    label:SetShadowColor(0, 0, 0)
    label:SetShadowOffset(1, -1)
    button.label = label

    button:SetScript("OnClick", function(_, mouseButton)
        if mouseButton == "RightButton" and isSpellSlot(slot) then
            sendAutocast(slot)
        else
            sendAction(slot)
        end
    end)
    button:SetScript("OnEnter", buttonTooltip)
    button:SetScript("OnLeave", function()
        GameTooltip:Hide()
    end)
    button:Show()
    return button
end

local ROSTER_ROW_HEIGHT = 36
local ROSTER_WIDTH = 220
local ROSTER_PAD = 8
local ROSTER_HEADER = 22

local function rosterIsOpen()
    return rosterFrame and rosterFrame:IsShown()
end

local function hideRoster()
    if rosterFrame then
        rosterFrame:Hide()
    end
end

local function refreshRosterRows()
    if not rosterFrame then
        return
    end
    local count = table.getn(rosterData)
    for i = 1, table.getn(rosterRows) do
        rosterRows[i]:Hide()
    end
    for i = 1, count do
        local row = rosterRows[i]
        if not row then
            row = CreateFrame("Button", ADDON .. "RosterRow" .. i, rosterFrame)
            row:SetWidth(ROSTER_WIDTH - ROSTER_PAD * 2)
            row:SetHeight(ROSTER_ROW_HEIGHT)
            row:SetPoint("TOPLEFT", rosterFrame, "TOPLEFT", ROSTER_PAD,
                -(ROSTER_HEADER + ROSTER_PAD + (i - 1) * (ROSTER_ROW_HEIGHT + 4)))
            row:SetFrameLevel(rosterFrame:GetFrameLevel() + 2)
            row:EnableMouse(true)
            row:RegisterForClicks("LeftButtonUp")

            local bg = row:CreateTexture(nil, "BACKGROUND")
            bg:SetAllPoints(row)
            bg:SetTexture(0.10, 0.10, 0.12)
            bg:SetAlpha(0.95)
            row.bg = bg

            local portrait = row:CreateTexture(nil, "ARTWORK")
            portrait:SetWidth(30)
            portrait:SetHeight(30)
            portrait:SetPoint("LEFT", row, "LEFT", 4, 0)
            row.portrait = portrait

            local label = row:CreateFontString(nil, "OVERLAY", "GameFontNormal")
            label:SetPoint("LEFT", portrait, "RIGHT", 8, 0)
            label:SetPoint("RIGHT", row, "RIGHT", -6, 0)
            label:SetJustifyH("LEFT")
            label:SetTextColor(1, 1, 1)
            row.label = label

            local highlight = row:CreateTexture(nil, "HIGHLIGHT")
            highlight:SetAllPoints(row)
            highlight:SetTexture(1, 1, 1)
            highlight:SetAlpha(0.18)

            row:SetScript("OnClick", function(self)
                if self.charName then
                    send("Summon;" .. self.charName)
                    hideRoster()
                end
            end)
            row:SetScript("OnEnter", function(self)
                if not self.charName then
                    return
                end
                GameTooltip:SetOwner(self, "ANCHOR_RIGHT")
                GameTooltip:SetText(self.charName, 1, 1, 1)
                local className = CLASS_NAMES[self.clazz or 0] or ("Class " .. tostring(self.clazz))
                GameTooltip:AddLine("Level " .. tostring(self.level or "?") .. " " .. className, 0.7, 0.7, 0.7)
                GameTooltip:Show()
            end)
            row:SetScript("OnLeave", function()
                GameTooltip:Hide()
            end)
            rosterRows[i] = row
        else
            row:SetPoint("TOPLEFT", rosterFrame, "TOPLEFT", ROSTER_PAD,
                -(ROSTER_HEADER + ROSTER_PAD + (i - 1) * (ROSTER_ROW_HEIGHT + 4)))
        end
        local entry = rosterData[i]
        row.charName = entry.name
        row.clazz = entry.clazz
        row.level = entry.level
        row.portrait:SetTexture(portraitPath(entry.race, entry.gender))
        row.label:SetText(entry.name)
        row:Show()
    end
    local body = count * (ROSTER_ROW_HEIGHT + 4)
    if count == 0 then
        body = ROSTER_ROW_HEIGHT
    end
    rosterFrame:SetHeight(ROSTER_HEADER + ROSTER_PAD * 2 + body)
    rosterFrame:SetWidth(ROSTER_WIDTH)
end

local function toggleRoster()
    ensureBar()
    if not rosterFrame then
        return
    end
    if rosterFrame:IsShown() then
        hideRoster()
        return
    end
    requestRoster()
    refreshRosterRows()
    rosterFrame:Show()
end

local function setChromeForState(isActive)
    if summonButton then
        summonButton:Show()
    end
    if dismissButton then
        if isActive then
            dismissButton:Show()
        else
            dismissButton:Hide()
        end
    end
    if tradeButton then
        if isActive then
            tradeButton:Show()
        else
            tradeButton:Hide()
        end
    end
    for slot = 1, 10 do
        local button = buttons[slot]
        if button then
            if isActive then
                button:Show()
            else
                button:Hide()
            end
        end
    end
    if isActive then
        bar:SetHeight(112)
    else
        bar:SetHeight(28)
    end
end

ensureBar = function()
    if bar then
        return
    end
    bar = CreateFrame("Frame", ADDON .. "Frame", UIParent)
    bar:SetWidth(340)
    bar:SetHeight(28)
    bar:SetFrameStrata("HIGH")
    bar:SetFrameLevel(20)
    bar:SetClampedToScreen(true)
    bar:SetMovable(true)
    bar:EnableMouse(true)
    bar:RegisterForDrag("LeftButton")

    local background = bar:CreateTexture(nil, "BACKGROUND")
    background:SetAllPoints(bar)
    background:SetTexture(0, 0, 0)
    background:SetAlpha(0.72)

    nameText = bar:CreateFontString(nil, "OVERLAY", "GameFontNormal")
    nameText:SetPoint("TOPLEFT", bar, "TOPLEFT", 8, -7)
    nameText:SetText("Companion")

    summonButton = CreateFrame("Button", ADDON .. "Summon", bar, "UIPanelButtonTemplate")
    summonButton:SetWidth(64)
    summonButton:SetHeight(18)
    summonButton:SetPoint("TOPRIGHT", bar, "TOPRIGHT", -6, -4)
    summonButton:SetText("Summon")
    summonButton:SetScript("OnClick", function()
        toggleRoster()
    end)

    dismissButton = CreateFrame("Button", ADDON .. "Dismiss", bar, "UIPanelButtonTemplate")
    dismissButton:SetWidth(64)
    dismissButton:SetHeight(18)
    dismissButton:SetPoint("RIGHT", summonButton, "LEFT", -4, 0)
    dismissButton:SetText("Dismiss")
    dismissButton:SetScript("OnClick", function()
        sendDismiss()
    end)
    dismissButton:Hide()

    tradeButton = CreateFrame("Button", ADDON .. "Trade", bar, "UIPanelButtonTemplate")
    tradeButton:SetWidth(56)
    tradeButton:SetHeight(18)
    tradeButton:SetPoint("RIGHT", dismissButton, "LEFT", -4, 0)
    tradeButton:SetText("Trade")
    tradeButton:SetScript("OnClick", function()
        sendTrade()
    end)
    tradeButton:Hide()

    -- Addon deposit UI — never open the stock trade panel; companion is not a live player.
    tradeFrame = CreateFrame("Frame", ADDON .. "TradeFrame", UIParent)
    tradeFrame:SetWidth(320)
    tradeFrame:SetHeight(120)
    tradeFrame:SetPoint("CENTER", UIParent, "CENTER", 0, 80)
    tradeFrame:SetFrameStrata("DIALOG")
    tradeFrame:SetClampedToScreen(true)
    tradeFrame:EnableMouse(true)
    tradeFrame:SetMovable(true)
    tradeFrame:RegisterForDrag("LeftButton")
    tradeFrame:SetScript("OnDragStart", function(self)
        self:StartMoving()
    end)
    tradeFrame:SetScript("OnDragStop", function(self)
        self:StopMovingOrSizing()
    end)
    local tradeBg = tradeFrame:CreateTexture(nil, "BACKGROUND")
    tradeBg:SetAllPoints(tradeFrame)
    tradeBg:SetTexture(0, 0, 0)
    tradeBg:SetAlpha(0.88)
    local tradeTitle = tradeFrame:CreateFontString(nil, "OVERLAY", "GameFontNormal")
    tradeTitle:SetPoint("TOPLEFT", tradeFrame, "TOPLEFT", 10, -8)
    tradeTitle:SetText("Companion deposit")
    tradeInfoText = tradeFrame:CreateFontString(nil, "OVERLAY", "GameFontHighlightSmall")
    tradeInfoText:SetPoint("TOPLEFT", tradeFrame, "TOPLEFT", 10, -28)
    tradeInfoText:SetWidth(300)
    tradeInfoText:SetJustifyH("LEFT")
    tradeGoldBox = CreateFrame("EditBox", ADDON .. "TradeGold", tradeFrame, "InputBoxTemplate")
    tradeGoldBox:SetWidth(80)
    tradeGoldBox:SetHeight(20)
    tradeGoldBox:SetPoint("BOTTOMLEFT", tradeFrame, "BOTTOMLEFT", 16, 36)
    tradeGoldBox:SetAutoFocus(false)
    tradeGoldBox:SetNumeric(true)
    tradeGoldBox:SetMaxLetters(9)
    local goldLabel = tradeFrame:CreateFontString(nil, "OVERLAY", "GameFontNormalSmall")
    goldLabel:SetPoint("LEFT", tradeGoldBox, "RIGHT", 6, 0)
    goldLabel:SetText("copper")
    local acceptBtn = CreateFrame("Button", ADDON .. "TradeAccept", tradeFrame, "UIPanelButtonTemplate")
    acceptBtn:SetWidth(72)
    acceptBtn:SetHeight(20)
    acceptBtn:SetPoint("BOTTOMRIGHT", tradeFrame, "BOTTOMRIGHT", -10, 10)
    acceptBtn:SetText("Accept")
    acceptBtn:SetScript("OnClick", function()
        local copper = tonumber(tradeGoldBox:GetText()) or 0
        send("GiveGold;" .. tostring(copper))
        send("TradeAccept")
    end)
    local cancelBtn = CreateFrame("Button", ADDON .. "TradeCancel", tradeFrame, "UIPanelButtonTemplate")
    cancelBtn:SetWidth(72)
    cancelBtn:SetHeight(20)
    cancelBtn:SetPoint("RIGHT", acceptBtn, "LEFT", -6, 0)
    cancelBtn:SetText("Cancel")
    cancelBtn:SetScript("OnClick", function()
        send("TradeCancel")
        hideTradeFrame()
    end)
    tradeFrame:Hide()

    -- Parent to UIParent (not bar) so State refresh / bar height changes cannot clip or drop it.
    -- Anchor under Summon so the mouse path from the button stays inside the menu hit area.
    rosterFrame = CreateFrame("Frame", ADDON .. "Roster", UIParent)
    rosterFrame:SetWidth(ROSTER_WIDTH)
    rosterFrame:SetHeight(ROSTER_HEADER + ROSTER_PAD * 2 + ROSTER_ROW_HEIGHT)
    rosterFrame:SetPoint("TOPRIGHT", summonButton, "BOTTOMRIGHT", 0, -2)
    rosterFrame:SetFrameStrata("DIALOG")
    rosterFrame:SetFrameLevel(100)
    rosterFrame:SetClampedToScreen(true)
    rosterFrame:EnableMouse(true)
    local rosterBg = rosterFrame:CreateTexture(nil, "BACKGROUND")
    rosterBg:SetAllPoints(rosterFrame)
    rosterBg:SetTexture(0, 0, 0)
    rosterBg:SetAlpha(0.92)
    local rosterTitle = rosterFrame:CreateFontString(nil, "OVERLAY", "GameFontNormal")
    rosterTitle:SetPoint("TOPLEFT", rosterFrame, "TOPLEFT", ROSTER_PAD, -4)
    rosterTitle:SetText("Select companion")
    local emptyLabel = rosterFrame:CreateFontString(nil, "OVERLAY", "GameFontDisableSmall")
    emptyLabel:SetPoint("TOP", rosterFrame, "TOP", 0, -(ROSTER_HEADER + 4))
    emptyLabel:SetText("No alts available")
    rosterFrame.emptyLabel = emptyLabel
    rosterFrame:Hide()

    bar:SetScript("OnDragStart", function()
        if not (InCombatLockdown and InCombatLockdown()) then
            bar:StartMoving()
        end
    end)
    bar:SetScript("OnDragStop", function()
        bar:StopMovingOrSizing()
        savePosition()
    end)

    local ok, err = pcall(function()
        for slot = 1, 10 do
            local button = createButton(slot)
            local column = (slot - 1) % 5
            local row = math.floor((slot - 1) / 5)
            button:SetPoint("TOPLEFT", bar, "TOPLEFT", 7 + column * 60, -21 - row * 34)
            buttons[slot] = button
            button:Hide()
        end
    end)
    CompanionPartyBarDB.buttonsBuilt = table.getn(buttons)
    if ok then
        CompanionPartyBarDB.buildError = nil
    else
        CompanionPartyBarDB.buildError = tostring(err)
        DEFAULT_CHAT_FRAME:AddMessage("CompanionPartyBar button build failed: " .. tostring(err))
    end
    restorePosition()
    setChromeForState(false)
    bar:Hide()
end

local function updateButton(slot)
    local button = buttons[slot]
    local data = slots[slot]
    local command = COMMAND_NAMES[slot]
    if not button or not data then
        return
    end
    button.border:SetVertexColor(1, 1, 1)
    if command then
        button.icon:SetTexture(COMMAND_ICONS[slot])
        button.label:SetText(command)
        button:Enable()
        button.background:SetVertexColor(0.12, 0.20, 0.32)
        button.icon:SetVertexColor(1, 1, 1)
        button.icon:SetAlpha(0.35)
    elseif data.action ~= 0 then
        local spellName, _, spellIcon = GetSpellInfo(data.action)
        button.icon:SetTexture(spellIcon or "Interface\\Icons\\INV_Misc_QuestionMark")
        button.label:SetText(tostring(data.action))
        button:Enable()
        button.background:SetVertexColor(0.12, 0.12, 0.12)
        button.icon:SetVertexColor(1, 1, 1)
        if data.actionType == ACT_ENABLED then
            -- Autocast on: gold edge like the stock pet bar's AutoCastable shine.
            button.border:SetVertexColor(1, 0.82, 0)
            button.icon:SetAlpha(spellName and 1 or 0.35)
        else
            button.icon:SetAlpha(spellName and 0.60 or 0.35)
        end
    else
        button.icon:SetTexture("Interface\\Buttons\\UI-Quickslot")
        button.label:SetText("-")
        button:Disable()
        button.background:SetVertexColor(0.08, 0.08, 0.08)
        button.icon:SetVertexColor(0.35, 0.35, 0.35)
        button.icon:SetAlpha(0.25)
    end
    button:Show()
end

local function deactivate()
    active = false
    -- Do not hideRoster here: idle State;0 sync must not close an open summon menu.
    ensureBar()
    nameText:SetText("Companion")
    setChromeForState(false)
    bar:SetAlpha(1)
    bar:Show()
    applyStockPetBar()
end

local function splitState(message)
    local fields = {}
    local start = 1
    while true do
        local separator = string.find(message, ";", start, true)
        if not separator then
            table.insert(fields, string.sub(message, start))
            return fields
        end
        table.insert(fields, string.sub(message, start, separator - 1))
        start = separator + 1
    end
end

local function handleRoster(message)
    CompanionPartyBarDB.lastRoster = message
    local fields = splitState(message)
    if fields[1] ~= "Roster" then
        return
    end
    local count = tonumber(fields[2]) or 0
    rosterData = {}
    for i = 1, count do
        local row = fields[i + 2] or ""
        local name, race, clazz, gender, level = string.match(row, "^([^,]+),(%d+),(%d+),(%d+),(%d+)$")
        if name then
            table.insert(rosterData, {
                name = name,
                race = tonumber(race),
                clazz = tonumber(clazz),
                gender = tonumber(gender),
                level = tonumber(level),
            })
        end
    end
    ensureBar()
    if rosterFrame and rosterFrame.emptyLabel then
        if table.getn(rosterData) == 0 then
            rosterFrame.emptyLabel:Show()
        else
            rosterFrame.emptyLabel:Hide()
        end
    end
    refreshRosterRows()
end

local function handleState(message)
    CompanionPartyBarDB.lastState = message
    local fields = splitState(message)
    if fields[1] ~= "State" then
        return
    end
    ensureBar()
    if fields[2] ~= "1" then
        deactivate()
        return
    end
    if table.getn(fields) ~= 13 then
        return
    end
    for slot = 1, 10 do
        local action, actionType = string.match(fields[slot + 3], "^(%d+),(%d+)$")
        if not action then
            return
        end
        slots[slot] = {
            action = tonumber(action),
            actionType = tonumber(actionType),
        }
    end
    active = true
    syncElapsed = 0
    nameText:SetText(fields[3])
    setChromeForState(true)
    for slot = 1, 10 do
        updateButton(slot)
    end
    bar:SetAlpha(1)
    bar:Show()
    applyStockPetBar()
end

local function handleTradeUi(message)
    local fields = splitState(message)
    if fields[1] ~= "TradeUI" then
        return
    end
    showTradeFrame(tonumber(fields[2]) or 0, tonumber(fields[3]) or 0)
end

local function handleTradeDone(message)
    CompanionPartyBarDB.lastTradeDone = message
    hideTradeFrame()
end

local function handleAddonMessage(message)
    if string.sub(message, 1, 6) == "State;" then
        handleState(message)
    elseif string.sub(message, 1, 7) == "Roster;" then
        handleRoster(message)
    elseif string.sub(message, 1, 8) == "TradeUI;" then
        handleTradeUi(message)
    elseif string.sub(message, 1, 9) == "TradeDone;" then
        handleTradeDone(message)
    else
        handleState(message)
    end
end

-- Shift-click bag item → GiveItem (server bag 0 + inventory slot). Never opens TradeFrame.
local function tryGiveFromContainer(bag, slot)
    if not tradeFrame or not tradeFrame:IsShown() then
        return false
    end
    if not IsShiftKeyDown or not IsShiftKeyDown() then
        return false
    end
    if tradeNextSlot >= 6 then
        return true
    end
    local invSlot
    if ContainerIDToInventoryID and bag ~= 0 then
        invSlot = ContainerIDToInventoryID(bag, slot)
    elseif bag == 0 then
        -- Backpack: client slot 1..n → server INVENTORY_SLOT_ITEM_START + (slot-1)
        invSlot = (23 + slot - 1)
    end
    if not invSlot then
        return false
    end
    send("GiveItem;0;" .. tostring(invSlot) .. ";" .. tostring(tradeNextSlot))
    tradeNextSlot = tradeNextSlot + 1
    return true
end

local hookedContainers = false
local function hookContainerClicks()
    if hookedContainers then
        return
    end
    hookedContainers = true
    if not ContainerFrameItemButton_OnModifiedClick then
        return
    end
    local previous = ContainerFrameItemButton_OnModifiedClick
    ContainerFrameItemButton_OnModifiedClick = function(button, ...)
        local bag = button:GetParent():GetID()
        local slot = button:GetID()
        if tryGiveFromContainer(bag, slot) then
            return
        end
        return previous(button, ...)
    end
end

SLASH_COMPANIONPARTYBAR1 = "/cpb"
SlashCmdList.COMPANIONPARTYBAR = function(command)
    command = string.lower(command or "")
    ensureBar()
    if command == "reset" then
        CompanionPartyBarDB = {}
        CompanionPartyBarDB.loaded = true
        defaultPosition()
        DEFAULT_CHAT_FRAME:AddMessage("CompanionPartyBar position reset.")
    elseif command == "show" then
        CompanionPartyBarDB.point = nil
        defaultPosition()
        bar:SetAlpha(1)
        bar:Show()
        DEFAULT_CHAT_FRAME:AddMessage("CompanionPartyBar forced on screen.")
    elseif command == "status" then
        DEFAULT_CHAT_FRAME:AddMessage(
            "CompanionPartyBar loaded=yes active=" .. tostring(active)
            .. " shown=" .. tostring(bar:IsShown())
            .. " left=" .. tostring(bar:GetLeft())
            .. " top=" .. tostring(bar:GetTop())
            .. " requests=" .. tostring(CompanionPartyBarDB.requestCount or 0)
            .. " buttons=" .. tostring(CompanionPartyBarDB.buttonsBuilt or 0)
            .. " buildError=" .. tostring(CompanionPartyBarDB.buildError or "none")
            .. " lastState=" .. tostring(CompanionPartyBarDB.lastState or "none")
            .. " lastRoster=" .. tostring(CompanionPartyBarDB.lastRoster or "none")
        )
    else
        DEFAULT_CHAT_FRAME:AddMessage(
            "CompanionPartyBar: Summon opens the alt menu; Dismiss clears; "
            .. "right-click a spell toggles autocast; /cpb show forces visibility."
        )
    end
end

events:RegisterEvent("PLAYER_LOGIN")
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("PLAYER_REGEN_ENABLED")
events:RegisterEvent("UNIT_PET")
events:RegisterEvent("PET_BAR_UPDATE")
events:RegisterEvent("PARTY_MEMBERS_CHANGED")
events:RegisterEvent("CHAT_MSG_ADDON")

events:SetScript("OnEvent", function(_, event, arg1, arg2)
    if event == "CHAT_MSG_ADDON" then
        if arg1 == PREFIX then
            handleAddonMessage(arg2)
        end
        return
    end
    if event == "PLAYER_REGEN_ENABLED" then
        if stockUpdatePending then
            applyStockPetBar()
        end
        return
    end
    if event == "UNIT_PET" and arg1 ~= "player" then
        return
    end
    ensureBar()
    hookContainerClicks()
    requestState()
end)

events:SetScript("OnUpdate", function(self, elapsed)
    self.elapsed = (self.elapsed or 0) + elapsed
    syncElapsed = syncElapsed + elapsed
    if self.elapsed < 0.5 then
        return
    end
    self.elapsed = 0
    -- Skip enable spam while the summon menu is open — it used to force State;0 and drop the menu.
    if not active and syncElapsed >= 2 and not rosterIsOpen() then
        syncElapsed = 0
        requestState()
    elseif rosterIsOpen() then
        syncElapsed = 0
    end
    if active and PetActionBarFrame and PetActionBarFrame:IsShown()
            and not (InCombatLockdown and InCombatLockdown()) then
        PetActionBarFrame:Hide()
    end
end)
