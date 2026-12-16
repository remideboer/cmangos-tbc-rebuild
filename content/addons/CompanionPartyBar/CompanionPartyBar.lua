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

-- 8606 PetActionBarFrame.xml textures (Attack/Follow/Stay, Aggressive/Defensive/Passive).
local COMMAND_ICONS = {
    [1] = "Interface\\Icons\\Ability_Physical_Taunt",
    [2] = "Interface\\Icons\\Ability_Tracking",
    [3] = "Interface\\Icons\\Spell_Nature_TimeStop",
    [8] = "Interface\\Icons\\Ability_Racial_BloodRage",
    [9] = "Interface\\Icons\\Ability_Defend",
    [10] = "Interface\\Icons\\Ability_Seal",
}
-- Slot → Unit.h command / react id. Defaults match Pet: Follow (1), Defensive (1).
local COMMAND_ID = { [1] = 2, [2] = 1, [3] = 0 }
local REACT_ID = { [8] = 2, [9] = 1, [10] = 0 }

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
local NUM_COMPANIONS = 2
local ROW_IDLE_H = 24
local HEADER_H = 20
-- Match stock PetActionButton square size (PetActionBarFrame).
local BUTTON_SIZE = 30
local BUTTON_GAP = 2
local VITAL_BAR_H = 8
local VITAL_BAR_GAP = 1
local VITAL_WIDTH = 118
local THREAT_BAR_H = 6
-- Bar order: health, mana, rage, focus, xp, then threat strip.
local VITAL_ORDER = { "health", "mana", "rage", "focus", "xp" }
local VITAL_STACK_H = (VITAL_BAR_H + VITAL_BAR_GAP) * 5 + THREAT_BAR_H
-- Vitals left, one row of real buttons to the right. Empty spell slots are not drawn.
local ACTION_GRID_H = BUTTON_SIZE
local BODY_H = math.max(VITAL_STACK_H, ACTION_GRID_H)
local ROW_ACTIVE_H = HEADER_H + BODY_H + 4
local ACTION_LEFT = 8 + VITAL_WIDTH + 6
local rows = {} -- [1..2] = { frame, nameText, baseName, summon, dismiss, trade, buttons={}, slots={}, vitals={}, active=false }
local rosterFrame
local rosterCompanionSlot = 1
local tradeFrame
local tradeInfoText
local tradeGoldBox
local tradeSlotButtons = {}
local tradeOffer = {} -- [0..9] = { entry, count } or nil
local DEPOSIT_SLOTS = 10
local rosterRows = {}
local rosterData = {}
local stockUpdatePending = false
local syncElapsed = 0
-- Forward decl: toggleRoster / createButton call ensureBar before its definition.
local ensureBar
local hideTradeFrame
local showTradeFrame
local clearTradeSlots
local updateTradeSlotButton
local firstEmptyTradeSlot
local placeBagItemInTrade
local layoutBar
local setRowChrome
local anyCompanionActive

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

local function sendTrade(companionSlot)
    clearTradeSlots()
    if tradeGoldBox then
        tradeGoldBox:SetText("0")
    end
    send("Trade;" .. tostring(companionSlot or 1))
end

local ROLE_CYCLE = { "TANK", "HEALER", "DPS" }
local ROLE_LABEL = { TANK = "Tank", HEALER = "Heal", DPS = "DPS" }
local ROLE_BTN_W = 40
-- Cap the name so Tank/Heal/DPS stay readable left of Trade/Dismiss/Summon.
local NAME_MAX_W = 90
local ROLE_LEFT = 8 + NAME_MAX_W + 4

local function sendDismiss(companionSlot)
    send("Dismiss;" .. tostring(companionSlot or 1))
    if rosterFrame then
        rosterFrame:Hide()
    end
    if hideTradeFrame then
        hideTradeFrame()
    end
end

local function sendRole(companionSlot, role)
    send("Role;" .. tostring(companionSlot or 1) .. ";" .. tostring(role or "DPS"))
end

local function refreshRoleButtons(row)
    if not row or not row.roleBtns then
        return
    end
    local cur = string.upper(tostring(row.role or "DPS"))
    for i = 1, table.getn(ROLE_CYCLE) do
        local role = ROLE_CYCLE[i]
        local btn = row.roleBtns[role]
        if btn then
            if role == cur then
                btn:Disable()
                btn:SetText("|cffffd100" .. (ROLE_LABEL[role] or role) .. "|r")
            else
                btn:Enable()
                btn:SetText(ROLE_LABEL[role] or role)
            end
        end
    end
end

anyCompanionActive = function()
    for i = 1, NUM_COMPANIONS do
        if rows[i] and rows[i].active then
            return true
        end
    end
    return false
end

clearTradeSlots = function()
    for i = 0, DEPOSIT_SLOTS - 1 do
        tradeOffer[i] = nil
        updateTradeSlotButton(i)
    end
end

updateTradeSlotButton = function(index)
    local button = tradeSlotButtons[index]
    if not button then
        return
    end
    local offer = tradeOffer[index]
    if offer and offer.entry and offer.entry > 0 then
        local icon = GetItemIcon and GetItemIcon(offer.entry)
        button.icon:SetTexture(icon or "Interface\\Icons\\INV_Misc_QuestionMark")
        button.icon:SetVertexColor(1, 1, 1)
        if offer.count and offer.count > 1 then
            button.count:SetText(tostring(offer.count))
            button.count:Show()
        else
            button.count:SetText("")
            button.count:Hide()
        end
    else
        button.icon:SetTexture("Interface\\Buttons\\UI-Quickslot")
        button.icon:SetVertexColor(0.35, 0.35, 0.35)
        button.count:SetText("")
        button.count:Hide()
    end
