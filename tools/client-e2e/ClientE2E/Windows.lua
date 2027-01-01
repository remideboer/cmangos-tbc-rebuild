-- The windows of an NPC: what stands in them, for the record, and one hand for every kind, for the helper keys of a test.
-- The window itself comes from ".tester talk" (docs/features/tester-talk.md). A hand presses the button of the client where
-- there is one, and only when a player could press it too: visible and not grey.
local observer = ClientE2E
if not observer then return end

local PAUSE = 0.2 -- seconds between two looks
local open, entries, looked, learning = {}, {}, nil, nil

local function clean(text)
    text = string.gsub(tostring(text or ""), "|c%x%x%x%x%x%x%x%x", "")
    text = string.gsub(string.gsub(text, "|r", ""), "[\r\n]+", " ")
    return (string.gsub(string.gsub(text, ";", ","), "|", "/"))
end

local function visible(name)
    local frame = getglobal(name)
    return frame and frame:IsVisible() and frame
end

local function textOf(name)
    local text = getglobal(name)
    return text and text:GetText()
end

local function each(add, kind, step, ...)
    for i = 1, select("#", ...), step do add(kind, (select(i, ...)), "") end
end

-- Every window: the frame that shows it, its text, and the list that the player can choose from.
local kinds = {
    { name = "gossip", frame = "GossipFrame", text = function() return textOf("GossipGreetingText") end, list = function(add)
        each(add, "available", 3, GetGossipAvailableQuests())
        each(add, "active", 3, GetGossipActiveQuests())
        each(add, "gossip", 2, GetGossipOptions())
    end },
    { name = "greeting", frame = "QuestFrameGreetingPanel", text = function() return textOf("GreetingText") end, list = function(add)
        for i = 1, GetNumActiveQuests() do add("active", (GetActiveTitle(i)), "") end
        for i = 1, GetNumAvailableQuests() do add("available", (GetAvailableTitle(i)), "") end
    end },
    { name = "detail", frame = "QuestFrameDetailPanel", text = function() return GetTitleText() end },
    { name = "progress", frame = "QuestFrameProgressPanel", text = function() return GetTitleText() end },
    { name = "reward", frame = "QuestFrameRewardPanel", text = function() return GetTitleText() .. ": " .. GetRewardText() end },
    { name = "trainer", frame = "ClassTrainerFrame", text = function() return textOf("ClassTrainerGreetingText") end, list = function(add)
        for i = 1, GetNumTrainerServices() do
            local name, rank, kind = GetTrainerServiceInfo(i)
            if name and kind ~= "header" then add(kind, name, string.format(";rank=%s;cost=%d;level=%d", rank or "", (GetTrainerServiceCost(i)) or 0, GetTrainerServiceLevelReq(i) or 0)) end
        end
    end },
    -- What can be made with a profession.
    { name = "trade", frame = "TradeSkillFrame", text = function() return (GetTradeSkillLine()) end, list = function(add)
        for i = 1, GetNumTradeSkills() do
            local name, kind = GetTradeSkillInfo(i)
            if name and kind ~= "header" then add(kind, name, "") end
        end
    end },
    { name = "merchant", frame = "MerchantFrame", text = function() return textOf("MerchantNameText") end, list = function(add)
        for i = 1, GetMerchantNumItems() do
            local name, _, price, count = GetMerchantItemInfo(i)
            if name then add("item", name, string.format(";price=%d;count=%d", price or 0, count or 1)) end
        end
    end },
    { name = "taxi", frame = "TaxiFrame", text = function() return textOf("TaxiMerchant") end, list = function(add)
        for i = 1, NumTaxiNodes() do
            local kind = TaxiNodeGetType(i)
            if kind ~= "NONE" then add(string.lower(kind), TaxiNodeName(i), string.format(";cost=%d", TaxiNodeCost(i) or 0)) end
        end
    end },
    { name = "stable", frame = "PetStableFrame", text = function() return GetNumStableSlots() .. " places" end, list = function(add)
        for i = 0, GetNumStableSlots() do
            local _, name, level = GetStablePetInfo(i)
            if name then add(i == 0 and "with me" or "place " .. i, name, string.format(";level=%d", level or 0)) end
        end
    end },
    { name = "auction", frame = "AuctionFrame", text = function() return UnitName("npc") end, list = function(add)
        for _, kind in ipairs({ "list", "owner", "bidder" }) do
            for i = 1, (GetNumAuctionItems(kind)) do
                local name, _, count, _, _, _, least, _, buyout, bid = GetAuctionItemInfo(kind, i)
                if name then add(kind, name, string.format(";place=%d;count=%d;least=%d;buyout=%d;bid=%d", i, count, least, buyout, bid)) end
            end
        end
    end },
    -- A book or a letter.
    { name = "book", frame = "ItemTextFrame", text = function() return string.format("page %d of %s: %s", ItemTextGetPage() or 0, ItemTextGetItem() or "", ItemTextGetText() or "") end },
    { name = "bank", frame = "BankFrame", text = function() return textOf("BankFrameTitleText") end },
    -- Some questions name a price, in a line of its own.
    { name = "popup", frame = "StaticPopup1", text = function()
        local copper = 0
        for coin, worth in pairs({ Gold = 10000, Silver = 100, Copper = 1 }) do
            local button = visible("StaticPopup1MoneyFrame" .. coin .. "Button")
            copper = copper + (button and tonumber(button:GetText()) or 0) * worth
        end
        return tostring(textOf("StaticPopup1Text")) .. (copper > 0 and " cost=" .. copper or "")
    end },
}

