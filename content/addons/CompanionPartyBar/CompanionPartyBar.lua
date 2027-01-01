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
local NUM_COMPANIONS = 9
-- The server says how many places are open ("Slots;<n>;<raid>"): four, or nine in a raid. The second party has its own row.
local PARTY_COMPANIONS = 4
local openPlaces = PARTY_COMPANIONS
local inRaid = false
local PORTRAIT_SIZE = 28
local PORTRAIT_GAP = 2
-- Tooltip order: health, mana, rage, focus, xp. Bars are not drawn.
local VITAL_ORDER = { "health", "mana", "rage", "focus", "xp" }
local rows = {} -- [1..9] portraits under PlayerFrame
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
local toggleRoster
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

-- Container bag and slot -> bag and slot as the server counts: the backpack is bag 0 from slot 23, the four bags are 19..22.
local function serverPlace(bag, slot)
    if bag == 0 then
        return 0, 23 + slot - 1
    end
    return 18 + bag, slot - 1
end

-- The container slot of the item on the cursor. Its slot is locked, but so can others be: the link tells them apart.
local function findCursorItem()
    if not CursorHasItem or not CursorHasItem() then
        return nil
    end
    local cursorLink
    if GetCursorInfo then
        local kind, _, link = GetCursorInfo()
        if kind == "item" then
            cursorLink = link
        end
    end
    for bag = 0, 4 do
        local slots = GetContainerNumSlots and GetContainerNumSlots(bag) or 0
        for slot = 1, slots do
            local texture, _, locked = GetContainerItemInfo(bag, slot)
            if locked and texture and (not cursorLink or GetContainerItemLink(bag, slot) == cursorLink) then
                return bag, slot
            end
        end
    end
    return nil
end

-- The client does not tell how much of a stack is on the cursor.
local splitBag, splitSlot, splitCount
hooksecurefunc("SplitContainerItem", function(bag, slot, count)
    splitBag, splitSlot, splitCount = bag, slot, count
end)
hooksecurefunc("PickupContainerItem", function()
    splitCount = nil
end)

-- What was dropped, by its place as the server counts, until the server says that it has gone.
local gifts = {}

local function giftKey(bag, slot)
    return bag .. ";" .. slot
end

-- "Given;<bag>;<slot>;<count>". The link of the client has the full name and the color, also "of the Bear".
local function reportGift(message)
    local _, _, bag, slot, count = string.find(message, "^Given;(%d+);(%d+);(%d+)$")
    local gift = bag and gifts[giftKey(bag, slot)]
    if not gift then
        return
    end
    gifts[giftKey(bag, slot)] = nil
    local amount = tonumber(count) > 1 and "x" .. count or ""
    DEFAULT_CHAT_FRAME:AddMessage("Traded " .. gift.link .. amount .. " with " .. gift.name .. ".", 1, 1, 0)
end

-- The item on the cursor goes to this companion at once. The server answers, also when it cannot take it.
local function giveCursorItem(row)
    local bag, slot = findCursorItem()
    if not bag or not row or not row.active then
        return false
    end
    local count = 0
    if splitCount and splitBag == bag and splitSlot == slot then
        count = splitCount
    end
    local serverBag, serverSlot = serverPlace(bag, slot)
    local link = GetContainerItemLink(bag, slot)
    gifts[giftKey(serverBag, serverSlot)] = link and { link = link, name = row.baseName or "your companion" } or nil
    send("Give;" .. row.index .. ";" .. serverBag .. ";" .. serverSlot .. ";" .. count)
    ClearCursor()
    return true
end

-- The companion behind a unit such as "target". Its body is a creature with the name of the character.
local function rowOfUnit(unit)
    if not unit or not UnitExists(unit) or UnitIsPlayer(unit) then
        return nil
    end
    local name = UnitName(unit)
    for i = 1, NUM_COMPANIONS do
        local row = rows[i]
        if row and row.active and row.baseName and row.baseName == name then
            return row
        end
    end
    return nil
end

-- Unit frames call this for a click with an item. For a creature other than the own pet the client does nothing and
-- the item stays on the cursor (client-re/notes/item-on-unit.md).
hooksecurefunc("DropItemOnUnit", function(unit)
    giveCursorItem(rowOfUnit(unit))
end)

-- A click in the world turns the camera too: only a short one is a drop.
local CLICK_SECONDS = 0.5
local pressedRow, pressedAt

