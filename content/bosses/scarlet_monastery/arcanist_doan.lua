-- Arcanist Doan of the library (spec/05-domain/scripts/scarlet-monastery.md).
local SILENCE, ARCANE_EXPLOSION, POLYMORPH = 8988, 9433, 13323
local ARCANE_BUBBLE, DETONATION = 9438, 9435

creature("boss_arcanist_doan", {
  on_aggro = function(self)
    local detonating = false

    -- From his bubble he does nothing but the Detonation.
    local function shut_in()
      return detonating or self:has_aura(ARCANE_BUBBLE)
    end

    local function polymorph()
      if shut_in() or not self:cast(self:random_enemy{ except_top = true }, POLYMORPH) then return false end
      self:after(20000, polymorph)
    end

    local function silence()
      if shut_in() or not self:cast(self, SILENCE) then return false end
      self:after(math.random(15000, 22000), silence)
    end

    local function explosion()
      if shut_in() or not self:cast(self, ARCANE_EXPLOSION) then return false end
      self:after(math.random(2500, 8500), explosion)
    end

    local function detonate()
      if not self:cast(self, DETONATION) then return false end
      self:yell("Burn in righteous fire!", 5843)
      detonating = false
    end

    self:yell("You will not defile these mysteries!", 5842)
    self:when_below(50, function()
      if not self:cast(self, ARCANE_BUBBLE) then return false end
      detonating = true
      self:after(1000, detonate)
    end)
    self:after(math.random(1000, 3000), explosion)
    self:after(7500, silence)
    self:after(15000, polymorph)
  end,
})