local function look(kind)
    local now, all = {}, {}
    if kind.list then
        kind.list(function(of, name, more)
            local key = clean(name) .. more
            -- Two with one name, such as two ranks: every line once.
            local line = string.format("window=%s;kind=%s;name=%s", kind.name, of, key)
            now[line] = true
            table.insert(all, line)
        end)
    end
    local before = entries[kind.name] or {}
    for _, line in ipairs(all) do if not before[line] then observer.event("entry", line) end end
    -- For a second test that starts with a new login.
    if kind.name == "trainer" and learning then
        for line in pairs(now) do
            if string.find(line, "kind=used;name=" .. learning.name .. ";rank=" .. learning.rank .. ";", 1, true) then
                ClientE2EResult.learned = learning.name .. (learning.rank ~= "" and " (" .. learning.rank .. ")" or "")
            end
        end
    end
    for line in pairs(before) do if not now[line] then observer.event("entrygone", line) end end
    entries[kind.name] = now
end

-- Called while the test runs.
function observer.look(now)
    if looked and now - looked < PAUSE then return end
    looked = now
    for _, kind in ipairs(kinds) do
        if visible(kind.frame) then
            local text = clean(kind.text())
            if open[kind.name] ~= text then
                if kind.name == "trainer" and open.trainer == nil then
                    -- As the menu above the list does: also what the character has already.
                    SetTrainerServiceTypeFilter("used", 1)
                end
                open[kind.name] = text
                observer.event("window", string.format("name=%s;by=%s;text=%s", kind.name, clean(UnitName("npc") or "none"), text))
            end
            look(kind)
        elseif open[kind.name] then
            open[kind.name], entries[kind.name] = nil, nil
            observer.event("windowgone", "name=" .. kind.name)
        end
    end
end

-- The window is open; with text: and says that.
observer.conditions.window = function(s)
    local text = open[s.window]
    return text ~= nil and (not s.text or string.find(text, s.text, 1, true) ~= nil)
end
observer.conditions.nowindow = function(s) return open[s.window] == nil end
-- The list of the window has this name, of this kind when the step names one.
observer.conditions.entry = function(s)
    for line in pairs(entries[s.window] or {}) do
        -- Without the level that the server puts before the title of a quest.
        if string.find(string.gsub(line, ";name=%[%d+%] ", ";name=") .. ";", ";name=" .. s.entry .. ";", 1, true) and (not s.kind or string.find(line, ";kind=" .. s.kind .. ";", 1, true))
            and (not s.rank or string.find(line, ";rank=" .. s.rank .. ";", 1, true)) then return true end
    end
    return false