local function hookWorld(script, func)
    if WorldFrame:GetScript(script) then
        WorldFrame:HookScript(script, func)
    else
        WorldFrame:SetScript(script, func)
    end
end

-- The item was dragged: the mouse button goes up above the companion.
hookWorld("OnReceiveDrag", function()
    giveCursorItem(rowOfUnit("mouseover"))
end)
-- The item was already on the cursor. This runs before the client handles the click, which then selects the companion.
hookWorld("OnMouseDown", function(_, button)
    pressedRow = button == "LeftButton" and findCursorItem() and rowOfUnit("mouseover") or nil
    pressedAt = GetTime()
end)
hookWorld("OnMouseUp", function(_, button)
    if button == "LeftButton" and pressedRow and GetTime() - pressedAt <= CLICK_SECONDS then
        giveCursorItem(pressedRow)
    end
    pressedRow = nil
end)

placeBagItemInTrade = function(bag, slot, tradeSlot)
    if tradeSlot == nil then
        tradeSlot = firstEmptyTradeSlot()
    end
    if tradeSlot == nil then
        return false
    end
    local serverBag, serverSlot = serverPlace(bag, slot)
    send("GiveItem;" .. serverBag .. ";" .. serverSlot .. ";" .. tostring(tradeSlot))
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

local stockPetFrameUpdate
-- The own beast or demon is out: the stock pet bar and pet frame are for it. The server says so ("OwnPet;1"),
-- because the client also calls a companion "pet" when there is no own pet.
local ownPetOut = false

local function companionHasPetPlace()
    return anyCompanionActive() and not ownPetOut
end

-- In a fight the client refuses an add-on Show, Hide, SetPoint and SetAttribute on a frame with a secure template, and says
-- "Interface action failed because of an AddOn". What needs one of those waits for PLAYER_REGEN_ENABLED.
local function fighting()
    return InCombatLockdown and InCombatLockdown()
end

local function keepStockPetFrameHidden()
    -- 8606 lays PetFrame out again on a window resize and crashes if the companion
    -- pet has no happiness object. Keep the stock portrait hidden while companions are out.
    if PetFrame_Update and not stockPetFrameUpdate then
        stockPetFrameUpdate = PetFrame_Update
        function PetFrame_Update()
            if fighting() then
                -- The client calls this too (UNIT_PET), and by then it counts as ours, so the stock function may not show or
                -- hide the frame either. A pet that was there already is still brought up to date.
                if PetFrame:IsShown() and UnitIsVisible("pet") and not companionHasPetPlace() then
                    stockPetFrameUpdate()
                else
                    stockUpdatePending = true
                end
            elseif companionHasPetPlace() then
                PetFrame:Hide()
            else
                stockPetFrameUpdate()
            end
        end
    end
    if not PetFrame or not companionHasPetPlace() then
        return
    end
    PetFrame:Hide()
end

local function applyStockPetBar()
    if fighting() then
        stockUpdatePending = true
        return
    end
    stockUpdatePending = false
    keepStockPetFrameHidden()
    if ownPetOut and UnitExists("pet") and PetFrame and not PetFrame:IsShown() then
        PetFrame:Show()
    end
    if not PetActionBarFrame then
        return
    end
    if companionHasPetPlace() then
        PetActionBarFrame:Hide()
    elseif UnitExists("pet") then
        PetActionBarFrame:Show()
    end
end

-- What the client asked of the pet frame during the fight.
local function catchUpPetFrame()
    if not PetFrame or not PetFrame_Update then
        return
    end
    local previous = this
    this = PetFrame
    PetFrame_Update()
    this = previous
end

local function defaultPosition()
    bar:ClearAllPoints()
    if PlayerPortrait then
        -- Just under the round portrait, inset so the row clears the left frame edge.
        bar:SetPoint("TOPLEFT", PlayerPortrait, "BOTTOMLEFT", 16, -2)
    else
        local anchor = PlayerFrame or UIParent
        bar:SetPoint("TOPLEFT", anchor, "TOPLEFT", 62, -78)
    end
end

local function restorePosition()
    defaultPosition()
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

local menuFrame
local menuRow

