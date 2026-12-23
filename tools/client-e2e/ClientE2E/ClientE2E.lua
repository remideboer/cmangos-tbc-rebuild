-- Records what the player sees during one test and logs out. It judges nothing and presses nothing:
-- the runner sends real key messages and compares the record with the expectation.
local plan = ClientE2EPlan
if not plan then return end

local HISTORY = 1.0  -- seconds of rage and health kept, to know the state a cast started in
local SETTLE = 0.6   -- seconds after a hit in which the rage bar must have emptied
local lines, history = {}, {}
local last, pending, ending, shot
local chosen, first, lowest, pictures = nil, 100, 100, 0
local hits, started = 0, nil

local function note(kind, text)
    table.insert(lines, string.format("%.2f|%s|%s", GetTime() - (started or GetTime()), kind, text))
end

local function picture()
    pictures = pictures + 1
    Screenshot()
end

-- Setup only: one key. It goes to the next enemy until the observer has seen a whole dummy in melee range;
-- from then on it only starts the swing. Execute itself is pressed on the normal action bar.
local start = CreateFrame("Button", "ClientE2EStart", UIParent, "SecureActionButtonTemplate")
start:SetAttribute("type", "macro")
start:SetAttribute("macrotext", "/targetenemy")

local function lit()
    -- The colour of the icon is what the player sees; stock UI darkens a button that cannot be used.
    local r, g, b = getglobal("ActionButton" .. plan.button .. "Icon"):GetVertexColor()
    return r > 0.9 and g > 0.9 and b > 0.9
end

local function targetHealth()
    if not UnitExists("target") or UnitHealthMax("target") <= 0 then return 0 end
    return math.floor(UnitHealth("target") * 100 / UnitHealthMax("target") + 0.5)
end

-- The runner stops at the second picture, so every end takes pictures up to two.
local function finish(now)
    ending = now
    note("done", "hits=" .. hits)
    picture()
end

local function setupProblem(now, reason)
    note("setup", reason)
    finish(now)
end

local function choose(now)
    local name, health = UnitName("target"), targetHealth()
    if name == plan.target and health >= plan.full and IsActionInRange(plan.button) == 1 then
        chosen, first, lowest = now, health, health
        note("target", "health=" .. health)
        start:SetAttribute("macrotext", "/startattack")
    elseif now - started > plan.chooseSeconds then
        setupProblem(now, string.format("no whole dummy in melee range, last target %s at %d%%", tostring(name), health))
    end
end

local function sample(now)
    local rage = UnitMana("player")
    local health = targetHealth()
    table.insert(history, { at = now, rage = rage, health = health })
    while history[1].at < now - HISTORY do table.remove(history, 1) end
    if pending then
        if rage < pending.after then pending.after = rage end
        if now - pending.at >= SETTLE then
            note("hit", string.format("health=%d;rage=%d;damage=%d;after=%d",
                pending.health, pending.rage, pending.damage, pending.after))
            pending = nil
            hits = hits + 1
        end
    end
    if health > 0 then
        local state = string.format("health=%d;rage=%d;lit=%d", health, rage, lit() and 1 or 0)
        if state ~= last then
            note("state", state)
            last = state
        end
        if lit() and not shot then
            shot = true
            note("screenshot", "button lit")
            picture()
        end
        if lowest < plan.full - 20 and health >= plan.full then
            return setupProblem(now, "dummy back at full health during the fight")
        end
        lowest = math.min(lowest, health)
    end
    if lowest >= first and now - chosen > plan.swingSeconds then
        setupProblem(now, "no swing landed on the dummy")
    end
end

local events = CreateFrame("Frame")
local elapsed = 0
events:RegisterEvent("PLAYER_ENTERING_WORLD")
events:RegisterEvent("COMBAT_LOG_EVENT_UNFILTERED")
events:RegisterEvent("UI_ERROR_MESSAGE")
events:SetScript("OnEvent", function(_, event, ...)
    if event == "PLAYER_ENTERING_WORLD" then
        if started or UnitName("player") ~= plan.character then return end
        -- Not earlier: the client loads the previous record after this file has run.
        ClientE2EResult = { run = plan.run, lines = lines }
        started = GetTime()
        SetOverrideBindingClick(start, true, plan.startKey, "ClientE2EStart")
        note("ready", UnitName("player"))
    elseif event == "UI_ERROR_MESSAGE" then
        note("error", tostring((...)))
    else
        local _, kind, source, _, _, _, target, _, _, name, _, damage = ...
        if not started or source ~= UnitGUID("player") or name ~= plan.spell then return end
        if kind == "SPELL_DAMAGE" then
            local rage, health = 0, 0
            for _, h in ipairs(history) do
                rage, health = math.max(rage, h.rage), math.max(health, h.health)
            end
            pending = { at = GetTime(), rage = rage, after = UnitMana("player"), damage = damage, health = health }
        else
            -- For a failed cast the amount is the reason.
            note("combat", kind .. " " .. tostring(kind == "SPELL_CAST_FAILED" and damage or target))
        end
    end
end)
events:SetScript("OnUpdate", function(_, delta)
    elapsed = elapsed + delta
    if not started or elapsed < 0.05 then return end
    elapsed = 0
    local now = GetTime()
    if ending and pictures < 2 and now - ending > 1.5 then picture() end
    if not ending and not chosen then
        choose(now)
    elseif not ending then
        sample(now)
        if not ending and (hits >= plan.hits or now - started > plan.seconds) then finish(now) end
    elseif not UnitAffectingCombat("player") and now - ending > 12 then
        -- The swing goes on until the dummy resets; that ends the combat. Meanwhile the server may refuse.
        ending = now + 18 -- 30 s, longer than the logout countdown; retry only if the client is still here after that
        note("logout", "")
        Logout()
    end
end)