end

local function told(what, why)
    observer.event("pressed", string.format("what=%s;done=%d%s", clean(what), why and 0 or 1, why and ";why=" .. why or ""))
    return not why
end

local function press(button, what)
    if not button or not button:IsVisible() then return told(what, "not there") end
    if not button:IsEnabled() or button:IsEnabled() == 0 then return told(what, "grey") end
    told(what)
    button:Click()
    return true
end

-- An item from the bags onto something, as with the mouse: the first press of the key takes it up, the second one drops it, later ones do nothing.
-- where is portrait1 to portrait4 of CompanionPartyBar, target for the frame of the target, trade for its window, or pack for the first bag.
local held = {}
function ClientE2E_Give(item, where, count)
    local what = (where == "pack" and "pack " .. item) or "give " .. item .. " " .. where
    local once = what .. (count or "")
    if held[once] == 2 then return end
    if CursorHasItem() then
        held[once] = 2
        if where == "pack" then
            for slot = 1, GetContainerNumSlots(1) do
                if not GetContainerItemLink(1, slot) then PickupContainerItem(1, slot) return told(what) end
            end
            return told(what, "no room")
        end
        if where == "target" then
            DropItemOnUnit("target")
            return told(what)
        end
        local frame = where == "trade" and CompanionPartyBarTradeSlot0 or getglobal("CompanionPartyBarPortrait" .. string.sub(where, -1))
        if not frame or not frame:IsVisible() then return told(what, "not there") end
        frame:GetScript("OnReceiveDrag")(frame)
        return told(what)
    end
    -- Of two stacks the one in the extra bag: that is the one the test speaks of.
    for bag = 4, 0, -1 do
        for slot = 1, GetContainerNumSlots(bag) do
            local link = GetContainerItemLink(bag, slot)
            local _, there, locked = GetContainerItemInfo(bag, slot)
            if link and not locked and string.find(link, "item:" .. item .. ":", 1, true) then
                if count and count > 0 and count < there then SplitContainerItem(bag, slot, count) else PickupContainerItem(bag, slot) end
                return
            end
        end
    end
    held[once] = 2
    return told(what, "not in the bags")
end

-- The first of these buttons that is on the screen.
function ClientE2E_Press(...)
    for i = 1, select("#", ...) do
        local button = visible((select(i, ...)))
        if button then return press(button, (select(i, ...))) end
    end
    return told((...), "not there")
end

-- Accept, Continue or Complete Quest, whichever the quest window has. Of several rewards it takes the first.
function ClientE2E_Quest()
    local reward = visible("QuestFrameCompleteQuestButton") and GetNumQuestChoices() > 1 and visible("QuestRewardItem1")
    if reward then press(reward, "QuestRewardItem1") end
    return ClientE2E_Press("QuestFrameAcceptButton", "QuestFrameCompleteButton", "QuestFrameCompleteQuestButton")
end

-- A line of the conversation, a quest or an answer, by the words it begins with.
function ClientE2E_Choose(text)
    for _, family in ipairs({ "GossipTitleButton", "QuestTitleButton" }) do
        for i = 1, 32 do
            local button = visible(family .. i)
            -- The server puts the level before the title of a quest.
            if button and string.find(string.gsub(clean(button:GetText()), "^%[%d+%] ", ""), text, 1, true) == 1 then return press(button, text) end
        end
    end
    return told(text, "not there")
end

function ClientE2E_Learn(name, rank)
    if not visible("ClassTrainerFrame") then return told(name, "not there") end
    for i = 1, GetNumTrainerServices() do
        local one, its, kind = GetTrainerServiceInfo(i)
        if one == name and kind ~= "header" and (not rank or its == rank) then
            learning = { name = one, rank = its or "" }
            ClassTrainer_SetSelection(i)
            ClassTrainerFrame_Update()
            return press(getglobal("ClassTrainerTrainButton"), name)
        end
    end
    return told(name, "not there")
end