local function portraitTooltip(row)
    if not row or not row.button then
        return
    end
    GameTooltip:SetOwner(row.button, "ANCHOR_RIGHT")
    if not row.active then
        GameTooltip:SetText("Summon", 1, 1, 1)
        GameTooltip:AddLine("Right-click to choose a companion", 0.7, 0.7, 0.7)
        GameTooltip:Show()
        return
    end
    local title = row.baseName or "Companion"
    if row.level and row.level > 0 then
        title = title .. "  Lv " .. row.level
    end
    GameTooltip:SetText(title, 1, 1, 1)
    local values = row.vitalValues or {}
    for i = 1, table.getn(VITAL_ORDER) do
        local kind = VITAL_ORDER[i]
        local pair = values[kind]
        if pair and pair[2] and pair[2] > 1 then
            GameTooltip:AddLine(kind .. " " .. math.floor(pair[1] + 0.5) .. "/" .. math.floor(pair[2] + 0.5), 0.7, 0.7, 0.7)
        end
    end
    if (row.threatPct or 0) > 0 then
        GameTooltip:AddLine("Threat " .. math.floor(row.threatPct + 0.5) .. "%", 0.9, 0.2, 0.2)
    end
    GameTooltip:AddLine("Right-click for commands, drop an item to give it", 0.7, 0.7, 0.7)
    GameTooltip:Show()
end

local function addMenuButton(text, func, checked)
    local info = {}
    info.text = text
    info.func = func
    info.notCheckable = checked == nil
    if checked ~= nil then
        info.checked = checked
    end
    UIDropDownMenu_AddButton(info)
end

local function initCommandMenu()
    local row = menuRow
    if not row or not row.active then
        return
    end
    local order = { 1, 2, 3, 8, 9, 10 }
    for i = 1, table.getn(order) do
        local slot = order[i]
        local checked = false
        if COMMAND_ID[slot] ~= nil then
            checked = (row.commandState or 1) == COMMAND_ID[slot]
        elseif REACT_ID[slot] ~= nil then
            checked = (row.reactState or 1) == REACT_ID[slot]
        end
        addMenuButton(COMMAND_NAMES[slot], function()
            sendAction(row.index, slot)
        end, checked)
    end
    for i = 1, table.getn(ROLE_CYCLE) do
        local role = ROLE_CYCLE[i]
        addMenuButton(ROLE_LABEL[role], function()
            row.role = role
            sendRole(row.index, role)
        end, string.upper(tostring(row.role or "DPS")) == role)
    end
    for slot = 1, 10 do
        local captured = slot
        local data = row.slots[captured]
        if data and data.action ~= 0 and not COMMAND_NAMES[captured] then
            local spellName = GetSpellInfo(data.action)
            local label = spellName or ("Spell " .. data.action)
            local auto = data.actionType == ACT_ENABLED
            addMenuButton(label, function()
                if IsShiftKeyDown and IsShiftKeyDown() then
                    send("Autocast;" .. row.index .. ";" .. captured)
                else
                    sendAction(row.index, captured)
                end
            end, auto)
        end
    end
    addMenuButton("Play", function()
        send("PlayAs;" .. tostring(row.index))
    end, nil)
    addMenuButton("Trade", function()
        sendTrade(row.index)
    end, nil)
    addMenuButton("Wear upgrades", function()
        send("WearUpgrades;" .. tostring(row.index))
    end, nil)
    addMenuButton("Dismiss", function()
        sendDismiss(row.index)
    end, nil)
    addMenuButton("Center on me", function()
        send("Center")
    end, nil)
    addMenuButton("Stop attacking", function()
        send("StopAttack")
    end, nil)
    addMenuButton("Dismiss all", function()
        send("DismissAll")
        if rosterFrame then
            rosterFrame:Hide()
        end
        if hideTradeFrame then
            hideTradeFrame()
        end
    end, nil)
    addMenuButton(inRaid and "End raid (four companions)" or "Form raid (nine companions)", function()
        send(inRaid and "Raid;0" or "Raid;1")
    end, nil)
    addMenuButton("Save party", function()
        send("SaveParty")
    end, nil)
    addMenuButton("Summon party", function()
        send("SummonParty")
    end, nil)
end

local function openCommandMenu(row)
    menuRow = row
    if not menuFrame then
        menuFrame = CreateFrame("Frame", ADDON .. "Menu", UIParent, "UIDropDownMenuTemplate")
    end
    UIDropDownMenu_Initialize(menuFrame, initCommandMenu, "MENU")
    ToggleDropDownMenu(1, nil, menuFrame, "cursor", 0, 0)
end

