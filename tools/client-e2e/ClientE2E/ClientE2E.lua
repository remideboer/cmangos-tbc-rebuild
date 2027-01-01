-- Records what the player sees during one test and logs out. It judges nothing and presses nothing:
-- the runner sends real key messages and compares the record with the expectation.
-- Windows.lua does the same for the windows of an NPC; only there a key of the runner can press a button of a window.
-- The plan is a list of steps. The observer moves on when it sees the condition of a step and takes a picture;
-- the runner counts the pictures (jpg) to know which keys come next. One tga picture tells that the test is over.
local plan = ClientE2EPlan
if not plan then return end

local HISTORY = 1.0  -- seconds of rage and health kept, to know the state a cast started in
local SETTLE = 0.6   -- seconds after a hit in which the rage bar must have emptied
local PICTURE = 1.6  -- seconds between pictures: the file name has whole seconds, a second one would overwrite the first
local LOGOUT = 12    -- seconds after the end; meanwhile the server may refuse because of the combat
local lines, history, seen, facts = {}, {}, {}, {}
local started, ending, index, step, since
local owed, pictured, closed = 0, 0, false
local origin, moved, shown -- in a step with "moving": where it began, since when the character is on the way, and whether the picture of that is asked for
local shut = false
local pending, hits, blow = nil, 0, nil
local first, lowest = 100, 100
local casting, kicked, avoided = nil, false, false
local foes, found = {}, 0
local prey, calm
local bar, delays = {}, 0
local tip, looked

local tutorials = 0

local function note(kind, text)
    -- A quote or backslash in a game text would make the record harder to read back.
    table.insert(lines, string.format("%.2f|%s|%s", GetTime() - (started or GetTime()), kind,
        (string.gsub(text, '["\\]', ""))))
end

-- A line only when something changed.
local function fact(kind, text)
    if facts[kind] ~= text then
        facts[kind] = text
        note(kind, text)
    end
end

-- Setup only: keys for selecting, starting the swing and chat commands. They work in combat because the macros
-- are fixed beforehand. The ability under test is pressed on the normal action bar.
local helpers = {}
for key, macro in pairs(plan.helpers or {}) do
    local button = CreateFrame("Button", "ClientE2E" .. key, UIParent, "SecureActionButtonTemplate")
    button:SetAttribute("type", "macro")
    button:SetAttribute("macrotext", macro)
    helpers[key] = button
    -- Now, because an enemy can attack during the login and in combat the client refuses it.
    -- "click:<button> <mouse button>" ties the key to a button of somebody else, without a macro. The client refuses the first
    -- /click on a button that an add-on made, whoever made it (round 36); with a key or the mouse no macro is running.
    local _, _, name, mouse = string.find(macro, "^click:(%S+) (%S+)$")
    SetOverrideBindingClick(button, true, key, name or "ClientE2E" .. key, mouse or "LeftButton")
end

local function lit(button)
    -- The colour of the icon is what the player sees; stock UI darkens a button that cannot be used.
    local r, g, b = getglobal("ActionButton" .. button .. "Icon"):GetVertexColor()
    return r > 0.9 and g > 0.9 and b > 0.9
end

-- The message still goes to the window that the player sees.
local before, known = geterrorhandler(), {}
seterrorhandler(function(message)
    local text = string.gsub(tostring(message), "\\", "/")
    if not known[text] then
        known[text] = true
        note("lua", text)
    end
    return before(message)
end)

local function percent(unit)
    if not UnitExists(unit) or UnitHealthMax(unit) <= 0 then return 0 end
    local health = math.floor(UnitHealth(unit) * 100 / UnitHealthMax(unit) + 0.5)
    -- 0 means dead or missing. Some creatures stay at 1 health and go on fighting.
    return health == 0 and UnitHealth(unit) > 0 and 1 or health
end

local function flag(value) return value and 1 or 0 end

-- Some spawns have more than one kind of enemy: then only the start of the name is known.
local function named(name, unit, starts)
    return name ~= nil and (name == unit or starts ~= nil and string.sub(name, 1, string.len(starts)) == starts)
end

local function ready(button)
    local start = GetActionCooldown(button)
    return start == 0
end

-- Seconds on the icon of an action button; 0 when it only waits for the global cooldown.
local function waiting(button)
    local start, duration = GetActionCooldown(button)
    return start > 0 and duration > 1.6 and duration or 0
end

-- Seconds on the icon of an item in the bags; nil when it is not there.
local function bagCooldown(item)
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            local link = GetContainerItemLink(bag, slot)
            if link and string.find(link, "item:" .. item .. ":", 1, true) then
                local start, duration = GetContainerItemCooldown(bag, slot)
                return start > 0 and duration > 1.6 and duration or 0
            end
        end
    end
end

-- Whether the unit carries the aura; the names of all for the record.
local function auras(read, unit, wanted)
    local names, found = {}, false
    for i = 1, 40 do
        local name = read(unit, i)
        if not name then break end
        names[i] = name
        found = found or name == wanted
    end
    return found, table.concat(names, "/")
end

-- Applications of a debuff or charges of a buff; the client gives 0 for one that does not stack.
local function stacks(unit, wanted)
    for _, list in ipairs({ UnitDebuff, UnitBuff }) do
        for i = 1, 40 do
            local name, _, _, count = list(unit, i)
            if not name then break end
            if name == wanted then return math.max(count or 1, 1) end
        end
    end
    return 0
end

local mapped -- the zone that the map shows

-- Where the target stands: from -0.5 (left edge of the view) to 0.5, nil when its nameplate is not in view.
-- The plate of the target is the only opaque one of that name.
local function bearing()
    local name = UnitName("target")
    if not name then return end
    for _, plate in ipairs({ WorldFrame:GetChildren() }) do
        if not plate:GetName() and plate:IsShown() and plate:GetAlpha() > 0.99 then
            for _, region in ipairs({ plate:GetRegions() }) do
                if region:GetObjectType() == "FontString" and region:GetText() == name then
                    return plate:GetCenter() / WorldFrame:GetWidth() - 0.5
                end
            end
        end
    end
end

-- The names of the totems that stand now, in the order fire, earth, water, air; "none" for an element without one.
local function totems()
    local names, count = {}, 0
    for slot = 1, 4 do
        local have, name = GetTotemInfo(slot)
        local stands = have and name and name ~= ""
        names[slot] = stands and name or "none"
        count = count + (stands and 1 or 0)
    end
    return names, count
end

-- What the target casts and the seconds until it is done.
local function enemyCast()
    local spell, _, _, _, _, ends = UnitCastingInfo("target")
    return spell, spell and ends / 1000 - GetTime() or 0
end

