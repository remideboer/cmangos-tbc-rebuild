-- Run from tools/companion-swap with Lua 5.1. Exercises the observer, not the game.
local events, onEvent, messages = {}, nil, {}
SlashCmdList = {}
DEFAULT_CHAT_FRAME = { AddMessage = function(_, text) table.insert(messages, text) end }
function CreateFrame()
    return {
        RegisterEvent = function(_, event) events[event] = true end,
        SetScript = function(_, name, fn) assert(name == "OnEvent"); onEvent = fn end,
    }
end

local name, guid, copper, slot = "Alice", "A", 100, 1
function UnitName(unit) assert(unit == "player"); return name end
function UnitGUID(unit) assert(unit == "player"); return guid end
function GetMoney() return copper end
function GetTime() return 12 end
function GetContainerNumSlots(bag) return bag == 0 and 2 or 0 end
function GetContainerItemLink(_, i) if i == slot then return "|Hitem:25:0|h[Sword]|h" end end
function GetNumQuestLogEntries() return 1, 1 end
function GetQuestLogTitle() return "A Threat Within" end
function GetNumSpellTabs() return 1 end
function GetSpellTabInfo() return "General", nil, 0, 1 end
function GetSpellName() return "Attack", "" end
function GetActionInfo(i) if i == 1 then return "spell", 6603 end end

dofile("CompanionSwapCheck/CompanionSwapCheck.lua")
local function fire(event, ...)
    assert(events[event], event)
    onEvent(nil, event, ...)
end
local function sample()
    SlashCmdList.COMPANIONSWAPCHECK("")
    return messages[#messages]
end

assert(SLASH_COMPANIONSWAPCHECK1 == "/swapcheck")
fire("PLAYER_ENTERING_WORLD")
local baseline = sample()
assert(baseline:find("Alice", 1, true) and baseline:find("A", 1, true))
fire("CHAT_MSG_ADDON", "CompanionBar", "State;1;1;Bob;")
local summoned = sample()
assert(summoned:find("Alice", 1, true) and summoned:find("Bob", 1, true))
assert(summoned:find("unchanged", 1, true), "summoning is not switching")
slot = 2
assert(sample():find("bags", 1, true), "moving an item must be visible even at constant bag count")
name, guid, copper = "Bob", "B", 25
local changed = sample()
assert(changed:find("identity", 1, true) and changed:find("money", 1, true))
fire("PLAYER_LEAVING_WORLD")
fire("PLAYER_ENTERING_WORLD")
name, guid = "Alice", "A"
local reentry = sample()
assert(reentry:find("baseline", 1, true) and not reentry:find("Bob", 1, true))
print("Observer checks passed: baseline, summon, bag change, identity change, world reentry")