-- A click on a portrait, apart from selecting the companion and giving it an item.
local function clickPortrait(row, mouseButton)
    if not row.active then
        toggleRoster(row.index)
    elseif mouseButton == "RightButton" then
        openCommandMenu(row)
    else
        UIErrorsFrame:AddMessage("You can select " .. row.baseName .. " here after the fight.", 1, 0.1, 0.1)
    end
end

-- Only a protected button may select, also in a fight, but it cannot be shown, moved or renamed then. So an invisible one
-- lies over the portrait of every companion that was there when the fight began. It is no child of the bar and not
-- anchored to it: that would protect the bar as well, and a companion called in a fight could not appear.
-- None of our code runs in a click before the button selects, and what we know of a button is not kept in the button
-- itself: the client refused the macro of the first click because of this add-on (D-121).
local targetButtons, buttonStates = {}, {}

-- During a fight the portraits may shift under the buttons.
local function rowUnder(button)
    local place = buttonStates[button].place
    for i = 1, NUM_COMPANIONS do
        local row = rows[i]
        if row and row.place == place and row.button:IsShown() then
            return row
        end
    end
end

-- Lets a left click select again after an item was given. When the mouse is let go beside the portrait, no click comes,
-- and then the next press or the start of a fight does this.
local function armTargetButton(button)
    if not fighting() and not button:GetAttribute("type1") then
        button:SetAttribute("type1", "macro")
    end
end

local function createTargetButton(index)
    local button = CreateFrame("Button", ADDON .. "Target" .. index, UIParent, "SecureActionButtonTemplate")
    button:SetWidth(PORTRAIT_SIZE)
    button:SetHeight(PORTRAIT_SIZE)
    button:SetFrameStrata("HIGH")
    button:SetFrameLevel(30)
    button:RegisterForClicks("LeftButtonUp", "RightButtonUp")
    button:SetAttribute("type1", "macro")
    local state = {}
    buttonStates[button] = state
    -- An item on the cursor goes at the press. The click that follows then selects nothing, which the client lets us
    -- arrange only outside a fight.
    button:SetScript("OnMouseDown", function(self, mouseButton)
        armTargetButton(self)
        state.gave = mouseButton == "LeftButton" and giveCursorItem(rowUnder(self))
        if state.gave and not fighting() then
            self:SetAttribute("type1", nil)
        end
    end)
    -- The template keeps OnClick for itself; after it comes what the portrait does.
    button:SetScript("PostClick", function(self, mouseButton)
        if state.gave then
            state.gave = nil
            armTargetButton(self)
            return
        end
        local row = rowUnder(self)
        if row and (mouseButton == "RightButton" or not row.active or row.baseName ~= state.companion) then
            clickPortrait(row, mouseButton)
        end
    end)
    button:SetScript("OnReceiveDrag", function(self)
        giveCursorItem(rowUnder(self))
    end)
    button:SetScript("OnEnter", function(self)
        portraitTooltip(rowUnder(self))
    end)
    button:SetScript("OnLeave", function()
        GameTooltip:Hide()
    end)
    targetButtons[index] = button
    return button
end

local function placeTargetButtons()
    if fighting() or not bar then
        return
    end
    for i = 1, NUM_COMPANIONS do
        local row, button = rows[i], targetButtons[i]
        local left, top
        if row and row.active and bar:IsShown() then
            left, top = row.button:GetLeft(), row.button:GetTop()
        end
        if left and top then
            button = button or createTargetButton(i)
            local state = buttonStates[button]
            state.place = row.place
            if state.companion ~= row.baseName then
                state.companion = row.baseName
                button:SetAttribute("macrotext1", "/targetexact " .. row.baseName)
            end
            if state.left ~= left or state.top ~= top then
                state.left, state.top = left, top
                button:ClearAllPoints()
                button:SetPoint("TOPLEFT", UIParent, "BOTTOMLEFT", left, top)
            end
            button:Show()
        elseif button then
            button:Hide()
        end
    end
end