end

firstEmptyTradeSlot = function()
    for i = 0, DEPOSIT_SLOTS - 1 do
        if not tradeOffer[i] then
            return i
        end
    end
    return nil
end

-- TBC: bag 0 backpack slot 1..n → server INVENTORY_SLOT_ITEM_START + (slot-1).
local function serverInvSlot(bag, slot)
    if bag == 0 then
        return 23 + slot - 1
    end
    if ContainerIDToInventoryID then
        return ContainerIDToInventoryID(bag, slot)
    end
    return nil
end

-- Find the container slot currently locked on the cursor (TBC has no GetCursorInfo item bag).
local function findLockedContainerItem()
    for bag = 0, 4 do
        local slots = GetContainerNumSlots and GetContainerNumSlots(bag) or 0
        for slot = 1, slots do
            local texture, count, locked = GetContainerItemInfo(bag, slot)
            if locked and texture then
                return bag, slot, count or 1
            end
        end
    end
    return nil
end

placeBagItemInTrade = function(bag, slot, tradeSlot)
    local invSlot = serverInvSlot(bag, slot)
    if not invSlot then
        return false
    end
    if tradeSlot == nil then
        tradeSlot = firstEmptyTradeSlot()
    end
    if tradeSlot == nil then
        return false
    end
    send("GiveItem;0;" .. tostring(invSlot) .. ";" .. tostring(tradeSlot))
    return true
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
    clearTradeSlots()
    if tradeInfoText then
        tradeInfoText:SetText("Companion money: " .. tostring(money)
            .. "  Free slots: " .. tostring(freeSlots)
            .. "\nDrag or shift-click bag items into the 10 slots, then Accept.")
    end
    if tradeGoldBox then
        tradeGoldBox:SetText("0")
    end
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
    if anyCompanionActive() then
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

local function isSpellSlot(row, slot)
    local data = row and row.slots[slot]
    return data ~= nil and data.action ~= 0
        and (data.actionType == ACT_ENABLED or data.actionType == ACT_DISABLED)
end

local function sendAction(companionSlot, barSlot)
    local target = UnitGUID("target") or "0"
    send("Action;" .. companionSlot .. ";" .. barSlot .. ";" .. target)
end

local function sendAutocast(companionSlot, barSlot)
    send("Autocast;" .. companionSlot .. ";" .. barSlot)
end

local function buttonTooltip(button)
    local slot = button.slot
    local row = button.row
    local data = row and row.slots[slot]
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
        if isSpellSlot(row, slot) then
            local state = data.actionType == ACT_ENABLED and "on" or "off"
            GameTooltip:AddLine("Autocast: " .. state .. " (right-click to toggle)", 0.7, 0.7, 0.7)
        end
    end
    GameTooltip:Show()
end

