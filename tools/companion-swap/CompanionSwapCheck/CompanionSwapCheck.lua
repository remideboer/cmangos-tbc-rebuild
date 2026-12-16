-- Read-only lab observer. Keep samples in memory only, never send them to chat.
local previous, companions = nil, {}
local events = CreateFrame("Frame")
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("PLAYER_LEAVING_WORLD")
events:RegisterEvent("CHAT_MSG_ADDON")
events:SetScript("OnEvent", function(_, event, prefix, body)
    if event ~= "CHAT_MSG_ADDON" then
        previous, companions = nil, {}
    elseif prefix == "CompanionBar" then
        local slot, active, name = string.match(body, "^State;([12]);([01]);?([^;]*)")
        if slot then companions[slot] = active == "1" and name or nil end
    end
end)

local function sample()
    local guid = UnitGUID("player")
    -- UnitName("player") stays on the character chosen at the character screen.
    local name = (PlayerName and PlayerName:GetText()) or UnitName("player")
    if not guid or not name then return end
    local bags, spells, actions, quests = {}, {}, {}, {}
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            local item = GetContainerItemLink(bag, slot)
            if item then table.insert(bags, bag .. ":" .. slot .. ":" .. item) end
        end
    end
    for tab = 1, GetNumSpellTabs() do
        local _, _, first, count = GetSpellTabInfo(tab)
        for i = first + 1, first + count do
            local spell, rank = GetSpellName(i, "spell")
            table.insert(spells, (spell or "") .. ":" .. (rank or ""))
        end
    end
    for i = 1, 132 do
        local kind, id = GetActionInfo(i)
        if kind then table.insert(actions, i .. ":" .. kind .. ":" .. tostring(id)) end
    end
    for i = 1, GetNumQuestLogEntries() do
        quests[i] = GetQuestLogTitle(i) or ""
    end
    return {
        identity = name .. " " .. guid, money = GetMoney(),
        bags = table.concat(bags, "\n"), spells = table.concat(spells, "\n"),
        actions = table.concat(actions, "\n"), quests = table.concat(quests, "\n"),
    }
end

SLASH_COMPANIONSWAPCHECK1 = "/swapcheck"
SlashCmdList.COMPANIONSWAPCHECK = function()
    local current = sample()
    if not current then
        DEFAULT_CHAT_FRAME:AddMessage("Swap check: player data not ready.")
        return
    end
    local status = "baseline"
    if previous then
        local changed = {}
        for _, key in ipairs({"identity", "money", "bags", "spells", "actions", "quests"}) do
            if previous[key] ~= current[key] then table.insert(changed, key) end
        end
        status = #changed == 0 and "unchanged" or "changed: " .. table.concat(changed, ", ")
    end
    DEFAULT_CHAT_FRAME:AddMessage("Swap check: " .. current.identity .. " (" .. current.money ..
        "c); companions: " .. (companions["1"] or "-") .. ", " .. (companions["2"] or "-") ..
        "; " .. status)
    previous = current
end