local function createPortrait(index)
    local row = {
        index = index,
        slots = {},
        vitalValues = {},
        active = false,
        role = "DPS",
    }
    local button = CreateFrame("Button", ADDON .. "Portrait" .. index, bar)
    button:SetWidth(PORTRAIT_SIZE)
    button:SetHeight(PORTRAIT_SIZE)
    button:SetFrameLevel(bar:GetFrameLevel() + 2)
    button:RegisterForClicks("LeftButtonUp", "RightButtonUp")
    button:Hide()
    row.button = button

    local portrait = button:CreateTexture(nil, "ARTWORK")
    portrait:SetAllPoints(button)
    portrait:SetTexture(0.12, 0.12, 0.12)
    portrait:SetAlpha(0.95)
    row.portrait = portrait

    local border = button:CreateTexture(nil, "OVERLAY")
    border:SetAllPoints(button)
    border:SetTexture("Interface\\Buttons\\UI-Quickslot2")
    row.border = border

    button:SetScript("OnReceiveDrag", function()
        giveCursorItem(row)
    end)
    button:SetScript("OnClick", function(_, mouseButton)
        if mouseButton ~= "LeftButton" or not giveCursorItem(row) then
            clickPortrait(row, mouseButton)
        end
    end)
    button:SetScript("OnEnter", function()
        portraitTooltip(row)
    end)
    button:SetScript("OnLeave", function()
        GameTooltip:Hide()
    end)
    rows[index] = row
    return row
end

local ROSTER_ROW_HEIGHT = 36
local ROSTER_WIDTH = 220
local ROSTER_PAD = 8
local ROSTER_HEADER = 44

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

toggleRoster = function(companionSlot)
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
    if row and row.button then
        rosterFrame:ClearAllPoints()
        rosterFrame:SetPoint("TOPRIGHT", row.button, "BOTTOMRIGHT", 0, -2)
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

local function applyPortrait(row)
    if not row or not row.portrait then
        return
    end
    if row.active then
        row.portrait:SetTexture(portraitPath(row.race, row.gender))
        row.portrait:SetVertexColor(1, 1, 1)
        row.portrait:SetAlpha(1)
    else
        row.portrait:SetTexture(0.12, 0.12, 0.12)
        row.portrait:SetVertexColor(1, 1, 1)
        row.portrait:SetAlpha(0.55)
    end
end

local function firstEmptySlot()
    for i = 1, openPlaces do
        if rows[i] and not rows[i].active then
            return i
        end
    end
    return nil
end

layoutBar = function()
    if not bar then
        return
    end
    defaultPosition()
    local step = PORTRAIT_SIZE + PORTRAIT_GAP
    local places = { 0, 0 }
    local empty = firstEmptySlot()
    for i = 1, NUM_COMPANIONS do
        local row = rows[i]
        if row and row.button then
            row.button:ClearAllPoints()
            local show = row.active or i == empty
            if show then
                local party = i <= PARTY_COMPANIONS and 1 or 2
                row.button:SetPoint("TOPLEFT", bar, "TOPLEFT", places[party] * step, -(party - 1) * step)
                applyPortrait(row)
                row.button:Show()
                row.place = party .. ":" .. places[party]
                places[party] = places[party] + 1
            else
                row.button:Hide()
            end
        end
    end
    bar:SetWidth(math.max(places[1], places[2], 1) * step)
    bar:SetHeight(places[2] > 0 and step + PORTRAIT_SIZE or PORTRAIT_SIZE)
end

setRowChrome = function(row, isActive)
    if not row then
        return
    end
    row.active = isActive and true or false
    if not isActive then
        row.vitalValues = {}
        row.threatPct = 0
        row.level = nil
        row.baseName = nil
    end
    layoutBar()
end

ensureBar = function()
    if bar then
        return
    end
    bar = CreateFrame("Frame", ADDON .. "Frame", UIParent)
    bar:SetWidth(PORTRAIT_SIZE)
    bar:SetHeight(PORTRAIT_SIZE)
    bar:SetFrameStrata("HIGH")
    bar:SetFrameLevel(20)
    bar:SetClampedToScreen(true)
    bar:SetAlpha(1)
    bar:EnableMouse(true)

    local ok, err = pcall(function()
        for i = 1, NUM_COMPANIONS do
            createPortrait(i)
        end
    end)
    if not ok then
        CompanionPartyBarDB.buildError = tostring(err)
        DEFAULT_CHAT_FRAME:AddMessage("CompanionPartyBar button build failed: " .. tostring(err))
    end
    CompanionPartyBarDB.buttonsBuilt = NUM_COMPANIONS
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
                local bag, slot = findCursorItem()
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
                local bag, slot = findCursorItem()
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
    local anchorSummon = rows[1] and rows[1].button or bar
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
    local summonParty = CreateFrame("Button", ADDON .. "SummonParty", rosterFrame, "UIPanelButtonTemplate")
    summonParty:SetWidth(ROSTER_WIDTH - ROSTER_PAD * 2)
    summonParty:SetHeight(18)
    summonParty:SetPoint("TOPLEFT", rosterFrame, "TOPLEFT", ROSTER_PAD, -20)
    summonParty:SetText("Summon party")
    summonParty:SetScript("OnClick", function()
        send("SummonParty")
        hideRoster()
    end)
    local emptyLabel = rosterFrame:CreateFontString(nil, "OVERLAY", "GameFontDisableSmall")
    emptyLabel:SetPoint("TOP", rosterFrame, "TOP", 0, -(ROSTER_HEADER + 4))
    emptyLabel:SetText("No alts available")
    rosterFrame.emptyLabel = emptyLabel
    rosterFrame:Hide()

    restorePosition()
    for i = 1, NUM_COMPANIONS do
        setRowChrome(rows[i], false)
    end
    layoutBar()
    bar:Hide()