local function createButton(row, slot)
    local button = CreateFrame("Button", ADDON .. "R" .. row.index .. "B" .. slot, row.frame)
    button:SetWidth(BUTTON_SIZE)
    button:SetHeight(BUTTON_SIZE)
    button:SetFrameLevel(row.frame:GetFrameLevel() + 2)
    button.slot = slot
    button.row = row
    button.companionSlot = row.index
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

    local checked = button:CreateTexture(nil, "OVERLAY")
    checked:SetAllPoints(button)
    checked:SetTexture("Interface\\Buttons\\CheckButtonHilight")
    checked:SetBlendMode("ADD")
    checked:Hide()
    button.checked = checked

    local highlight = button:CreateTexture(nil, "HIGHLIGHT")
    highlight:SetPoint("TOPLEFT", button, "TOPLEFT", 2, -2)
    highlight:SetPoint("BOTTOMRIGHT", button, "BOTTOMRIGHT", -2, 2)
    highlight:SetTexture("Interface\\Buttons\\ButtonHilight-Square")
    highlight:SetBlendMode("ADD")

    -- Icon-only like PetActionButton; names stay on the tooltip.
    local label = button:CreateFontString(nil, "OVERLAY", "GameFontNormalSmall")
    label:SetPoint("CENTER", button, "CENTER", 0, 0)
    label:SetWidth(BUTTON_SIZE - 4)
    label:SetTextColor(1, 1, 1)
    label:SetShadowColor(0, 0, 0)
    label:SetShadowOffset(1, -1)
    label:Hide()
    button.label = label

    button:SetScript("OnClick", function(self, mouseButton)
        if mouseButton == "RightButton" and isSpellSlot(self.row, self.slot) then
            sendAutocast(self.companionSlot, self.slot)
        else
            sendAction(self.companionSlot, self.slot)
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
                    send("Summon;" .. tostring(rosterCompanionSlot) .. ";" .. self.charName)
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

local function toggleRoster(companionSlot)
    ensureBar()
    if not rosterFrame then
        return
    end
    if rosterFrame:IsShown() and rosterCompanionSlot == companionSlot then
        hideRoster()
        return
    end
    rosterCompanionSlot = companionSlot or 1
    requestRoster()
    refreshRosterRows()
    local row = rows[rosterCompanionSlot]
    if row and row.summon then
        rosterFrame:ClearAllPoints()
        rosterFrame:SetPoint("TOPRIGHT", row.summon, "BOTTOMRIGHT", 0, -2)
    end
    rosterFrame:Show()
end

local function vitalColor(kind)
    if kind == "health" then
        return 0.0, 0.8, 0.0
    end
    if kind == "xp" then
        return 0.58, 0.0, 0.83
    end
    if ManaBarColor then
        local idx = (kind == "mana" and 0) or (kind == "rage" and 1) or (kind == "focus" and 2) or 0
        local c = ManaBarColor[idx]
        if c then
            return c.r, c.g, c.b
        end
    end
    if kind == "rage" then
        return 1.0, 0.0, 0.0
    end
    if kind == "focus" then
        return 1.0, 0.5, 0.25
    end
    return 0.0, 0.0, 1.0
end

local function threatColor(status)
    if status == 3 then
        return 0.0, 0.8, 0.0
    end
    if status == 2 then
        return 1.0, 1.0, 0.0
    end
    if status == 1 then
        return 1.0, 0.5, 0.0
    end
    return 0.9, 0.1, 0.1
end

local function clearVitals(row)
    if not row or not row.vitals then
        return
    end
    for i = 1, table.getn(VITAL_ORDER) do
        local barFrame = row.vitals[VITAL_ORDER[i]]
        if barFrame then
            barFrame:SetMinMaxValues(0, 1)
            barFrame:SetValue(0)
            if barFrame.text then
                barFrame.text:SetText("")
            end
            barFrame:Hide()
        end
    end
    if row.threatBar then
        row.threatBar:SetMinMaxValues(0, 100)
        row.threatBar:SetValue(0)
        if row.threatBar.text then
            row.threatBar.text:SetText("")
        end
        row.threatBar:Hide()
    end
    row.threatPct = 0
    for i = 1, table.getn(VITAL_ORDER) do
        local barFrame = row.vitals[VITAL_ORDER[i]]
        if barFrame then
            barFrame.vitalMax = nil
        end
    end
end

local function showVitals(row)
    if not row or not row.vitals then
        return
    end
    for i = 1, table.getn(VITAL_ORDER) do
        local barFrame = row.vitals[VITAL_ORDER[i]]
        if barFrame then
            barFrame:Show()
        end
    end
    if row.threatBar then
        row.threatBar:Show()
    end
end

local function slotShown(row, slot)
    if not row.active then
        return false
    end
    if COMMAND_NAMES[slot] then
        return true
    end
    local data = row.slots[slot]
    return data ~= nil and data.action ~= 0
end

local function layoutHeader(row)
    local prev
    local right = 8 + NAME_MAX_W + 4
    if row.roleBtns then
        for i = 1, table.getn(ROLE_CYCLE) do
            local btn = row.roleBtns[ROLE_CYCLE[i]]
            if btn then
                btn:ClearAllPoints()
                if row.active then
                    if i == 1 then
                        btn:SetPoint("TOPLEFT", row.frame, "TOPLEFT", ROLE_LEFT, -2)
                    else
                        btn:SetPoint("LEFT", prev, "RIGHT", 2, 0)
                    end
                    btn:Show()
                    prev = btn
                else
                    btn:Hide()
                end
            end
        end
        if row.active then
            right = ROLE_LEFT + table.getn(ROLE_CYCLE) * (ROLE_BTN_W + 2)
        end
    end
    local function chain(btn, w, show)
        if not btn then
            return
        end
        btn:ClearAllPoints()
        if show then
            if prev then
                btn:SetPoint("LEFT", prev, "RIGHT", 2, 0)
            else
                btn:SetPoint("TOPLEFT", row.frame, "TOPLEFT", right, -2)
            end
            btn:Show()
            prev = btn
            right = right + w + 2
        else
            btn:Hide()
        end
    end
    chain(row.playAs, 40, row.active)
    chain(row.trade, 48, row.active)
    chain(row.dismiss, 56, row.active)
    chain(row.summon, 56, true)
    row.headerRight = right + 6
end

local function layoutVitals(row)
    local y = HEADER_H
    if row.vitals then
        for i = 1, table.getn(VITAL_ORDER) do
            local sb = row.vitals[VITAL_ORDER[i]]
            if sb then
                sb:ClearAllPoints()
                if row.active and sb.vitalMax and sb.vitalMax > 1 then
                    sb:SetPoint("TOPLEFT", row.frame, "TOPLEFT", 8, -y)
                    sb:Show()
                    y = y + VITAL_BAR_H + VITAL_BAR_GAP
                else
                    sb:Hide()
                end
            end
        end
    end
    if row.threatBar then
        row.threatBar:ClearAllPoints()
        if row.active and (row.threatPct or 0) > 0 then
            row.threatBar:SetPoint("TOPLEFT", row.frame, "TOPLEFT", 8, -y)
            row.threatBar:Show()
            y = y + THREAT_BAR_H
        else
            row.threatBar:Hide()
        end
    end
    row.vitalBottom = y
end

local function layoutActions(row)
    local x = ACTION_LEFT
    local step = BUTTON_SIZE + BUTTON_GAP
    local shown = 0
    for slot = 1, 10 do
        local button = row.buttons[slot]
        if button then
            button:ClearAllPoints()
            if slotShown(row, slot) then
                button:SetPoint("TOPLEFT", row.frame, "TOPLEFT", x, -HEADER_H)
                button:Show()
                x = x + step
                shown = shown + 1
            else
                button:Hide()
            end
        end
    end
    row.actionRight = shown > 0 and (x + 6) or ACTION_LEFT
end

local function layoutRow(row)
    if not row or not row.frame then
        return
    end
    layoutHeader(row)
    layoutVitals(row)
    layoutActions(row)
    if row.active then
        local vitalH = (row.vitalBottom or HEADER_H) - HEADER_H
        local body = ACTION_GRID_H
        if vitalH > body then
            body = vitalH
        end
        row.frame:SetHeight(HEADER_H + body + 4)
    else
        row.frame:SetHeight(ROW_IDLE_H)
    end
    local width = row.headerRight or 160
    if row.actionRight and row.actionRight > width then
        width = row.actionRight
    end
    row.frame:SetWidth(width)
end

setRowChrome = function(row, isActive)
    if not row then
        return
    end
    row.active = isActive and true or false
    if isActive then
        refreshRoleButtons(row)
    else
        clearVitals(row)
    end
    layoutBar()
end

layoutBar = function()
    if not bar then
        return
    end
    local y = 0
    local width = 160
    for i = 1, NUM_COMPANIONS do
        local row = rows[i]
        if row then
            layoutRow(row)
            row.frame:ClearAllPoints()
            row.frame:SetPoint("TOPLEFT", bar, "TOPLEFT", 0, -y)
            y = y + row.frame:GetHeight()
            if row.frame:GetWidth() > width then
                width = row.frame:GetWidth()
            end
        end
    end
    bar:SetWidth(width)
    bar:SetHeight(math.max(ROW_IDLE_H, y))
end

local function buildCompanionRow(index)
    local row = {
        index = index,
        buttons = {},
        slots = {},
        vitals = {},
        active = false,
    }
    local frame = CreateFrame("Frame", ADDON .. "Row" .. index, bar)
    -- Width is rewritten by layoutRow to the header or the button row.
    frame:SetWidth(160)
    frame:SetHeight(ROW_IDLE_H)
    row.frame = frame

    local background = frame:CreateTexture(nil, "BACKGROUND")
    background:SetAllPoints(frame)
    background:SetTexture(0, 0, 0)
    background:SetAlpha(0.72)

    local label = (index == 1) and "Companion (left)" or "Companion (right)"
    row.nameText = frame:CreateFontString(nil, "OVERLAY", "GameFontNormalSmall")
    row.nameText:SetPoint("TOPLEFT", frame, "TOPLEFT", 8, -4)
    row.nameText:SetWidth(NAME_MAX_W)
    row.nameText:SetJustifyH("LEFT")
    row.nameText:SetText(label)

    -- Header: name | Tank Heal DPS | Trade Dismiss Summon. Body: vitals left, pet buttons right.
    row.summon = CreateFrame("Button", ADDON .. "Summon" .. index, frame, "UIPanelButtonTemplate")
    row.summon:SetWidth(56)
    row.summon:SetHeight(16)
    row.summon:SetPoint("TOPLEFT", frame, "TOPLEFT", 8 + NAME_MAX_W + 4, -2)
    row.summon:SetText("Summon")
    row.summon:SetScript("OnClick", function()
        toggleRoster(index)
    end)

    row.dismiss = CreateFrame("Button", ADDON .. "Dismiss" .. index, frame, "UIPanelButtonTemplate")
    row.dismiss:SetWidth(56)
    row.dismiss:SetHeight(16)
    row.dismiss:SetPoint("RIGHT", row.summon, "LEFT", -2, 0)
    row.dismiss:SetText("Dismiss")
    row.dismiss:SetScript("OnClick", function()
        sendDismiss(index)
    end)
    row.dismiss:Hide()

    row.trade = CreateFrame("Button", ADDON .. "Trade" .. index, frame, "UIPanelButtonTemplate")
    row.trade:SetWidth(48)
    row.trade:SetHeight(16)
    row.trade:SetPoint("RIGHT", row.dismiss, "LEFT", -2, 0)
    row.trade:SetText("Trade")
    row.trade:SetScript("OnClick", function()
        sendTrade(index)
    end)
    row.trade:Hide()

    -- Loading-screen handoff: play as this companion (SMSG_NEW_WORLD → WORLDPORT_ACK).
    row.playAs = CreateFrame("Button", ADDON .. "PlayAs" .. index, frame, "UIPanelButtonTemplate")
    row.playAs:SetWidth(40)
    row.playAs:SetHeight(16)
    row.playAs:SetPoint("RIGHT", row.trade, "LEFT", -2, 0)
    row.playAs:SetText("Play")
    row.playAs:SetScript("OnClick", function()
        send("PlayAs;" .. tostring(index))
    end)
    row.playAs:Hide()

    -- Party role: Tank / Heal / DPS left of the action chrome (not stacked under Trade).
    row.role = "DPS"
    row.roleBtns = {}
    local prevRole
    for i = 1, table.getn(ROLE_CYCLE) do
        local role = ROLE_CYCLE[i]
        local btn = CreateFrame("Button", ADDON .. "Role" .. index .. role, frame, "UIPanelButtonTemplate")
        btn:SetWidth(ROLE_BTN_W)
        btn:SetHeight(16)
        if prevRole then
            btn:SetPoint("LEFT", prevRole, "RIGHT", 2, 0)
        else
            btn:SetPoint("TOPLEFT", frame, "TOPLEFT", ROLE_LEFT, -2)
        end
        btn:SetText(ROLE_LABEL[role] or role)
        btn.role = role
        btn:SetFrameLevel(frame:GetFrameLevel() + 3)
        btn:SetScript("OnClick", function(self)
            row.role = self.role
            refreshRoleButtons(row)
            sendRole(index, self.role)
        end)
        btn:Hide()
        row.roleBtns[role] = btn
        prevRole = btn
    end
    if prevRole then
        row.playAs:ClearAllPoints()
        row.playAs:SetPoint("LEFT", prevRole, "RIGHT", 2, 0)
        row.trade:ClearAllPoints()
        row.trade:SetPoint("LEFT", row.playAs, "RIGHT", 2, 0)
        row.dismiss:ClearAllPoints()
        row.dismiss:SetPoint("LEFT", row.trade, "RIGHT", 2, 0)
        row.summon:ClearAllPoints()
        row.summon:SetPoint("LEFT", row.dismiss, "RIGHT", 2, 0)
    end
    -- Back-compat alias used by older SavedVariables / notes.
    row.roleBtn = row.roleBtns.DPS

    -- StatusBars: health…xp + threat, left column beside the action grid.
    for i = 1, table.getn(VITAL_ORDER) do
        local kind = VITAL_ORDER[i]
        local sb = CreateFrame("StatusBar", ADDON .. "R" .. index .. "Vital_" .. kind, frame)
        sb:SetWidth(VITAL_WIDTH)
        sb:SetHeight(VITAL_BAR_H)
        sb:SetPoint("TOPLEFT", frame, "TOPLEFT", 8, -(HEADER_H + (i - 1) * (VITAL_BAR_H + VITAL_BAR_GAP)))
        sb:SetStatusBarTexture("Interface\\TargetingFrame\\UI-StatusBar")
        local r, g, b = vitalColor(kind)
        sb:SetStatusBarColor(r, g, b)
        local bg = sb:CreateTexture(nil, "BACKGROUND")
        bg:SetAllPoints(sb)
        bg:SetTexture("Interface\\TargetingFrame\\UI-StatusBar")
        bg:SetVertexColor(0, 0, 0)
        bg:SetAlpha(0.55)
        local text = sb:CreateFontString(nil, "OVERLAY", "TextStatusBarText")
        text:SetPoint("CENTER", sb, "CENTER", 0, 0)
        sb.text = text
        sb.kind = kind
        sb:SetMinMaxValues(0, 1)
        sb:SetValue(0)
        sb:Hide()
        row.vitals[kind] = sb
    end
    do
        local threatY = -(HEADER_H + table.getn(VITAL_ORDER) * (VITAL_BAR_H + VITAL_BAR_GAP))
        local sb = CreateFrame("StatusBar", ADDON .. "R" .. index .. "Threat", frame)
        sb:SetWidth(VITAL_WIDTH)
        sb:SetHeight(THREAT_BAR_H)
        sb:SetPoint("TOPLEFT", frame, "TOPLEFT", 8, threatY)
        sb:SetStatusBarTexture("Interface\\TargetingFrame\\UI-StatusBar")
        sb:SetStatusBarColor(0.9, 0.1, 0.1)
        local bg = sb:CreateTexture(nil, "BACKGROUND")
        bg:SetAllPoints(sb)
        bg:SetTexture("Interface\\TargetingFrame\\UI-StatusBar")
        bg:SetVertexColor(0, 0, 0)
        bg:SetAlpha(0.55)
        local text = sb:CreateFontString(nil, "OVERLAY", "TextStatusBarText")
        text:SetPoint("CENTER", sb, "CENTER", 0, 0)
        sb.text = text
        sb:SetMinMaxValues(0, 100)
        sb:SetValue(0)
        sb:Hide()
        row.threatBar = sb
    end

    local ok, err = pcall(function()
        local step = BUTTON_SIZE + BUTTON_GAP
        for slot = 1, 10 do
            local button = createButton(row, slot)
            local column = (slot - 1) % 5
            local brow = math.floor((slot - 1) / 5)
            button:SetPoint("TOPLEFT", frame, "TOPLEFT", ACTION_LEFT + column * step, -(HEADER_H + brow * step))
            row.buttons[slot] = button
            button:Hide()
        end
    end)
    if not ok then
        CompanionPartyBarDB.buildError = tostring(err)
        DEFAULT_CHAT_FRAME:AddMessage("CompanionPartyBar button build failed: " .. tostring(err))
    end
    rows[index] = row
    return row
end

ensureBar = function()
    if bar then
        return
    end
    bar = CreateFrame("Frame", ADDON .. "Frame", UIParent)
    bar:SetWidth(160)
    bar:SetHeight(ROW_IDLE_H * NUM_COMPANIONS)
    bar:SetFrameStrata("HIGH")
    bar:SetFrameLevel(20)
    bar:SetClampedToScreen(true)
    bar:SetMovable(true)
    bar:EnableMouse(true)
    bar:RegisterForDrag("LeftButton")

    for i = 1, NUM_COMPANIONS do
        buildCompanionRow(i)
    end
    CompanionPartyBarDB.buttonsBuilt = 0
    for i = 1, NUM_COMPANIONS do
        CompanionPartyBarDB.buttonsBuilt = CompanionPartyBarDB.buttonsBuilt + table.getn(rows[i].buttons)
    end
    layoutBar()

    -- Addon deposit UI — never open the stock trade panel; companion is not a live player.
    tradeFrame = CreateFrame("Frame", ADDON .. "TradeFrame", UIParent)
    tradeFrame:SetWidth(280)
    tradeFrame:SetHeight(220)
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
    tradeInfoText:SetPoint("TOPLEFT", tradeFrame, "TOPLEFT", 10, -26)
    tradeInfoText:SetWidth(260)
    tradeInfoText:SetJustifyH("LEFT")
    for i = 0, DEPOSIT_SLOTS - 1 do
        local button = CreateFrame("Button", ADDON .. "TradeSlot" .. i, tradeFrame)
        button:SetWidth(36)
        button:SetHeight(36)
        local col = i % 5
        local row = math.floor(i / 5)
        button:SetPoint("TOPLEFT", tradeFrame, "TOPLEFT", 16 + col * 50, -58 - row * 42)
        button:RegisterForClicks("LeftButtonUp", "RightButtonUp")
        button:RegisterForDrag("LeftButton")
        local bg = button:CreateTexture(nil, "BACKGROUND")
        bg:SetAllPoints(button)
        bg:SetTexture(0.12, 0.12, 0.12)
        local icon = button:CreateTexture(nil, "ARTWORK")
        icon:SetPoint("TOPLEFT", button, "TOPLEFT", 2, -2)
        icon:SetPoint("BOTTOMRIGHT", button, "BOTTOMRIGHT", -2, 2)
        icon:SetTexture("Interface\\Buttons\\UI-Quickslot")
        icon:SetVertexColor(0.35, 0.35, 0.35)
        button.icon = icon
        local count = button:CreateFontString(nil, "OVERLAY", "NumberFontNormal")
        count:SetPoint("BOTTOMRIGHT", button, "BOTTOMRIGHT", -2, 2)
        count:Hide()
        button.count = count
        button.tradeIndex = i
        button:SetScript("OnClick", function(self)
            if CursorHasItem and CursorHasItem() then
                local bag, slot = findLockedContainerItem()
                if bag ~= nil then
                    placeBagItemInTrade(bag, slot, self.tradeIndex)
                    if ClearCursor then
                        ClearCursor()
                    end
                end
                return
            end
            if tradeOffer[self.tradeIndex] then
                send("GiveClear;" .. tostring(self.tradeIndex))
            end
        end)
        button:SetScript("OnReceiveDrag", function(self)
            if CursorHasItem and CursorHasItem() then
                local bag, slot = findLockedContainerItem()
                if bag ~= nil then
                    placeBagItemInTrade(bag, slot, self.tradeIndex)
                    if ClearCursor then
                        ClearCursor()
                    end
                end
            end
        end)
        tradeSlotButtons[i] = button
        updateTradeSlotButton(i)
    end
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
        clearTradeSlots()
        if tradeGoldBox then
            tradeGoldBox:SetText("0")
        end
        hideTradeFrame()
    end)
    tradeFrame:Hide()

    -- Parent to UIParent (not bar) so State refresh / bar height changes cannot clip or drop it.
    -- Anchor under Summon so the mouse path from the button stays inside the menu hit area.
    rosterFrame = CreateFrame("Frame", ADDON .. "Roster", UIParent)
    rosterFrame:SetWidth(ROSTER_WIDTH)
    rosterFrame:SetHeight(ROSTER_HEADER + ROSTER_PAD * 2 + ROSTER_ROW_HEIGHT)
    local anchorSummon = rows[1] and rows[1].summon or bar
    rosterFrame:SetPoint("TOPRIGHT", anchorSummon, "BOTTOMRIGHT", 0, -2)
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

    restorePosition()
    for i = 1, NUM_COMPANIONS do
        setRowChrome(rows[i], false)
    end
    layoutBar()
    bar:Hide()
