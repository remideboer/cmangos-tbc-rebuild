-- An example of a conversation: Shav Cutiss, the barber in Stormwind and Orgrimmar (docs/features/lua-scripts.md).
-- His quest is in shav_cutiss.yaml; here he judges the answer. Active only with Scripts.Enable = 1.
local RIDDLE = 95100
local welcome

local function trim(self, player)
  self:emote(EMOTE.BOW)
  self:say("There. You look splendid, " .. player:name() .. ".")
end

local function advice(self, player)
  local text = "Keep it short, $N. In a fight, long hair is a handle."
  if player:level() < 20 then
    text = "You are young, $N. Let it grow until something with claws grabs it."
  end
  self:talk(player, text, {
    { "About something else...", function() welcome(self, player) end },
    { "I will remember that.", function() self:emote(EMOTE.WAVE) end },
  })
end

local function answer(self, player, right)
  if right then
    self:emote(EMOTE.CHEER)
    self:say("A comb! You have a head on those shoulders, " .. player:name() .. ".")
    self:complete_quest(player, RIDDLE)
  else
    self:talk(player, "No, no. That one bites. Try again when you have thought about it.")
  end
end

local function riddle(self, player)
  self:talk(player, "What has many teeth, and never bites?", {
    { "A murloc.", function() answer(self, player, false) end },
    { "A comb.", function() answer(self, player, true) end },
    { "A saw.", function() answer(self, player, false) end },
  })
end

function welcome(self, player)
  local options = {
    { "A trim, please.", function() trim(self, player) end },
    { "What would suit me?", function() advice(self, player) end },
    { "Not today.", function() end },
  }
  if player:quest_status(RIDDLE) == "active" then
    table.insert(options, 1, { "About your riddle...", function() riddle(self, player) end })
  end
  self:talk(player, "Welcome, $N! My knife is sharp and my hand is steady. Mostly.", options)
end

creature(190012, {
  on_gossip = function(self, player) welcome(self, player) end,

  on_quest_accept = function(self, player, quest)
    if quest == RIDDLE then riddle(self, player) end
  end,

  on_quest_reward = function(self, player, quest)
    if quest == RIDDLE then self:emote(EMOTE.BOW) end
  end,
})