end

local function deactivateRow(companionSlot)
    -- Do not hideRoster here: idle State sync must not close an open summon menu.
    ensureBar()
    local row = rows[companionSlot]
    if not row then
        return
    end
    row.slots = {}
    row.race = nil
    row.gender = nil
    setRowChrome(row, false)
    layoutBar()
    bar:SetAlpha(1)
    bar:Show()
    placeTargetButtons()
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
    if fieldCount ~= 14 and fieldCount ~= 16 and fieldCount ~= 18 then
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
    if fieldCount >= 16 then
        row.commandState = tonumber(fields[15]) or 1
        row.reactState = tonumber(fields[16]) or 1
    else
        row.commandState = 1
        row.reactState = 1
    end
    if fieldCount >= 18 then
        row.race = tonumber(fields[17]) or 1
        row.gender = tonumber(fields[18]) or 0
    end
    syncElapsed = 0
    row.baseName = fields[4] or ("Companion " .. companionSlot)
    setRowChrome(row, true)
    layoutBar()
    bar:SetAlpha(1)
    bar:Show()
    placeTargetButtons()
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
    if not row then
        return
    end
    local pct = tonumber(fields[3]) or 0
    if pct < 0 then
        pct = 0
    end
    if pct > 100 then
        pct = 100
    end
    row.threatPct = pct
    row.threatStatus = tonumber(fields[4]) or 0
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
    if not row then
        return
    end
    local level = tonumber(fields[11]) or 0
    local xp = tonumber(fields[12]) or 0
    local nextXp = tonumber(fields[13]) or 0
    row.level = level
    row.vitalValues = {
        health = { tonumber(fields[3]) or 0, tonumber(fields[4]) or 1 },
        mana = { tonumber(fields[5]) or 0, tonumber(fields[6]) or 0 },
        rage = { tonumber(fields[7]) or 0, tonumber(fields[8]) or 0 },
        focus = { tonumber(fields[9]) or 0, tonumber(fields[10]) or 0 },
        xp = { xp, nextXp },
    }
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
    if not row then
        return
    end
    local role = string.upper(tostring(fields[3] or "DPS"))
    if ROLE_LABEL[role] == nil then
        role = "DPS"
    end
    row.role = role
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

local actionBarsPending = false

-- The buttons are protected: in a fight only the picture changes, and an empty place comes or goes afterwards.
local function refreshActionBars()
    actionBarsPending = fighting() and true or false
    for bar = 1, table.getn(ACTION_BARS) do
        for slot = 1, 12 do
            local name = ACTION_BARS[bar] .. slot
            local button, icon = getglobal(name), getglobal(name .. "Icon")
            if not actionBarsPending then
                refreshActionButton(button)
            elseif button and button.action and icon then
                icon:SetTexture(GetActionTexture(button.action))
            end
        end
    end
end

-- Hooked, never replaced: TargetFrame_OnEvent calls UnitFrame_OnEvent before it hides the frame. A replaced function
-- taints that call, and in combat the client then refuses the Hide: the frame of a dead target stays with its last health.
local function holdNameOnPlayerFrame()
    if this == PlayerFrame then
        applyPlayedName()
    end
end

hooksecurefunc("UnitFrame_Update", holdNameOnPlayerFrame)
-- UNIT_NAME_UPDATE writes UnitName("player") straight onto the frame, past UnitFrame_Update.
hooksecurefunc("UnitFrame_OnEvent", holdNameOnPlayerFrame)