end

local function modeActive(row, slot)
    if COMMAND_ID[slot] ~= nil then
        return (row.commandState or 1) == COMMAND_ID[slot]
    end
    if REACT_ID[slot] ~= nil then
        return (row.reactState or 1) == REACT_ID[slot]
    end
    return false
end

local function updateButton(row, slot)
    local button = row and row.buttons[slot]
    local data = row and row.slots[slot]
    local command = COMMAND_NAMES[slot]
    if not button or not data then
        return
    end
    button.border:SetVertexColor(1, 1, 1)
    button.label:Hide()
    if command then
        button.icon:SetTexture(COMMAND_ICONS[slot])
        button:Enable()
        if modeActive(row, slot) then
            button.background:SetVertexColor(0.45, 0.32, 0.05)
            button.icon:SetVertexColor(1, 1, 1)
            button.icon:SetAlpha(1)
            button.border:SetVertexColor(1, 0.82, 0)
            button.checked:Show()
        else
            button.background:SetVertexColor(0.12, 0.12, 0.12)
            button.icon:SetVertexColor(0.55, 0.55, 0.55)
            button.icon:SetAlpha(0.55)
            button.border:SetVertexColor(0.4, 0.4, 0.4)
            button.checked:Hide()
        end
    elseif data.action ~= 0 then
        local spellName, _, spellIcon = GetSpellInfo(data.action)
        button.icon:SetTexture(spellIcon or "Interface\\Icons\\INV_Misc_QuestionMark")
        button:Enable()
        button.background:SetVertexColor(0.12, 0.12, 0.12)
        button.icon:SetVertexColor(1, 1, 1)
        button.checked:Hide()
        if data.actionType == ACT_ENABLED then
            -- Autocast on: gold edge like the stock pet bar's AutoCastable shine.
            button.border:SetVertexColor(1, 0.82, 0)
            button.icon:SetAlpha(spellName and 1 or 0.35)
        else
            button.icon:SetAlpha(spellName and 0.85 or 0.35)
        end
    else
        button.icon:SetTexture("Interface\\Buttons\\UI-Quickslot")
        button:Disable()
        button.background:SetVertexColor(0.08, 0.08, 0.08)
        button.icon:SetVertexColor(0.35, 0.35, 0.35)
        button.icon:SetAlpha(0.25)
        button.checked:Hide()
    end
