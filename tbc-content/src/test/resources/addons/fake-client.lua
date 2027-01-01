-- As much of the 2.4.3 client as CompanionPartyBar needs to load, with two bags, a mouse and units.
sent = {}
items = {}
cursor = nil
units = {}
now = 0
frames = {}

local function any() return nil end
local widget = {}
widget.__index = function(_, key) return widget[key] or any end
function widget:SetScript(name, func) self.scripts[name] = func end
function widget:GetScript(name) return self.scripts[name] end
function widget:HookScript(name, func)
    local old = self.scripts[name]
    self.scripts[name] = function(...) old(...) func(...) end
end
function widget:CreateTexture() return newWidget() end
function widget:CreateFontString() return newWidget() end
function widget:GetFrameLevel() return 1 end
function widget:Show() self.shown = true end
function widget:Hide() self.shown = false end
function widget:IsShown() return self.shown end
function widget:SetAlpha(alpha) self.alpha = alpha end
function widget:SetAttribute(name, value) self.attributes[name] = value end
function widget:GetAttribute(name) return self.attributes[name] end
-- Of a frame with one anchor, from that anchor.
function widget:SetPoint(_, _, _, x, y) self.x, self.y = x, y end
function widget:GetLeft() return self.x or 0 end
function widget:GetTop() return self.y or 0 end
function newWidget() return setmetatable({ scripts = {}, attributes = {}, shown = true }, widget) end

function CreateFrame(_, name)
    local frame = newWidget()
    if name then
        frames[name] = frame
        _G[name] = frame
    end
    return frame
end
UIParent, PlayerPortrait, WorldFrame, GameTooltip = newWidget(), newWidget(), newWidget(), newWidget()
DEFAULT_CHAT_FRAME, UIErrorsFrame = newWidget(), newWidget()
chat = {}
function DEFAULT_CHAT_FRAME:AddMessage(text) table.insert(chat, text) end
SlashCmdList = {}
table.getn = table.getn or function(t) return #t end
-- The functions of the client itself, also when an add-on hooked them. What the client does after it read another one counts as
-- done by the add-on, until the next click that it then refuses.
secure, stockRuns, tainted, blocked = {}, false, false, {}
function callStock(name)
    stockRuns = secure[_G[name]] or false
    tainted = tainted or not stockRuns
    _G[name]()
    stockRuns = false
end
function getglobal(name) return _G[name] end
function hooksecurefunc(name, func)
    local old = _G[name]
    local hooked = function(...)
        old(...)
        local stock = stockRuns
        stockRuns = false
        func(...)
        stockRuns = stock
    end
    secure[hooked] = secure[old]
    _G[name] = hooked
end
for _, name in ipairs({ "UnitFrame_Update", "UnitFrame_OnEvent", "QuestLog_UpdateQuestDetails", "DropItemOnUnit" }) do
    _G[name] = any
end
function GetTime() return now end
function UnitName(unit) return units[unit] and units[unit].name end
function UnitExists(unit) return units[unit] and 1 end
function UnitIsPlayer(unit) return units[unit] and units[unit].player and 1 end
function SendAddonMessage(_, body) table.insert(sent, body) end

local function key(bag, slot) return bag .. ":" .. slot end
function GetContainerNumSlots() return 16 end
function GetContainerItemInfo(bag, slot)
    local it = items[key(bag, slot)]
    if it then return "icon", it.count, it.locked end
end
function GetContainerItemLink(bag, slot)
    local it = items[key(bag, slot)]
    return it and it.link
end
function CursorHasItem() return cursor and 1 end
function GetCursorInfo()
    if cursor then return "item", 1, cursor.link end
end
function ClearCursor()
    if cursor then cursor.locked = nil end
    cursor = nil
end
function PickupContainerItem(bag, slot)
    cursor = items[key(bag, slot)]
    cursor.locked = 1
end
function SplitContainerItem(bag, slot) PickupStack(bag, slot) end
PickupStack = PickupContainerItem

-- What a test does.
function put(bag, slot, link) items[key(bag, slot)] = { count = 20, link = link } end
function lock(bag, slot) items[key(bag, slot)].locked = 1 end
function fire(frame, script, ...) frame.scripts[script](frame, ...) end
-- A click with the mouse on a button with SecureActionButtonTemplate.
function clickSecure(button, mouse)
    if button.scripts.OnMouseDown then fire(button, "OnMouseDown", mouse) end
    slashClick(button, mouse)
end
-- What /click does: no press. When code of an add-on comes before the macro, the client may refuse it.
function slashClick(button, mouse)
    if button.scripts.PreClick then
        table.insert(blocked, "RunMacroText()")
        fire(button, "PreClick", mouse)
    end
    local n = mouse == "LeftButton" and 1 or 2
    if tainted then
        tainted = false
        table.insert(blocked, "RunMacroText()")
        return
    end
    if button:GetAttribute("type" .. n) == "macro" then
        table.insert(sent, (string.gsub(button:GetAttribute("macrotext" .. n), "^/targetexact ", "target ")))
    end
    fire(button, "PostClick", mouse)
end
function receive(body) frames.CompanionPartyBarEvents.scripts.OnEvent(nil, "CHAT_MSG_ADDON", "CompanionBar", body) end
function gives()
    local out = {}
    for _, body in ipairs(sent) do
        if string.find(body, "^Give") then table.insert(out, body) end
    end
    return table.concat(out, " ")
end