-- Items for a quest count for the player and the companions together. The client counts only the own bags, so the quest log
-- and the tracker ask here first. "GroupQuest;<quest>;<done>;<have>;<item>..." from the server; without fields it is over.
local groupQuests = {}

local function handleGroupQuest(message)
    local fields = splitState(message)
    local quest = { done = fields[3] == "1", have = {} }
    for i = 4, table.getn(fields) - 1, 2 do
        quest.have[fields[i + 1]] = tonumber(fields[i])
    end
    groupQuests[tonumber(fields[2]) or 0] = next(quest.have) and quest or nil
    if QuestLogFrame and QuestLogFrame:IsShown() and QuestLog_Update then
        QuestLog_Update()
        QuestLog_UpdateQuestDetails(1)
    end
    if QuestWatch_Update then
        QuestWatch_Update()
    end
end

local function groupQuestAt(index)
    if not index or not next(groupQuests) then
        return nil
    end
    local _, _, id = string.find(GetQuestLink(index) or "", "quest:(%d+)")
    return id and groupQuests[tonumber(id)]
end

local clientLeaderBoard = GetQuestLogLeaderBoard
function GetQuestLogLeaderBoard(objective, index)
    local text, kind, finished = clientLeaderBoard(objective, index)
    local quest = kind == "item" and text and groupQuestAt(index or GetQuestLogSelection())
    if quest then
        local _, _, name, need = string.find(text, "^(.*): %d+/(%d+)$")
        local have = name and quest.have[name]
        if have then
            return name .. ": " .. have .. "/" .. need, kind, have >= tonumber(need) and 1 or nil
        end
    end
    return text, kind, finished
end

local clientQuestTitle = GetQuestLogTitle
function GetQuestLogTitle(index)
    local title, level, tag, group, header, collapsed, complete, daily = clientQuestTitle(index)
    if title and not header and not complete then
        local quest = groupQuestAt(index)
        complete = quest and quest.done and 1 or nil
    end
    return title, level, tag, group, header, collapsed, complete, daily
end

local function handleAddonMessage(message)
    if string.sub(message, 1, 7) == "Played;" then
        playedName = string.sub(message, 8)
        groupQuests = {}
        holdPlayedName()
        refreshActionBars()
    elseif string.sub(message, 1, 6) == "State;" then
        handleState(message)
    elseif string.sub(message, 1, 7) == "OwnPet;" then
        ownPetOut = string.sub(message, 8) == "1"
        -- In combat the client refuses this, and it follows when the fight is over.
        applyStockPetBar()
    elseif string.sub(message, 1, 6) == "Slots;" then
        local fields = splitState(message)
        openPlaces = math.min(NUM_COMPANIONS, tonumber(fields[2]) or PARTY_COMPANIONS)
        inRaid = fields[3] == "1"
        layoutBar()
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
    elseif string.sub(message, 1, 11) == "GroupQuest;" then
        handleGroupQuest(message)
    elseif string.sub(message, 1, 6) == "Given;" then
        reportGift(message)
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
            "CompanionPartyBar: portraits sit under the player frame. "
            .. "Right-click a portrait for commands; shift-click a spell toggles autocast."
        )
    end
end

events:RegisterEvent("PLAYER_LOGIN")
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("PLAYER_REGEN_DISABLED")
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
    if event == "PLAYER_REGEN_DISABLED" then
        -- The last moment at which the client still allows it.
        placeTargetButtons()
        for _, button in pairs(targetButtons) do
            armTargetButton(button)
        end
        return
    end
    if event == "PLAYER_REGEN_ENABLED" then
        placeTargetButtons()
        if stockUpdatePending then
            applyStockPetBar()
            catchUpPetFrame()
        end
        if actionBarsPending then
            refreshActionBars()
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
    -- The player frame can have moved, or the scale changed.
    placeTargetButtons()
    -- Skip enable spam while the summon menu is open — it used to force State idle and drop the menu.
    if not anyCompanionActive() and syncElapsed >= 2 and not rosterIsOpen() then
        syncElapsed = 0
        requestState()
    elseif rosterIsOpen() then
        syncElapsed = 0
    end
    if companionHasPetPlace() and not fighting() then
        if PetActionBarFrame and PetActionBarFrame:IsShown() then
            PetActionBarFrame:Hide()
        end
        if PetFrame and PetFrame:IsShown() then
            PetFrame:Hide()
        end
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

hooksecurefunc("QuestLog_UpdateQuestDetails", enableCompanionShare)
