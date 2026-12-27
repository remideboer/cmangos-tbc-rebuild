-- The test NPC of docs/features/lua-scripts.md: a troll alone on an islet off the coast of Durotar.
-- He answers a wave, and in a fight he shouts and throws lightning. Active only with Scripts.Enable = 1.
local LIGHTNING_BOLT = 9532

creature(13157, {
  on_emote = function(self, player, emote)
    if emote == TEXT_EMOTE.WAVE and not self:in_combat() then
      self:emote(EMOTE.WAVE)
      self:say("Makasgar see you, " .. player:name() .. ". Come closer, mon.")
    end
  end,

  on_aggro = function(self, enemy)
    self:yell("You be sorry you came to my island!")
    self:every(4000, 7000, function()
      return self:cast(self:random_enemy(), LIGHTNING_BOLT)
    end)
    self:every(500, 500, function()
      if self:health_pct() < 40 and not self.data.warned then
        self.data.warned = true
        self:emote(EMOTE.ROAR)
        self:yell("Makasgar not done with you yet!")
      end
    end)
  end,

  on_kill = function(self, victim)
    self:yell("The sea take you, " .. victim:name() .. "!")
  end,

  on_evade = function(self)
    self.data.warned = false
  end,

  on_death = function(self, killer)
    self:say("The spirits... they laughing...")
  end,
})
