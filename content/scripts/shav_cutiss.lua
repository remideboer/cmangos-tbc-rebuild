-- An example of a conversation: Shav Cutiss, the barber in Stormwind and Orgrimmar (docs/features/lua-scripts.md).
-- Active only with Scripts.Enable = 1.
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

function welcome(self, player)
  self:talk(player, "Welcome, $N! My knife is sharp and my hand is steady. Mostly.", {
    { "A trim, please.", function() trim(self, player) end },
    { "What would suit me?", function() advice(self, player) end },
    { "Not today.", function() end },
  })
end

creature(190012, {
  on_gossip = function(self, player) welcome(self, player) end,
})