end

local function deactivateRow(companionSlot)
    -- Do not hideRoster here: idle State sync must not close an open summon menu.
    ensureBar()
    local row = rows[companionSlot]
    if not row then
        return
    end
    local label = (companionSlot == 1) and "Companion (left)" or "Companion (right)"
    row.baseName = nil
    row.level = nil
    row.nameText:SetText(label)
    row.slots = {}
    setRowChrome(row, false)
    layoutBar()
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
    local companionSlot = tonumber(fields[2])
    if companionSlot == nil or companionSlot < 1 or companionSlot > NUM_COMPANIONS then
        return
    end
    local row = rows[companionSlot]
    if not row then
        return
    end
    if fields[3] ~= "1" then
        deactivateRow(companionSlot)
        return
    end
    local fieldCount = table.getn(fields)
    if fieldCount ~= 14 and fieldCount ~= 16 then
        return
    end
    for slot = 1, 10 do
        local action, actionType = string.match(fields[slot + 4], "^(%d+),(%d+)$")
        if not action then
            return
        end
        row.slots[slot] = {
            action = tonumber(action),
            actionType = tonumber(actionType),
        }
    end
    if fieldCount == 16 then
        row.commandState = tonumber(fields[15]) or 1
        row.reactState = tonumber(fields[16]) or 1
    else
        row.commandState = 1
        row.reactState = 1
    end
    syncElapsed = 0
    row.baseName = fields[4] or ("Companion " .. companionSlot)
    if row.level then
        row.nameText:SetText(row.baseName .. "  Lv " .. row.level)
    else
        row.nameText:SetText(row.baseName)
    end
    setRowChrome(row, true)
    for slot = 1, 10 do
        updateButton(row, slot)
    end
    layoutBar()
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