-- Out of the quest log, as with its button Abandon Quest and the question after it.
function ClientE2E_Abandon(title)
    for i = 1, (GetNumQuestLogEntries()) do
        if string.gsub(GetQuestLogTitle(i) or "", "^%[%d+%] ", "") == title then
            told(title)
            SelectQuestLogEntry(i)
            SetAbandonQuest()
            AbandonQuest()
            return true
        end
    end
    return told(title, "not there")
end

function ClientE2E_Buy(name)
    for i = 1, visible("MerchantFrame") and GetMerchantNumItems() or 0 do
        if GetMerchantItemInfo(i) == name then
            told(name)
            BuyMerchantItem(i)
            return true
        end
    end
    return told(name, "not there")
end

function ClientE2E_Fly(name)
    for i = 1, visible("TaxiFrame") and NumTaxiNodes() or 0 do
        if string.find(TaxiNodeName(i), name, 1, true) == 1 then return press(getglobal("TaxiButton" .. i), name) end
    end
    return told(name, "not there")
end

-- The own pet into the first free place, or the pet of that place back.
function ClientE2E_Stable(place)
    if not visible("PetStableFrame") then return told("stable", "not there") end
    told(place and "place " .. place or "stable")
    if place then UnstablePet(place) else StablePet() end
end

-- Bidding is the one thing here that the client only takes from a key press or a click; a helper key is one.
function ClientE2E_Buyout(name)
    for i = 1, visible("AuctionFrame") and (GetNumAuctionItems("list")) or 0 do
        local one, _, _, _, _, _, _, _, buyout = GetAuctionItemInfo("list", i)
        if one == name and buyout > 0 then
            told(name)
            PlaceAuctionBid("list", i, buyout)
            return true
        end
    end
    return told(name, "not there")
end

-- The whole stack of this item from the bags into the field of the auction house. The client puts its own price beside it then.
function ClientE2E_Offer(name)
    if not visible("AuctionFrame") then return told("offer " .. name, "not there") end
    AuctionFrameTab_OnClick(3)
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            if string.find(GetContainerItemLink(bag, slot) or "", "[" .. name .. "]", 1, true) then
                told("offer " .. name)
                PickupContainerItem(bag, slot)
                ClickAuctionSellItemButton()
                return true
            end
        end
    end
    return told("offer " .. name, "not there")
end

-- And then the prices, and the button Create Auction.
function ClientE2E_Sell(least, buyout)
    if not visible("AuctionsCreateAuctionButton") then return told("sell", "not there") end
    MoneyInputFrame_SetCopper(StartPrice, least)
    MoneyInputFrame_SetCopper(BuyoutPrice, buyout)
    AuctionsFrameAuctions_ValidateAuction()
    return press(AuctionsCreateAuctionButton, "sell")
end

-- An own auction out of the house again, as the button Cancel Auction and the question after it do. The item comes back by mail.
function ClientE2E_CancelAuction(name)
    for i = 1, visible("AuctionFrame") and (GetNumAuctionItems("owner")) or 0 do
        if GetAuctionItemInfo("owner", i) == name then
            told("cancel " .. name)
            CancelAuction(i)
            return true
        end
    end
    return told("cancel " .. name, "not there")
end

-- The first page of what the auction house has with this name and of this kind; an empty name and no kind for everything.
function ClientE2E_Search(name, class)
    if not visible("AuctionFrame") then return told("search", "not there") end
    AuctionFrameTab_OnClick(1)
    BrowseName:SetText(name)
    AuctionFrameBrowse.selectedClassIndex = nil
    for i, one in ipairs({ GetAuctionItemClasses() }) do if one == class then AuctionFrameBrowse.selectedClassIndex = i end end
    if class and not AuctionFrameBrowse.selectedClassIndex then return told("search " .. class, "not there") end
    return press(BrowseSearchButton, "search")
end

-- As the window Rename Pet does, which the client offers once for a pet.
function ClientE2E_Rename(name)
    if not PetCanBeRenamed() then return told("rename", "grey") end
    told("rename")
    PetRename(name)
    return true
end