-- The names on the action bar of the pet, or nothing without one.
local function petBar()
    local names = {}
    for i = 1, UnitExists("pet") and 10 or 0 do
        local name = GetPetActionInfo(i)
        if name then names[#names + 1] = name end
    end
    return table.concat(names, "/")
end

-- The four spells on the action bar of the pet, each with 1 when the pet casts it by itself.
local function petAuto()
    local spells = {}
    for i = 4, UnitExists("pet") and 7 or 0 do
        local name, _, _, _, _, _, by = GetPetActionInfo(i)
        spells[#spells + 1] = (name or "none") .. " " .. (by and 1 or 0)
    end
    return table.concat(spells, "/")
end

-- The rank of a spell on the action bar of the pet, as the client writes it: "Rank 4".
local function petRank(spell)
    for i = 1, UnitExists("pet") and 10 or 0 do
        local name, rank = GetPetActionInfo(i)
        if name == spell then return rank or "" end
    end
end

-- What the character itself casts or channels, and when that ends.
local function ownCast()
    local spell, _, _, _, _, ends = UnitCastingInfo("player")
    if spell then return spell, 0, ends / 1000 end
    spell, _, _, _, _, ends = UnitChannelInfo("player")
    if spell then return spell, 1, ends / 1000 end
end

-- True when a line of this kind with all these texts was written since the step began.
local function happened(kind, ...)
    for _, entry in ipairs(seen) do
        if entry.kind == kind then
            local all = true
            for i = 1, select("#", ...) do
                local text = select(i, ...)
                if text and not string.find(entry.text, text, 1, true) then all = false end
            end
            if all then return true end
        end
    end
    return false
end

local function event(kind, text)
    note(kind, text)
    table.insert(seen, { kind = kind, text = text, at = GetTime() })
end

-- The lines that the player reads when the mouse is over a worn item, or over an item in the bags.
local function tooltip(slot, bag, button)
    tip = tip or CreateFrame("GameTooltip", "ClientE2ETip", nil, "GameTooltipTemplate")
    tip:SetOwner(WorldFrame, "ANCHOR_NONE")
    tip:ClearLines()
    if button then tip:SetAction(button) elseif bag then tip:SetBagItem(bag, slot) else tip:SetInventoryItem("player", slot) end
    local texts = {}
    for i = 1, tip:NumLines() do texts[i] = getglobal("ClientE2ETipTextLeft" .. i):GetText() or "" end
    return texts
end

-- The numbers of the character window. Percentages and seconds in hundredths.
local function characterWindow()
    local low, high = UnitDamage("player")
    local base, plus, minus = UnitAttackPower("player")
    local defense, more = UnitDefense("player")
    return string.format("armor=%d;health=%d;strength=%d;stamina=%d;attack=%d;low=%.0f;high=%.0f;speed=%.0f;crit=%.0f;dodge=%.0f;parry=%.0f;block=%.0f;"
        .. "defense=%d;expertise=%d;rating=%d;fire=%d;firecrit=%.0f;ranged=%.0f;mana=%d", (select(2, UnitArmor("player"))), UnitHealthMax("player"),
        (select(2, UnitStat("player", 1))), (select(2, UnitStat("player", 3))), base + plus + minus, low, high, UnitAttackSpeed("player") * 100,
        GetCritChance() * 100, GetDodgeChance() * 100, GetParryChance() * 100, GetBlockChance() * 100, defense + more, (GetExpertise()),
        GetCombatRating(9), GetSpellBonusDamage(3), GetSpellCritChance(3) * 100, (UnitRangedDamage("player")) * 100, UnitManaMax("player"))
end

-- What the reputation window has about these factions; a faction it does not show is left out.
local function factions(wanted)
    local list = {}
    for i = 1, GetNumFactions() do
        local name, _, _, _, _, earned = GetFactionInfo(i)
        for _, one in ipairs(wanted) do
            if name == one then table.insert(list, string.format("%s:%d", name, earned)) end
        end
    end
    table.sort(list)
    return table.concat(list, "/")
end

-- Points in every talent that has some.
local function talents()
    local names, spent = {}, 0
    for tab = 1, GetNumTalentTabs() do
        for i = 1, GetNumTalents(tab) do
            local name, _, _, _, rank = GetTalentInfo(tab, i)
            if rank > 0 then
                spent = spent + rank
                table.insert(names, name .. " " .. rank)
            end
        end
    end
    return spent, table.concat(names, "/")
end

-- Which of the wanted spells are in the book.
local function known(wanted)
    local names = {}
    for i = 1, 500 do
        local name = GetSpellName(i, "spell")
        if not name then break end
        for _, one in ipairs(wanted) do if name == one then names[#names + 1] = name end end
    end
    return names
end

local function place(item)
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            local link = GetContainerItemLink(bag, slot)
            if link and string.find(link, "item:" .. item .. ":", 1, true) then return bag .. " " .. slot end
        end
    end
    return "item:" .. item
end

-- A spell that waits for an item takes it only from "/use bag slot". A helper names the item as item:25110, and its place
-- can change during the test.
local function aim()
    if InCombatLockdown() then return end
    for key, macro in pairs(plan.helpers or {}) do
        if string.find(macro, "/use item:", 1, true) then
            local text = string.gsub(macro, "item:(%d+)", place)
            if helpers[key]:GetAttribute("macrotext") ~= text then helpers[key]:SetAttribute("macrotext", text) end
        end
    end
end

-- What the player reads in red over an item in the bags: what it asks for and the character does not have.
-- Nothing when it is not in the bags, or when the client does not know the item yet.
local function red(item)
    local bag, slot = string.match(place(item), "^(%d+) (%d+)$")
    if not bag or #tooltip(tonumber(slot), tonumber(bag)) < 2 then return end
    local texts = {}
    for i = 1, tip:NumLines() do
        for _, side in ipairs({ "Left", "Right" }) do
            local line = getglobal("ClientE2ETipText" .. side .. i)
            if line and line:IsShown() and line:GetText() then
                local r, g, b = line:GetTextColor()
                if r > 0.9 and g < 0.3 and b < 0.3 then texts[#texts + 1] = line:GetText() end
            end
        end
    end
    return table.concat(texts, "/")
end

-- Every worn item, and every item in the bags with its number, in one line that does not depend on the bag it is in.
local function belongings()
    local list = {}
    for slot = 0, 19 do list[#list + 1] = string.match(GetInventoryItemLink("player", slot) or "", "item:(%d+)") end
    local counts = {}
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            local item = string.match(GetContainerItemLink(bag, slot) or "", "item:(%d+)")
            if item then counts[item] = GetItemCount(tonumber(item)) end
        end
    end
    for item, count in pairs(counts) do list[#list + 1] = item .. "x" .. count end
    table.sort(list)
    return table.concat(list, ",")
end

-- Rank, bonus and maximum of a skill, or nothing when the skill window does not have it.
local function skill(wanted)
    for i = 1, GetNumSkillLines() do
        local name, _, _, rank, extra, bonus, most = GetSkillLineInfo(i)
        if name == wanted then return rank, extra + bonus, most or 0 end
    end
end

-- For a helper key: the first of these gems in the bags that is not on its way already, into a socket of the open window.
function ClientE2E_Gem(item, socket)
    for bag = 0, 4 do
        for slot = 1, GetContainerNumSlots(bag) do
            local link = GetContainerItemLink(bag, slot)
            if link and string.find(link, "item:" .. item .. ":", 1, true) and not select(3, GetContainerItemInfo(bag, slot)) then
                PickupContainerItem(bag, slot)
                ClickSocketButton(socket)
                return
            end
        end
    end
end

-- The bars for breath, fatigue and the like that are on the screen now.
local function timers()
    local names, seconds = {}, 0
    for i = 1, 3 do
        local name = GetMirrorTimerInfo(i)
        if name and name ~= "UNKNOWN" then
            names[#names + 1] = name
            seconds = GetMirrorTimerProgress(name) / 1000
        end
    end
    return names, seconds
end

-- Everybody in the raid as name=group, in the order of the names.
local function raid()
    local names = {}
    for i = 1, GetNumRaidMembers() do
        local name, _, group = GetRaidRosterInfo(i)
        names[i] = string.format("%s=%d", tostring(name), group or 0)
    end
    table.sort(names)
    return table.concat(names, "/")
end

local conditions = {
    -- Hurt by a fall, lava or water, so many times.
    env = function(s)
        local times = 0
        for _, entry in ipairs(seen) do
            if entry.kind == "env" and string.find(entry.text, "type=" .. s.type .. ";", 1, true) then times = times + 1 end
        end
        return times >= (s.count or 1)
    end,
    timer = function(s)
        local found = false
        for _, name in ipairs((timers())) do found = found or name == s.timer end
        return found == s.on
    end,
    -- Not while the server moves the character, as in fear.
    control = function(s) return (HasFullControl() ~= nil and HasFullControl() ~= false) == s.on end,
    loot = function() return happened("loot") end,
    closed = function() return shut end, -- the last window, also when auto loot was faster than the step
    -- 0 mana, 1 rage, 3 energy.
    power = function(s) return (UnitPowerType("player")) == s.kind end,
    known = function(s) return #known({ s.spell }) > 0 end,
    skill = function(s) return (skill(s.skill) or 0) >= s.rank end,
    target = function(s)
        if named(UnitName("target"), s.unit, s.starts) and percent("target") > 0 and percent("target") >= s.full
            and (not s.range or IsActionInRange(s.range) == 1) then
            first, lowest = percent("target"), percent("target")
            note("target", "health=" .. first)
            return true
        end
    end,
    damaged = function() return percent("target") > 0 and percent("target") < first end,
    lit = function(s) return percent("target") > 0 and lit(s.button) end,
    hits = function(s) return hits >= s.count end,
    -- So many blows of an enemy that landed on the player.
    blows = function(s)
        local landed = 0
        for _, entry in ipairs(seen) do
            if entry.kind == "log" and string.find(entry.text, "SWING_DAMAGE;", 1, true) == 1 and string.find(entry.text, ";by=" .. s.by .. ";to=" .. plan.character .. ";", 1, true) then
                landed = landed + 1
            end
        end
        return landed >= s.count
    end,
    -- Whole again after having been damaged.
    full = function(s) return lowest <= s.low and percent("target") >= 99 end,
    log = function(s) return happened("log", s.kind, s.spell, s.by, s.to, s.how) end,
    cast = function(s) return happened("cast", "succeeded;spell=" .. s.spell) end,
    chat = function(s) return happened("chat", s.text) end,
    -- Words of a player; the text has to be exactly this.
    talk = function(s)
        for _, entry in ipairs(seen) do
            if entry.kind == "talk" and (string.match(entry.text, ";from=([^;]*)")) == s.from and (string.match(entry.text, "^kind=(%a+)")) == s.say
                and (not s.text or string.match(entry.text, ";text=(.*)$") == s.text) then return true end
        end
        return false
    end,
    member = function(s) return UnitName("party1") == s.unit end,
    raid = function(s) return string.find("/" .. raid() .. "/", "/" .. s.unit .. "=" .. s.group .. "/", 1, true) ~= nil end,
    -- A blow of this enemy on the player or on a watched companion.
    foul = function(s) return happened("log", "SWING_", ";by=" .. s.by .. ";") or happened("ally", "SWING_", ";by=" .. s.by .. ";") end,
    -- The client writes some refusals in the chat window.
    error = function(s) return happened("error", s.text) or happened("chat", s.text) end,
    unit = function(s) return UnitName(s.who) == s.unit end,
    -- After Play on a companion UnitName("player") still gives the character of the login; CompanionPartyBar writes the name on the portrait.
    playing = function(s) return PlayerName:GetText() == s.unit end,
    -- A pet with this name on its bar; the name of the pet itself is chosen by the server.
    petspell = function(s) return string.find("/" .. petBar() .. "/", "/" .. s.spell .. "/", 1, true) ~= nil end,
    petauto = function(s) return string.find(petAuto(), s.spell, 1, true) == 1 end, -- the first spell
    petrank = function(s) return petRank(s.spell) == s.rank end,
    tutorial = function() return tutorials > 0 end,
    pet = function(s) return (UnitExists("pet") ~= nil and UnitExists("pet") ~= false) == s.on end,
    -- The client calls a companion the pet when there is no own one.
    petother = function(s) return UnitExists("pet") and UnitName("pet") ~= s.unit end,
    petnear = function(s) return UnitExists("pet") and (CheckInteractDistance("pet", 3) ~= nil) == s.on end,
    -- The start of a test that uses up items.
    bags = function(s) return (not s.none or GetItemCount(s.none) == 0) and GetItemCount(s.item) >= s.atLeast end,
    made = function(s) return GetItemCount(s.item) > 0 end,
    hurt = function(s)
        return percent(s.who) > 0 and UnitHealth(s.who) < UnitHealthMax(s.who) and ready(s.button)
    end,
    kicked = function() return kicked end,
    healthy = function(s) return percent(s.who) >= s.full end,
    -- Steering, for the setup only: the target is in view, in front, or within the range of a button.
    view = function() return bearing() ~= nil end,
    ahead = function() local at = bearing(); return at and math.abs(at) < 0.12 end,
    reach = function(s) return IsActionInRange(s.range) == 1 end,
    near = function() return CheckInteractDistance("target", 3) ~= nil end,
    dark = function(s) return not lit(s.button) end,
    avoided = function() return avoided end,
    -- The number and the highlighted button: the server can put a stance on without the client showing it.
    stance = function(s) return GetShapeshiftForm() == s.form and select(3, GetShapeshiftFormInfo(s.form)) ~= nil end,
    -- With emote: also when the enemy says that it runs away, because the shown percentage is rounded.
    low = function(s) return percent("target") > 0 and (percent("target") <= s.at or s.emote ~= nil and happened("emote", s.emote)) end,
    apart = function() return percent("target") > 0 and not CheckInteractDistance("target", 3) end,
    -- So much health, in percent. A test that is done again can begin with the wounds of the last one.
    whole = function(s) return UnitHealth("player") >= UnitHealthMax("player") * s.at / 100 end,
    -- So much mana, for a test after one that has spent it.
    rested = function(s) return UnitMana("player") >= s.mana end,
    spent = function(s) return UnitManaMax("player") - UnitMana("player") >= s.mana end,
    missing = function(s) return UnitHealth("player") > 0 and UnitHealthMax("player") - UnitHealth("player") >= s.health end,
    stacks = function(s) return stacks(s.who or "player", s.spell) >= s.count end,
    poisoned = function() return select(4, GetWeaponEnchantInfo()) ~= nil end,
    -- One death, or as many as the step asks for. family: a word in the name, for several kinds of one enemy.
    death = function(s)
        local dead = 0
        for _, entry in ipairs(seen) do
            if entry.kind == "death" and (entry.text == s.unit or s.family and string.find(entry.text, s.family, 1, true)) then dead = dead + 1 end
        end
        -- The own companion is always in sight as a unit, whatever the combat log says.
        return dead >= (s.count or 1) or s.pet and UnitIsDead("pet")
    end,
    -- So many blows have moved the end of the running cast.
    delayed = function(s) return delays >= s.count end,
    totems = function(s) return select(2, totems()) >= s.count end,
    -- The totem of this element has a name that begins so.
    totem = function(s) return string.sub((totems())[s.slot], 1, string.len(s.starts)) == s.starts end,
    petlow = function(s) return percent("pet") > 0 and percent("pet") <= s.at end,
    channeling = function() return select(2, ownCast()) == 1 end,
    still = function() return not ownCast() end,
    casting = function(s, now)
        local spell, left = enemyCast()
        -- The next key waits for the picture, so that must be able to come at once.
        return owed == 0 and now - pictured >= PICTURE and spell == s.spell and left >= s.left
    end,
    started = function(s) return happened("cast", "start;spell=" .. s.spell) end,
    -- Not a refusal in the global cooldown of the spell before.
    refused = function(s)
        for _, entry in ipairs(seen) do
            if entry.kind == "error" and entry.at - since >= s.later and string.find(entry.text, s.text, 1, true) then
                return true
            end
        end
    end,
    debuff = function(s) return (auras(UnitDebuff, s.who, s.spell)) end,
    buff = function(s) return (auras(UnitBuff, s.who, s.spell)) end,
    faded = function(s) return not auras(UnitBuff, s.who, s.spell) end,
    -- All these buttons have a cooldown, or none of them.
    cooling = function(s)
        for _, button in ipairs(s.buttons) do if waiting(button) == 0 then return false end end
        return true
    end,
    idle = function(s)
        for _, button in ipairs(s.buttons) do if waiting(button) > 0 then return false end end
        return true
    end,
    consumed = function(s) return GetItemCount(s.item) == 0 end,
    heal = function(s) return happened("heal", s.to) end,
    clean = function(s) return not auras(UnitDebuff, s.who, s.spell) end,
    -- In a dungeon, after the loading screen.
    inside = function() return (IsInInstance()) ~= nil end,
    zone = function(s) return GetRealZoneText() == s.zone end,
    -- With ever: also when it was said before this step.
    said = function(s)
        for _, line in ipairs(s.ever and lines or {}) do
            if string.find(line, "|said|", 1, true) and string.find(line, s.text, 1, true) then return true end
        end
        return happened("said", s.text)
    end,
    gone = function() return not UnitExists("target") end,
    -- So many different enemies of the watched name have struck at the player.
    foes = function(s) return found >= s.count end,
    -- Out of the range of a button; without a target the range is unknown.
    far = function(s) return IsActionInRange(s.range) == 0 end,
    -- The combat begins a moment after the first arrow, so no combat only counts when it lasts.
    over = function(_, now)
        if not UnitExists("target") or UnitIsDead("target") then return true end
        calm = not UnitAffectingCombat("player") and (calm or now) or nil
        return calm ~= nil and now - calm >= 1.5
    end,
    fight = function() return UnitAffectingCombat("player") end,
    -- Out of the combat, and that lasts.
    quiet = function(_, now)
        calm = not UnitAffectingCombat("player") and (calm or now) or nil
        return calm ~= nil and now - calm >= 1.5
    end,
    dead = function() return UnitIsDead("player") and not UnitIsGhost("player") end,
    ghost = function() return UnitIsGhost("player") end,
    alive = function() return not UnitIsDeadOrGhost("player") end,
    ally = function(s) return happened("ally", s.kind, s.by, s.to) end,
    combo = function(s) return GetComboPoints() >= s.count end,
    wait = function(s, now) return now - since >= s.wait end,
}

-- For Windows.lua.
ClientE2E = { event = event, conditions = conditions }

-- What stands on the action bars, page after page: "1:Fireball". A button that is there but draws nothing is "?".
-- The quest log as the player reads it, also what CompanionPartyBar makes of it: "Kobold Candles [open] Large Candle: 5/8 & ...".
local function questLog()
    local list = {}
    for i = 1, (GetNumQuestLogEntries()) do
        local title, _, _, _, header, _, complete = GetQuestLogTitle(i)
        if title and not header then
            local lines = {}
            for n = 1, GetNumQuestLeaderBoards(i) do lines[n] = tostring((GetQuestLogLeaderBoard(n, i))) end
            local state = complete and (complete < 0 and "failed" or "done") or "open"
            local line = string.format("%s [%s] %s", string.gsub(title, "^%[%d+%] ", ""), state, table.concat(lines, ", "))
            list[#list + 1] = (string.gsub(line, "[;|]", ","))
        end
    end
    table.sort(list)
    return table.concat(list, " & ")
end
local function bars()
    local list = {}
    for slot = 1, 120 do
        if HasAction(slot) then
            local kind, id, book = GetActionInfo(slot)
            local name = kind == "spell" and GetSpellName(id, book or "spell") or kind
            list[#list + 1] = slot .. ":" .. (GetActionTexture(slot) and tostring(name) or "?")
        end
    end
    return table.concat(list, "/")
end

local function begin(now)
    index = index + 1
    step, since, seen, kicked, avoided, calm = plan.steps[index], now, {}, false, false, nil
    lowest = percent("target") > 0 and percent("target") or 100
    origin, moved, shown = nil, nil, false
    if step then note("step", step.name) end
end

local function finish(now)
    ending, step = now, nil
    note("done", "hits=" .. hits)
end

local function setupProblem(now, reason)
    note("setup", reason)
    finish(now)
end

local function advance(now)
    if conditions[step.cond](step, now) then
        note("met", step.name)
        -- The runner counts on two pictures of a step with "moving", also when nothing moved.
        owed = owed + (step.moving and not shown and 2 or 1)
        local clear = step.clear and helpers[step.clear]
        -- One more press of the runner must not select another enemy.
        if clear and not InCombatLockdown() then clear:SetAttribute("macrotext", "") end
        begin(now)
        if not step then finish(now) end
    elseif now - since > step.seconds then
        note("timeout", step.name)
        if step.setup then
            setupProblem(now, string.format("%s (last target %s at %d%%)", step.setup, tostring(UnitName("target")), percent("target")))
        else
            finish(now)
        end
    end
end

local function sample(now)
    aim()
    local rage, health = UnitMana("player"), percent("target")
    table.insert(history, { at = now, rage = rage, health = health })
    while history[1].at < now - HISTORY do table.remove(history, 1) end
    if pending then
        if rage < pending.after then pending.after = rage end
        if now - pending.at >= SETTLE then
            note("hit", string.format("health=%d;rage=%d;damage=%d;after=%d;crit=%d",
                pending.health, pending.rage, pending.damage, pending.after, pending.crit))
            pending = nil
            hits = hits + 1
        end
    end
    local watch = plan.watch
    if health > 0 and not ending then
        if watch.lit then fact("state", string.format("health=%d;rage=%d;lit=%d", health, rage, flag(lit(watch.lit)))) end
        lowest = math.min(lowest, health)
        -- Not while choosing: the key also passes damaged dummies.
        if watch.stayDamaged and index > 1 and lowest < 70 and health >= 90 then
            -- One that should have died is whole at once, and the fight goes on.
            local lethal = blow and watch.health and now - blow.at < 1.5 and blow.damage >= (blow.health - 1) / 100 * watch.health
            if lethal then lowest = health else return setupProblem(now, "dummy back at full health during the fight") end
        end
    end
    if (watch.enemy or watch.starts) and named(UnitName("target"), watch.enemy, watch.starts) then
        fact("enemy", string.format("health=%d;dead=%d", health, flag(UnitIsDead("target"))))
        prey = UnitGUID("target")
    end
    if watch.melee then fact("melee", "near=" .. flag(IsActionInRange(watch.melee) == 1)) end
    if watch.own then fact("own", "health=" .. UnitHealth("player")) end
    if watch.frame then
        -- What stands on the screen; the client can have no target while its window is still there (D-25).
        local bar = getglobal("TargetFrameHealthBar")
        local _, most = bar:GetMinMaxValues()
        fact("frame", string.format("shown=%d;unit=%s;name=%s;bar=%.0f;dead=%d", flag(getglobal("TargetFrame"):IsVisible()), UnitName("target") or "none",
            tostring(getglobal("TargetName"):GetText()), most > 0 and bar:GetValue() * 100 / most or 0, flag(getglobal("TargetDeadText"):IsVisible())))
    end
    if watch.bound then
        local soulbound, texts = false, tooltip(watch.bound)
        for _, text in ipairs(texts) do soulbound = soulbound or text == ITEM_SOULBOUND end
        fact("bound", string.format("lines=%d;soulbound=%d", #texts, flag(soulbound)))
    end
    if watch.worn then
        for _, text in ipairs(tooltip(watch.worn)) do
            local left, most = string.match(text, "^Durability (%d+) / (%d+)")
            if left then fact("worn", string.format("now=%d;max=%d", left, most)) end
        end
    end
    -- Half a second apart: these read much.
    if now - (looked or 0) >= 0.5 then
        looked = now
        -- The health is for a second test that starts with a new login.
        if watch.sheet then fact("sheet", characterWindow()); ClientE2EResult.health = UnitHealthMax("player") end
        for _, slot in ipairs(watch.tips or {}) do
            local text = table.concat(tooltip(slot), "/")
            fact("tip" .. slot, "text=" .. text)
            if string.find(text, "/Crusader/", 1, true) then ClientE2EResult.enchanted = "yes" end
        end
        if watch.talents then
            local spent, names = talents()
            fact("talents", string.format("free=%d;spent=%d;names=%s", UnitCharacterPoints("player"), spent, names))
            ClientE2EResult.talents = names
        end
        if watch.factions then
            local list = factions(watch.factions)
            fact("factions", "names=" .. list)
            ClientE2EResult.factions = list
        end
        for _, item in ipairs(watch.red or {}) do
            local text = red(item)
            if text then fact("red" .. item, "text=" .. text) end
        end
        -- The whole tooltip of an item in the bags, once the client knows the item.
        for _, item in ipairs(watch.texts or {}) do
            local bag, slot = string.match(place(item), "^(%d+) (%d+)$")
            local texts = bag and tooltip(tonumber(slot), tonumber(bag)) or {}
            if #texts > 1 then fact("text" .. item, "text=" .. table.concat(texts, "/")) end
        end
        -- What the player reads over a button: the spell on it, and its rank at the right.
        if watch.action then
            local name, rank = tooltip(nil, nil, watch.action)[1], getglobal("ClientE2ETipTextRight1")
            fact("action", string.format("name=%s;rank=%s", name or "none", rank and rank:IsShown() and rank:GetText() or "none"))
        end
        if watch.known then fact("known", "names=" .. table.concat(known(watch.known), "/")) end
    end
    if watch.bag then
        local counts = {}
        for i, item in ipairs(watch.bag) do counts[i] = string.format("i%d=%d", item, GetItemCount(item)) end
        fact("bag", table.concat(counts, ";"))
    end
    if watch.member then
        fact("member", string.format("name=%s;health=%d;max=%d", UnitName("party1") or "none", UnitHealth("party1") or 0, UnitHealthMax("party1") or 0))
    end
    if watch.raid then fact("raid", "names=" .. raid()) end
    if watch.targetBuffs then fact("targetbuffs", string.format("of=%s;names=%s", UnitName("target") or "none", (select(2, auras(UnitBuff, "target"))))) end
    if watch.room then
        local free = 0
        for bag = 0, 4 do
            for slot = 1, GetContainerNumSlots(bag) do if not GetContainerItemLink(bag, slot) then free = free + 1 end end
        end
        fact("room", "free=" .. free)
    end
    -- One skill, or a list: then skill1, skill2 and so on.
    local many = type(watch.skill) == "table"
    for i, name in ipairs(many and watch.skill or { watch.skill }) do
        local rank, bonus, most = skill(name)
        if rank then fact(many and "skill" .. i or "skill", string.format("name=%s;rank=%d;bonus=%d;max=%d", name, rank, bonus, most)) end
    end
    if watch.control then fact("control", "on=" .. flag(HasFullControl())) end
    if watch.timers then
        local names, seconds = timers()
        fact("timers", string.format("names=%s;seconds=%.0f", table.concat(names, "/"), seconds))
    end
    -- What has to be the same after a new login.
    if watch.kept then
        local x, y = GetPlayerMapPosition("player")
        ClientE2EResult.kept = string.format("%.0f/%.0f/%d/%s", x * 100000, y * 100000, GetMoney(), belongings())
        fact("kept", "all=" .. ClientE2EResult.kept)
    end
    if watch.stats then fact("stats", string.format("stamina=%d;spirit=%d", (select(2, UnitStat("player", 3))), (select(2, UnitStat("player", 5))))) end
    if watch.buttons then
        ClientE2EResult.buttons = bars()
        fact("buttons", string.format("who=%s;names=%s", tostring(PlayerName:GetText()), ClientE2EResult.buttons))
    end
    if watch.quests then
        ClientE2EResult.quests = questLog()
        fact("quests", "log=" .. ClientE2EResult.quests)
    end
    if watch.money then fact("money", "copper=" .. GetMoney()) end
    -- What the window for a trade with a companion says of it. The add-on remembers the last one over a logout: only while it is open.
    if watch.pocket and CompanionPartyBarTradeFrame and CompanionPartyBarTradeFrame:IsVisible() then
        local copper, free = string.match(CompanionPartyBarDB.lastTradeUi or "", "^TradeUI;(%d+);(%d+)$")
        fact("pocket", string.format("copper=%s;free=%s", copper or "none", free or "none"))
    end
    -- 0 mana, 1 rage, 3 energy.
    -- A test in which the player dies: that is no setup problem then.
    if watch.life then
        fact("life", string.format("state=%s;health=%d;mana=%d", UnitIsGhost("player") and "ghost" or UnitIsDead("player") and "dead" or "alive",
            UnitHealth("player"), UnitMana("player")))
        fact("falling", "on=" .. flag(IsFalling()))
        -- The two buttons of the window that asks what to do.
        local texts = {}
        for i = 1, 2 do
            local button = getglobal("StaticPopup1Button" .. i)
            texts[i] = StaticPopup1:IsVisible() and button:IsVisible() and button:GetText() or "none"
        end
        fact("popup", string.format("one=%s;two=%s", texts[1], texts[2]))
    end
    -- The letter beside the minimap: something waits in a mailbox.
    if watch.mail then
        ClientE2EResult.mail = flag(HasNewMail())
        fact("mail", "waiting=" .. ClientE2EResult.mail)
    end
    if watch.powerType then fact("powertype", "kind=" .. (UnitPowerType("player"))) end
    if watch.difficulty then fact("difficulty", "mode=" .. GetCurrentDungeonDifficulty()) end
    if watch.dodge then fact("dodge", string.format("tenths=%.0f", GetDodgeChance() * 10)) end
    if watch.ranged then
        -- What the character window shows at Ranged.
        local _, low, high = UnitRangedDamage("player")
        fact("ranged", string.format("low=%.0f;high=%.0f", low, high))
    end
    -- A button that flashes because its shot repeats by itself.
    if watch.repeats then fact("repeats", "on=" .. flag(IsAutoRepeatAction(watch.repeats))) end
    -- Tells two enemies with one name apart, and knows one that came back.
    if watch.guid then fact("guid", string.format("name=%s;guid=%s", UnitName("target") or "none", tostring(UnitGUID("target")))) end
    if watch.hand then fact("hand", "item=" .. (string.match(GetInventoryItemLink("player", 16) or "", "item:(%d+)") or "none")) end
    if watch.off then fact("off", "item=" .. (string.match(GetInventoryItemLink("player", 17) or "", "item:(%d+)") or "none")) end
    -- The number on the icon of a buff, 0 without it.
    if watch.charges then for i, buff in ipairs(watch.charges) do fact("charges" .. i, "now=" .. stacks("player", buff)) end end
    if watch.petbar then
        fact("petbar", string.format("level=%d;names=%s", UnitExists("pet") and UnitLevel("pet") or 0, petBar()))
        fact("petnear", "ten=" .. (UnitExists("pet") and flag(CheckInteractDistance("pet", 3)) or "none"))
        fact("petcast", "spell=" .. ((UnitCastingInfo("pet")) or "none"))
    end
    if watch.combat then fact("combat", "on=" .. flag(UnitAffectingCombat("player"))) end
    -- The crossed swords beside the own portrait.
    if watch.icon then fact("icon", "on=" .. flag(PlayerAttackIcon:IsVisible())) end
    -- Whom the selected enemy fights, and the own companion.
    if watch.victim then fact("victim", "name=" .. (UnitName("targettarget") or "none")) end
    if watch.pet then
        -- Until the server has told the name, and while the player leaves, the client says "Unknown".
        if UnitExists("pet") and UnitName("pet") ~= UNKNOWNOBJECT then ClientE2EResult.pet = UnitName("pet") end
        -- The first one: a test after a new login compares with what the pet or companion had before it put something on.
        if UnitExists("pet") and UnitHealthMax("pet") > 1 then ClientE2EResult.petfrom = ClientE2EResult.petfrom or UnitHealthMax("pet") end
        fact("pet", string.format("name=%s;health=%d;max=%d", UnitName("pet") or "none", percent("pet"), UnitExists("pet") and UnitHealthMax("pet") or 0))
    end
    -- The tips for new players: how many the client wanted to show since the login, and what it says of the setting.
    if watch.tutorials then
        ClientE2EResult.tutorials = tutorials
        fact("tutorials", string.format("count=%d;on=%d", tutorials, flag(TutorialsEnabled())))
    end
    if watch.petMana then fact("petmana", "now=" .. (UnitExists("pet") and UnitMana("pet") or 0)) end
    if watch.totems then fact("totems", "names=" .. table.concat((totems()), "/")) end
    if watch.petAuto then fact("petauto", "names=" .. petAuto()) end
    if watch.petRank then fact("petrank", string.format("spell=%s;rank=%s", watch.petRank, petRank(watch.petRank) or "none")) end
    if watch.portrait then
        fact("portrait", string.format("shown=%d;name=%s;drawn=%d;bar=%d;alpha=%d", flag(PetFrame:IsVisible()), UnitName("pet") or "none", ClientE2EDrawn or 0,
            flag(PetActionBarFrame:IsVisible()), PetFrame:GetAlpha() * 100))
    end
    -- What has a check mark in the open menu, such as that of a companion: "Follow/Defensive/DPS".
    if watch.menu then
        local on, i = {}, 1
        while DropDownList1 and DropDownList1:IsVisible() and getglobal("DropDownList1Button" .. i) and getglobal("DropDownList1Button" .. i):IsShown() do
            if getglobal("DropDownList1Button" .. i .. "Check"):IsShown() then on[#on + 1] = getglobal("DropDownList1Button" .. i):GetText() end
            i = i + 1
        end
        fact("menu", i == 1 and "closed" or "on=" .. table.concat(on, "/"))
    end
    -- What decides how often the own blows miss.
    if watch.aim then
        fact("aim", string.format("level=%d;target=%d;rating=%d;hand=%s", UnitLevel("player"), UnitLevel("target"), GetCombatRating(6),
            string.match(GetInventoryItemLink("player", 16) or "", "item:(%d+)") or "none"))
    end
    -- As the client judges the target: side 1 to 8, 2 is hostile and 5 friendly; prey is whether it may be attacked.
    if watch.regard then
        fact("regard", string.format("name=%s;level=%d;side=%d;prey=%d", UnitName("target") or "none", UnitLevel("target") or 0,
            UnitReaction("target", "player") or 0, flag(UnitCanAttack("player", "target"))))
    end
    if watch.checked and getglobal(watch.checked) then
        local box = getglobal(watch.checked)
        fact("checked", string.format("on=%d;enabled=%d", flag(box:GetChecked()), flag(box:IsEnabled())))
    end
    if watch.combo then fact("combo", "count=" .. GetComboPoints()) end
    if watch.who then fact("who", "name=" .. (UnitName("target") or "none")) end
    if watch.inside then fact("inside", string.format("on=%d;zone=%s", flag((IsInInstance())), tostring(GetRealZoneText()))) end
    if watch.bearing then
        local at = bearing()
        fact("bearing", at and string.format("at=%.1f", at) or "at=none")
    end
    if watch.position then
        -- After a journey the map still shows the old zone, and says 0, 0.
        if mapped ~= GetRealZoneText() then mapped = GetRealZoneText(); SetMapToCurrentZone() end
        local x, y = GetPlayerMapPosition("player")
        fact("position", string.format("x=%.0f;y=%.0f", x * 1000000, y * 1000000))
    end
    if watch.items then
        fact("items", string.format("used=%d;made=%d", GetItemCount(watch.items.used), GetItemCount(watch.items.made)))
    end
    if watch.cursor then fact("cursor", "on=" .. flag(CursorHasItem())) end
    if watch.offered then
        -- The first place in the window for a trade with a companion: what the add-on would show in the tooltip.
        local icon = CompanionPartyBarTradeSlot0 and CompanionPartyBarTradeSlot0.icon:GetTexture()
        for _, item in ipairs(watch.offered) do
            local name, _, _, _, _, _, _, _, _, texture = GetItemInfo(item)
            if icon and texture and string.lower(icon) == string.lower(texture) then
                fact("offered", string.format("name=%s;count=%s", name, CompanionPartyBarTradeSlot0.count:GetText() or "1"))
            end
        end
    end
    if watch.forms then
        local names = {}
        for i = 1, GetNumShapeshiftForms() do
            local _, name = GetShapeshiftFormInfo(i)
            names[i] = tostring(name)
        end
        fact("forms", string.format("count=%d;names=%s", #names, table.concat(names, "/")))
    end
    if watch.stance then
        local active = {}
        for i = 1, GetNumShapeshiftForms() do
            local _, name, on = GetShapeshiftFormInfo(i)
            if on then table.insert(active, tostring(name)) end
        end
        fact("stance", string.format("form=%d;active=%s", GetShapeshiftForm(), table.concat(active, "/")))
        -- For a second test that starts with a new login.
        ClientE2EResult.stance = table.concat(active, "/")
    end
    if watch.button then
        local usable, power = IsUsableAction(watch.button)
        fact("button", string.format("usable=%d;power=%d;lit=%d", flag(usable), flag(power), flag(lit(watch.button))))
    end
    if watch.usable then
        -- What colours the button of a spell, for one that has no button.
        local usable, power = IsUsableSpell(watch.usable)
        fact("usable", string.format("on=%d;power=%d", flag(usable), flag(power)))
    end
    if watch.auras then
        fact("debuffs", "names=" .. select(2, auras(UnitDebuff, "player")))
        fact("buffs", "names=" .. select(2, auras(UnitBuff, "player")))
    end
    if watch.armor then
        fact("armor", string.format("now=%d;stacks=%d", select(2, UnitArmor("player")), stacks("player", watch.armor)))
    end
    -- What the client itself has of the place. A function that is not there says nothing: then the line stays away.
    if watch.place and IsIndoors and IsSwimming and IsMounted then
        fact("place", string.format("inside=%d;swims=%d;rides=%d", flag(IsIndoors()), flag(IsSwimming()), flag(IsMounted())))
    end
    if watch.petBuffs then fact("petbuffs", "names=" .. select(2, auras(UnitBuff, "pet"))) end
    if watch.marks then fact("marks", "names=" .. select(2, auras(UnitDebuff, "target"))) end
    if watch.markStacks then fact("markstacks", "now=" .. stacks("target", watch.markStacks)) end
    if watch.rage then fact("rage", "now=" .. UnitMana("player")) end
    if watch.power then
        local base, plus, minus = UnitAttackPower("player")
        fact("power", string.format("attack=%d", base + plus + minus))
    end
    if watch.mana and UnitName("target") == watch.enemy and UnitManaMax("target") > 0 then
        fact("mana", string.format("percent=%.0f", UnitMana("target") * 100 / UnitManaMax("target")))
    end
    if watch.xp then
        ClientE2EResult.xp = UnitXP("player")
        fact("xp", string.format("now=%d;max=%d;level=%d", UnitXP("player"), UnitXPMax("player"), UnitLevel("player")))
    end
    if watch.stone then
        fact("stone", string.format("seconds=%.0f", bagCooldown(watch.stone) or -1))
        -- The client keeps the cooldown apart from the item in the bag (D-21).
        local start, duration = GetItemCooldown(watch.stone)
        fact("stonelist", string.format("seconds=%.0f", start > 0 and duration > 1.6 and duration or 0))
    end
    if watch.ammo then
        -- Of an empty slot the client says that there is one.
        local link = GetInventoryItemLink("player", 0)
        fact("ammo", string.format("item=%s;count=%d", link and string.match(link, "item:(%d+)") or "none", link and GetInventoryItemCount("player", 0) or 0))
    end
    if watch.bars then
        local spell, channel, ends = ownCast()
        -- A blow costs at most a second; more is the next cast of the same spell.
        if spell ~= bar.spell or spell and ends > bar.ends + 1.5 then
            delays = 0
        elseif spell and ends > bar.ends + 0.1 then
            delays = delays + 1
        end
        bar.spell, bar.ends = spell, ends
        fact("bars", spell and string.format("spell=%s;channel=%d;ends=%.0f", spell, channel, (ends - started) * 100) or "spell=none")
    end
    if watch.windows then ClientE2E.look(now) end
    if watch.near then fact("near", "ten=" .. flag(CheckInteractDistance("target", 3))) end
    if watch.enemyCast then
        fact("enemycast", string.format("spell=%s;bar=%d", (enemyCast()) or "none", flag(TargetFrameSpellBar:IsVisible())))
    end
    for _, button in ipairs(watch.cooldowns or {}) do
        -- Not running (0) while the spell itself still lasts, like Stealth; the button is dark then.
        local start, duration, running = GetActionCooldown(button)
        fact("cooldown" .. button, string.format("tenths=%.0f", start > 0 and running ~= 0 and duration * 10 or 0))
    end
    if watch.school then
        -- Longer than the global cooldown.
        local waiting, idle = {}, {}
        for i = 1, 500 do
            local name = GetSpellName(i, "spell")
            if not name then break end
            for _, wanted in ipairs(watch.school) do
                if name == wanted then
                    local start, duration = GetSpellCooldown(i, "spell")
                    table.insert(start > 0 and duration > 1.6 and waiting or idle, name)
                end
            end
        end
        fact("school", string.format("waiting=%s;idle=%s", table.concat(waiting, "/"), table.concat(idle, "/")))
    end
    -- The hand that asks for a target.
    if watch.log then fact("choose", tostring(flag(SpellIsTargeting()))) end
    if watch.aggro then fact("aggro", "on=" .. tostring(UnitName("targettargettarget"))) end
    if watch.bar then
        fact("bar", CastingBarFrame:IsVisible() and tostring(getglobal("CastingBarFrameText"):GetText()) or "hidden")
    end
    if UnitIsDeadOrGhost("player") and not ending and not watch.life then
        -- A spare step only serves to end the fight; what the test is about is already in the record.
        if step and step.spare then finish(now) else setupProblem(now, "the character died") end
    end
end

-- Position of the critical flag after the amount, in the 2.4 combat log.
-- DAMAGE_SPLIT: the part of a blow on somebody else that Blessing of Sacrifice gives to the paladin.
local CRITICAL = { SWING_DAMAGE = 6, DAMAGE_SPLIT = 6, SPELL_DAMAGE = 6, RANGE_DAMAGE = 6, SPELL_HEAL = 2 }

local function combat(kind, source, sourceName, target, targetName, ...)
    local me = UnitGUID("player")
    local swing = string.sub(kind, 1, 5) == "SWING"
    local spell = swing and "Attack" or select(2, ...)
    local from = swing and 1 or 4
    if plan.spell and source == me and spell == plan.spell then
        if kind == "SPELL_DAMAGE" then
            local rage, health = 0, 0
            for _, h in ipairs(history) do
                rage, health = math.max(rage, h.rage), math.max(health, h.health)
            end
            pending = { at = GetTime(), rage = rage, after = UnitMana("player"), damage = select(from, ...), health = health,
                crit = flag((select(from + CRITICAL[kind] - 1, ...))) }
            blow = pending
        else
            -- For a failed cast the text after the spell is the reason.
            note("combat", kind .. " " .. tostring(kind == "SPELL_CAST_FAILED" and select(from, ...) or targetName))
        end
    end
    if swing and plan.watch.stayDamaged and source == me and kind == "SWING_DAMAGE" then
        -- The bar can already be full again when this comes, so the lowest of the last second.
        local health = percent("target")
        for _, h in ipairs(history) do health = math.min(health, h.health) end
        blow = { at = GetTime(), damage = select(from, ...), health = health }
        note("swing", string.format("health=%d;damage=%d", blow.health, blow.damage))
    end
    -- The client drops a target that dies (D-25), often before the add-on can see it dead.
    if kind == "UNIT_DIED" and target == prey then fact("enemy", "health=0;dead=1") end
    -- A fall, lava or water: no source either.
    if kind == "ENVIRONMENTAL_DAMAGE" and target == me then
        local type, amount, _, _, _, absorbed = ...
        event("env", string.format("type=%s;amount=%d%s", tostring(type), amount, (absorbed or 0) > 0 and ";absorbed=" .. absorbed or ""))
    end
    -- A death has no source.
    if plan.watch.deaths and kind == "UNIT_DIED" then
        event("death", tostring(targetName))
        ClientE2EResult.killed = targetName
    end
    local spells = kind == "SPELL_CAST_START" and "start" or kind == "SPELL_CAST_SUCCESS" and "success"
    if spells and sourceName and plan.watch.caster == sourceName then
        event("caster", string.format("%s;spell=%s;id=%s", spells, tostring(spell), tostring((...))))
    end
    if sourceName and plan.watch.foes == sourceName and target == me and source and not foes[source] then
        found = found + 1
        foes[source] = true
        event("foe", string.format("n=%d;guid=%s", found, source))
    end
    -- What the watched enemy heals, also somebody else.
    if kind == "SPELL_HEAL" and sourceName and plan.watch.healer == sourceName then
        event("heal", string.format("spell=%s;to=%s;amount=%d", tostring(spell), tostring(targetName), select(from, ...)))
    end
    -- Helpers of the player whose names only begin so: totems and elementals.
    for _, start in ipairs(plan.watch.helpers or {}) do
        if CRITICAL[kind] and sourceName and source ~= me and string.sub(sourceName, 1, string.len(start)) == start then
            event("helper", string.format("%s;spell=%s;by=%s;to=%s;amount=%s", kind, tostring(spell), sourceName, tostring(targetName),
                tostring((select(from, ...)))))
        end
    end
    -- Spells of others that do no damage, such as Taunt and Fade of a companion.
    if sourceName and (kind == "SPELL_CAST_SUCCESS" or kind == "SPELL_AURA_APPLIED") then
        for _, one in ipairs(plan.watch.uses or {}) do
            if spell == one then event("uses", string.format("%s;spell=%s;by=%s;to=%s", kind, spell, sourceName, tostring(targetName))) end
        end
    end
    -- The blows of a companion and on it; the player is no party to them.
    -- "pet": the name of the own pet is only known in the game. A list: more than one companion.
    local allies = plan.watch.ally == "pet" and (UnitName("pet") or "") or plan.watch.ally
    for _, ally in ipairs(type(allies) == "table" and allies or { allies }) do
        local ticks = plan.watch.allyPeriodic and kind == "SPELL_PERIODIC_DAMAGE"
        if (sourceName == ally or targetName == ally) and (CRITICAL[kind] or ticks or string.find(kind, "_MISSED$")) then
            local numbers = ""
            if ticks then
                numbers = string.format(";amount=%d", (select(from, ...)))
            elseif CRITICAL[kind] then
                local resisted = kind ~= "SPELL_HEAL" and select(from + 2, ...) or 0
                numbers = string.format(";amount=%d;crit=%d%s", select(from, ...), flag((select(from + CRITICAL[kind] - 1, ...))),
                    resisted > 0 and ";resisted=" .. resisted or "")
                if swing and select(from + 6, ...) then numbers = numbers .. ";glancing=1" end
                if swing and select(from + 7, ...) then numbers = numbers .. ";crushing=1" end
            end
            event("ally", string.format("%s;spell=%s;by=%s;to=%s%s", kind, tostring(spell), tostring(sourceName), tostring(targetName), numbers))
            break
        end
    end
    -- A spell that the player sends back: the client writes it as a blow of the enemy on itself.
    local back = kind == "SPELL_DAMAGE" and source == target and sourceName and sourceName == plan.watch.enemy
    if not plan.watch.log or (source ~= me and target ~= me and not back) then return end
    local where = plan.watch.units and ";unit=" .. tostring(target) or ""
    if CRITICAL[kind] or plan.watch.periodic and kind == "SPELL_PERIODIC_DAMAGE" then
        local blocked = kind ~= "SPELL_HEAL" and select(from + 3, ...) or 0
        avoided = avoided or target == me and swing and blocked > 0
        local absorbed = kind ~= "SPELL_HEAL" and select(from + 4, ...) or 0
        local school = swing and select(from + 1, ...) or 1
        local resisted = kind ~= "SPELL_HEAL" and select(from + 2, ...) or 0
        event("log", string.format("%s;spell=%s;by=%s;to=%s;amount=%d;crit=%d%s%s%s%s%s", kind, tostring(spell), tostring(sourceName),
            tostring(targetName), select(from, ...), flag((select(from + (CRITICAL[kind] or 6) - 1, ...))),
            blocked > 0 and ";blocked=" .. blocked or "", absorbed > 0 and ";absorbed=" .. absorbed or "",
            resisted > 0 and ";resisted=" .. resisted or "", school ~= 1 and ";school=" .. school or "",
            (swing and select(from + 6, ...) and ";glancing=1" or "") .. where))
    elseif plan.watch.periodicHeal and kind == "SPELL_PERIODIC_HEAL" then
        event("log", string.format("%s;spell=%s;by=%s;to=%s;amount=%d", kind, tostring(spell), tostring(sourceName), tostring(targetName), (select(from, ...))))
    elseif kind == "SWING_MISSED" or kind == "SPELL_MISSED" or kind == "RANGE_MISSED" or kind == "SPELL_AURA_APPLIED" then
        local how = kind ~= "SPELL_AURA_APPLIED" and select(from, ...)
        local missed = how and tonumber((select(from + 1, ...)))
        avoided = avoided or target == me and swing and (how == "DODGE" or how == "PARRY" or how == "BLOCK")
        event("log", string.format("%s;spell=%s;by=%s;to=%s%s%s", kind, tostring(spell), tostring(sourceName),
            tostring(targetName), (how and ";how=" .. tostring(how) or "") .. (missed and ";missed=" .. missed or ""), where))
    end
    if kind == (plan.watch.kickBy or "SPELL_AURA_APPLIED") and spell == plan.watch.kick and target == me then
        -- The client may already have ended the cast bar, in the same moment.
        local during = casting and (not casting.ended or GetTime() - casting.ended < 0.3)
        event("kick", "casting=" .. flag(during))
        kicked = kicked or during
    end
end

local CASTS = { UNIT_SPELLCAST_START = "start", UNIT_SPELLCAST_STOP = "stop", UNIT_SPELLCAST_SUCCEEDED = "succeeded",
    UNIT_SPELLCAST_FAILED = "failed", UNIT_SPELLCAST_INTERRUPTED = "interrupted" }

-- The cast bar of the target; "left": how long it still has to run, which a blow makes longer.
local function targetCast(what, unit, spell)
    if unit ~= "target" or not plan.watch.targetCasts then return end
    local name, _, _, _, _, finish = UnitCastingInfo(unit)
    event("targetcast", string.format("%s;spell=%s;by=%s%s", what, tostring(spell or name), tostring(UnitName(unit)),
        finish and string.format(";left=%.2f", finish / 1000 - GetTime()) or ""))
end

local events = CreateFrame("Frame")
local elapsed = 0
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("COMBAT_LOG_EVENT_UNFILTERED")
events:RegisterEvent("UI_ERROR_MESSAGE")
-- What the server says in the middle of the screen (SMSG_NOTIFICATION).
events:RegisterEvent("SYSMSG")
events:RegisterEvent("CHAT_MSG_SYSTEM")
-- "Your skill in Cooking has increased to 2."
events:RegisterEvent("CHAT_MSG_SKILL")
-- The yellow words in the middle of the screen, such as "Roasted Boar Meat: 1/4".
events:RegisterEvent("UI_INFO_MESSAGE")
events:RegisterEvent("CHAT_MSG_COMBAT_FACTION_CHANGE")
events:RegisterEvent("ADDON_ACTION_BLOCKED")
-- The same, with a window that offers to switch the add-on off.
events:RegisterEvent("ADDON_ACTION_FORBIDDEN")
events:RegisterEvent("TUTORIAL_TRIGGER")
events:RegisterEvent("BIND_ENCHANT")
events:RegisterEvent("REPLACE_ENCHANT")
events:RegisterEvent("LOOT_OPENED")
events:RegisterEvent("LOOT_CLOSED")
events:RegisterEvent("CHAT_MSG_SAY")
events:RegisterEvent("CHAT_MSG_YELL")
events:RegisterEvent("CHAT_MSG_PARTY")
events:RegisterEvent("CHAT_MSG_RAID")
events:RegisterEvent("CHAT_MSG_RAID_LEADER")
events:RegisterEvent("CHAT_MSG_RAID_WARNING")
events:RegisterEvent("READY_CHECK")
events:RegisterEvent("READY_CHECK_CONFIRM")
events:RegisterEvent("PARTY_INVITE_REQUEST")
events:RegisterEvent("CONFIRM_SUMMON")
events:RegisterEvent("CHAT_MSG_MONSTER_SAY")
events:RegisterEvent("CHAT_MSG_MONSTER_YELL")
events:RegisterEvent("CHAT_MSG_MONSTER_EMOTE")
for name in pairs(CASTS) do events:RegisterEvent(name) end
events:RegisterEvent("UNIT_SPELLCAST_DELAYED")
events:SetScript("OnEvent", function(_, name, ...)
    -- Also before the character is in the world.
    if name == "TUTORIAL_TRIGGER" then tutorials = tutorials + 1 end
    if name == "PLAYER_ENTERING_WORLD" then
        if started or UnitName("player") ~= plan.character then return end
        -- Not earlier: the client loads the previous record after this file has run.
        local previous = ClientE2EResult
        ClientE2EResult = { run = plan.run, lines = lines, character = plan.character, time = time() }
        started, index = GetTime(), 0
        if plan.watch.previous and previous then
            note("previous", string.format("character=%s;active=%s;killed=%s;said=%s;minutes=%d;talents=%s;enchanted=%s;pet=%s;factions=%s;kept=%s;health=%s;tutorials=%s;learned=%s;xp=%s;mail=%s;petfrom=%s;buttons=%s;quests=%s", tostring(previous.character), tostring(previous.stance),
                tostring(previous.killed), tostring(previous.said), previous.time and math.floor((time() - previous.time) / 60) or 0, tostring(previous.talents), tostring(previous.enchanted), tostring(previous.pet),
                tostring(previous.factions), tostring(previous.kept), tostring(previous.health), tostring(previous.tutorials), tostring(previous.learned), tostring(previous.xp), tostring(previous.mail), tostring(previous.petfrom), tostring(previous.buttons), tostring(previous.quests)))
        end
        -- A line that an add-on writes in the chat comes without an event. A link would break the record: only its name, and that it is one.
        if plan.watch.traded then
            hooksecurefunc(DEFAULT_CHAT_FRAME, "AddMessage", function(_, text)
                if not string.find(tostring(text), "^Traded ") then return end
                local plain = string.gsub(string.gsub(string.gsub(text, "|c%x%x%x%x%x%x%x%x", ""), "|r", ""), "|H.-|h(.-)|h", "%1")
                event("traded", string.format("link=%d;text=%s", flag(string.find(text, "|Hitem:", 1, true)), plain))
            end)
        end
        if plan.watch.position then SetMapToCurrentZone() end
        if plan.watch.plates then ShowNameplates() end
        -- The client then writes in Logs\taint.log what made it refuse an add-on something. The runner puts Config.wtf back.
        if plan.watch.taint then SetCVar("taintLog", "1") end
        note("ready", UnitName("player"))
        begin(started)
    elseif not started then
        return
    elseif name == "UI_ERROR_MESSAGE" or name == "SYSMSG" then
        event("error", tostring((...)))
    elseif name == "ADDON_ACTION_BLOCKED" or name == "ADDON_ACTION_FORBIDDEN" then
        event("blocked", string.format("by=%s;call=%s", tostring((...)), tostring(select(2, ...))))
    elseif name == "TUTORIAL_TRIGGER" then
        event("tutorial", "id=" .. tostring((...)))
    elseif name == "BIND_ENCHANT" or name == "REPLACE_ENCHANT" then
        event("asked", name)
    elseif name == "LOOT_OPENED" then
        if not plan.watch.loot then return end
        shut = false
        if GetNumLootItems() == 0 then event("loot", "n=0") end
        for i = 1, GetNumLootItems() do
            local _, item, count = GetLootSlotInfo(i)
            event("loot", string.format("n=%d;count=%d;item=%s", i, count or 0, (string.gsub(tostring(item), "%s+", " "))))
        end
    elseif name == "LOOT_CLOSED" then
        if plan.watch.loot then shut = true; event("closed", "") end
    elseif name == "CHAT_MSG_COMBAT_FACTION_CHANGE" then
        if plan.watch.factions then event("reputation", tostring((...))) end
    elseif name == "UI_INFO_MESSAGE" then
        if plan.watch.news then event("news", tostring((...))) end
    elseif name == "CHAT_MSG_SKILL" then
        if plan.watch.gains then event("gain", tostring((...))) end
    elseif name == "CHAT_MSG_SYSTEM" then
        if plan.watch.chat then event("chat", tostring((...))) end
    elseif name == "CHAT_MSG_SAY" or name == "CHAT_MSG_YELL" or name == "CHAT_MSG_PARTY"
        or name == "CHAT_MSG_RAID" or name == "CHAT_MSG_RAID_LEADER" or name == "CHAT_MSG_RAID_WARNING" then
        -- What players say, word for word, also the own words.
        if plan.watch.talk then
            local text, from, language = ...
            event("talk", string.format("kind=%s;from=%s;language=%s;text=%s", string.lower(string.sub(name, 10)), tostring(from), tostring(language), tostring(text)))
        end
    elseif name == "READY_CHECK" then
        if plan.watch.talk then event("talk", "kind=readycheck;from=" .. tostring((...))) end
    elseif name == "READY_CHECK_CONFIRM" then
        -- As the frames of the client do: they ask for everybody and use nothing that comes with the event. Only the leader gets an answer.
        for i = 1, GetNumRaidMembers() do
            local who, status = GetRaidRosterInfo(i), GetReadyCheckStatus("raid" .. i)
            if plan.watch.talk and (status == "ready" or status == "notready") then event("talk", string.format("kind=ready;from=%s;text=%d", tostring(who), flag(status == "ready"))) end
        end
    elseif name == "PARTY_INVITE_REQUEST" then
        if plan.watch.talk then event("talk", "kind=invite;from=" .. tostring((...))) end
    elseif name == "CONFIRM_SUMMON" then
        -- The question of a warlock, with the place where one would go.
        if plan.watch.talk then event("talk", string.format("kind=summon;from=%s;text=%s", tostring(GetSummonConfirmSummoner()), tostring(GetSummonConfirmAreaName()))) end
    elseif name == "CHAT_MSG_MONSTER_SAY" or name == "CHAT_MSG_MONSTER_YELL" then
        local text, by = ...
        if plan.watch.said then
            event("said", string.format("by=%s;text=%s", tostring(by), tostring(text)))
            if by == plan.watch.said then
                ClientE2EResult.said, ClientE2EResult.time = (ClientE2EResult.said or 0) + 1, time()
            end
        end
    elseif name == "CHAT_MSG_MONSTER_EMOTE" then
        local text, by = ...
        if plan.watch.emote and by == plan.watch.enemy then event("emote", string.format("by=%s;text=%s", tostring(by), tostring(text))) end
    elseif name == "UNIT_SPELLCAST_DELAYED" then
        targetCast("delayed", ...)
    elseif CASTS[name] then
        local unit, spell = ...
        targetCast(CASTS[name], unit, spell)
        if unit ~= "player" or not plan.watch.cast then return end
        event("cast", CASTS[name] .. ";spell=" .. tostring(spell))
        if CASTS[name] == "start" then
            casting = {}
        elseif CASTS[name] == "succeeded" then
            casting = nil
        elseif casting and CASTS[name] ~= "failed" then
            -- "failed" also comes for a second press during the cast.
            casting.ended = casting.ended or GetTime()
        end
    else
        local _, kind, source, sourceName, _, target, targetName, _ = ...
        combat(kind, source, sourceName, target, targetName, select(9, ...))
    end
end)
-- A picture shows the way of walking only while the character moves: a step with "moving" takes an extra one, 0.3 seconds, or that many, after it
-- leaves its place. The picture of the step before it may not wait for that: the runner presses nothing until it is there.
local function showMoving(now)
    if not step or not step.moving or shown then return end
    local x, y = GetPlayerMapPosition("player")
    origin = origin or { x = x, y = y }
    if not moved and (x ~= origin.x or y ~= origin.y) then moved = now end
    if moved and now - moved >= (type(step.moving) == "number" and step.moving or 0.3) then
        shown = true
        owed = owed + 1
        note("pictured", step.name)
    end
end

events:SetScript("OnUpdate", function(_, delta)
    elapsed = elapsed + delta
    if not started or elapsed < 0.05 then return end
    elapsed = 0
    local now = GetTime()
    showMoving(now)
    if owed > 0 and now - pictured >= PICTURE then
        owed, pictured = owed - 1, now
        Screenshot()
    elseif ending and not closed and now - pictured >= PICTURE then
        -- Another kind of file, because an early end must not look like the next step. The runner puts Config.wtf back.
        closed = true
        SetCVar("screenshotFormat", "tga")
        Screenshot()
    end
    sample(now)
    if step then
        if now - started > plan.seconds then
            note("timeout", step.name)
            finish(now)
        else
            advance(now)
        end
    elseif ending and not UnitAffectingCombat("player") and now - ending > LOGOUT then
        ending = now + 18 -- 30 s, longer than the logout countdown; retry only if the client is still here after that
        note("logout", "")
        Logout()
    end
end)