-- Threat;<slot>;pct;status (3 tanking / 2 high / 1 mid / 0 low)
local function handleThreat(message)
    CompanionPartyBarDB.lastThreat = message
    local fields = splitState(message)
    if fields[1] ~= "Threat" then
        return
    end
    ensureBar()
    local companionSlot = tonumber(fields[2])
    if companionSlot == nil or companionSlot < 1 or companionSlot > NUM_COMPANIONS then
        return
    end
    local row = rows[companionSlot]
    if not row or not row.threatBar then
        return
    end
    local pct = tonumber(fields[3]) or 0
    local status = tonumber(fields[4]) or 0
    if pct < 0 then
        pct = 0
    end
    if pct > 100 then
        pct = 100
    end
    row.threatPct = pct
    row.threatBar:SetMinMaxValues(0, 100)
    row.threatBar:SetValue(pct)
    local r, g, b = threatColor(status)
    row.threatBar:SetStatusBarColor(r, g, b)
    if row.threatBar.text then
        if pct > 0 then
            row.threatBar.text:SetText(math.floor(pct + 0.5) .. "%")
        else
            row.threatBar.text:SetText("")
        end
    end
    layoutBar()
end

-- Vitals;<slot>;hp;maxHp;mana;maxMana;rage;maxRage;focus;maxFocus;level;xp;nextXp
local function handleVitals(message)
    CompanionPartyBarDB.lastVitals = message
    local fields = splitState(message)
    if fields[1] ~= "Vitals" then
        return
    end
    ensureBar()
    local companionSlot = tonumber(fields[2])
    if companionSlot == nil or companionSlot < 1 or companionSlot > NUM_COMPANIONS then
        return
    end
    local row = rows[companionSlot]
    if not row or not row.vitals then
        return
    end
    local level = tonumber(fields[11]) or 0
    local xp = tonumber(fields[12]) or 0
    local nextXp = tonumber(fields[13]) or 0
    row.level = level
    if row.baseName and level > 0 then
        row.nameText:SetText(row.baseName .. "  Lv " .. level)
    end
    local values = {
        health = { tonumber(fields[3]) or 0, tonumber(fields[4]) or 1 },
        mana = { tonumber(fields[5]) or 0, tonumber(fields[6]) or 0 },
        rage = { tonumber(fields[7]) or 0, tonumber(fields[8]) or 0 },
        focus = { tonumber(fields[9]) or 0, tonumber(fields[10]) or 0 },
        xp = { xp, nextXp },
    }
    for i = 1, table.getn(VITAL_ORDER) do
        local kind = VITAL_ORDER[i]
        local sb = row.vitals[kind]
        local pair = values[kind]
        if sb and pair then
            local cur = pair[1]
            local maxv = pair[2]
            sb.vitalMax = maxv
            if maxv > 1 then
                if cur < 0 then
                    cur = 0
                end
                if cur > maxv then
                    cur = maxv
                end
                sb:SetMinMaxValues(0, maxv)
                sb:SetValue(cur)
                if sb.text then
                    sb.text:SetText(math.floor(cur + 0.5) .. "/" .. math.floor(maxv + 0.5))
                end
            end
        end
    end
    layoutBar()
end

local function handleTradeSlot(message)
    local fields = splitState(message)
    if fields[1] ~= "TradeSlot" then
        return
    end
    local index = tonumber(fields[2])
    local entry = tonumber(fields[3]) or 0
    local count = tonumber(fields[4]) or 0
    if index == nil or index < 0 or index >= DEPOSIT_SLOTS then
        return
    end
    if entry > 0 then
        tradeOffer[index] = { entry = entry, count = count }
    else
        tradeOffer[index] = nil
    end
    updateTradeSlotButton(index)
end

local function handleTradeDone(message)
    CompanionPartyBarDB.lastTradeDone = message
    clearTradeSlots()
    if tradeGoldBox then
        tradeGoldBox:SetText("0")
    end
    hideTradeFrame()
end

-- Role;<slot>;TANK|HEALER|DPS
local function handleRole(message)
    CompanionPartyBarDB.lastRole = message
    local fields = splitState(message)
    if fields[1] ~= "Role" then
        return
    end
    ensureBar()
    local companionSlot = tonumber(fields[2])
    if companionSlot == nil or companionSlot < 1 or companionSlot > NUM_COMPANIONS then
        return
    end
    local row = rows[companionSlot]
    if not row or not row.roleBtns then
        return
    end
    local role = string.upper(tostring(fields[3] or "DPS"))
    if ROLE_LABEL[role] == nil then
        role = "DPS"
    end
    row.role = role
    refreshRoleButtons(row)
end

local playedName
local reapplyNameUntil = 0

local function applyPlayedName()
    if not playedName then
        return
    end
    if PlayerName and PlayerName.SetText and PlayerName:GetText() ~= playedName then
        PlayerName:SetText(playedName)
    end
    if PlayerFrame and PlayerFrame.name and PlayerFrame.name.SetText
            and PlayerFrame.name:GetText() ~= playedName then
        PlayerFrame.name:SetText(playedName)
    end
end

local function holdPlayedName()
    if GetTime then
        reapplyNameUntil = GetTime() + 5
    end
    applyPlayedName()
end

local function refreshActionButton(button)
    if not button then
        return
    end
    local previous = this
    this = button
    local name = button.GetName and button:GetName() or ""
    if string.find(name, "Bonus") and BonusActionButton_Update then
        BonusActionButton_Update()
    elseif ActionButton_Update then
        ActionButton_Update()
    end
    if ActionButton_UpdateState then
        ActionButton_UpdateState()
    end
    this = previous
end

local ACTION_BARS = {
    "ActionButton",
    "BonusActionButton",
    "MultiBarBottomLeftButton",
    "MultiBarBottomRightButton",
    "MultiBarRightButton",
    "MultiBarLeftButton",
}

local function refreshActionBars()
    for bar = 1, table.getn(ACTION_BARS) do
        for slot = 1, 12 do
            refreshActionButton(getglobal(ACTION_BARS[bar] .. slot))
        end
    end
end

if UnitFrame_Update then
    local originalUnitFrameUpdate = UnitFrame_Update
    UnitFrame_Update = function()
        originalUnitFrameUpdate()
        if this == PlayerFrame then
            applyPlayedName()
        end
    end
end

-- UNIT_NAME_UPDATE writes UnitName("player") straight onto the frame, past UnitFrame_Update.
if UnitFrame_OnEvent then
    local originalUnitFrameOnEvent = UnitFrame_OnEvent
    UnitFrame_OnEvent = function(frameEvent)
        originalUnitFrameOnEvent(frameEvent)
        if this == PlayerFrame then
            applyPlayedName()
        end
    end
end

local function handleAddonMessage(message)
    if string.sub(message, 1, 7) == "Played;" then
        playedName = string.sub(message, 8)
        holdPlayedName()
        refreshActionBars()
    elseif string.sub(message, 1, 6) == "State;" then
        handleState(message)
    elseif string.sub(message, 1, 7) == "Vitals;" then
        handleVitals(message)
    elseif string.sub(message, 1, 7) == "Threat;" then
        handleThreat(message)
    elseif string.sub(message, 1, 5) == "Role;" then
        handleRole(message)
    elseif string.sub(message, 1, 7) == "Roster;" then
        handleRoster(message)
    elseif string.sub(message, 1, 8) == "TradeUI;" then
        handleTradeUi(message)
    elseif string.sub(message, 1, 10) == "TradeSlot;" then
        handleTradeSlot(message)
    elseif string.sub(message, 1, 10) == "TradeDone;" then
        -- "TradeDone;" is 10 chars — sub(1,9) never matched, so slots stayed filled after Accept.
        handleTradeDone(message)
    else
        handleState(message)
    end
end

-- Shift-click bag item → GiveItem into first empty deposit slot.
local function tryGiveFromContainer(bag, slot)
    if not tradeFrame or not tradeFrame:IsShown() then
        return false
    end
    if not IsShiftKeyDown or not IsShiftKeyDown() then
        return false
    end
    return placeBagItemInTrade(bag, slot, nil)
end

local hookedContainers = false
local function hookContainerClicks()
    if hookedContainers then
        return
    end
    hookedContainers = true
    if ContainerFrameItemButton_OnModifiedClick then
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
            "CompanionPartyBar loaded=yes active=" .. tostring(anyCompanionActive())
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
events:RegisterEvent("UNIT_NAME_UPDATE")

events:SetScript("OnEvent", function(_, event, arg1, arg2)
    if event == "CHAT_MSG_ADDON" then
        if arg1 == PREFIX then
            handleAddonMessage(arg2)
        end
        return
    end
    if event == "UNIT_NAME_UPDATE" then
        if arg1 == "player" then
            applyPlayedName()
        end
        return
    end
    if event == "PLAYER_ENTERING_WORLD" and playedName then
        holdPlayedName()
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
    if playedName and GetTime and GetTime() < reapplyNameUntil then
        applyPlayedName()
    end
    self.elapsed = (self.elapsed or 0) + elapsed
    syncElapsed = syncElapsed + elapsed
    if self.elapsed < 0.5 then
        return
    end
    self.elapsed = 0
    -- Skip enable spam while the summon menu is open — it used to force State idle and drop the menu.
    if not anyCompanionActive() and syncElapsed >= 2 and not rosterIsOpen() then
        syncElapsed = 0
        requestState()
    elseif rosterIsOpen() then
        syncElapsed = 0
    end
    if anyCompanionActive() and PetActionBarFrame and PetActionBarFrame:IsShown()
            and not (InCombatLockdown and InCombatLockdown()) then
        PetActionBarFrame:Hide()
    end
end)

-- The stock Share button stays off unless you are in a party. A summoned companion is the share target.
local function enableCompanionShare()
    if not anyCompanionActive() or not GetQuestLogPushable or not GetQuestLogPushable() then
        return
    end
    if QuestLogFrameShareButton and QuestLogFrameShareButton.Enable then
        QuestLogFrameShareButton:Enable()
    end
end

if QuestLog_UpdateQuestDetails then
    local originalQuestLogDetails = QuestLog_UpdateQuestDetails
    QuestLog_UpdateQuestDetails = function(doNotScroll)
        originalQuestLogDetails(doNotScroll)
        enableCompanionShare()
    end
end
