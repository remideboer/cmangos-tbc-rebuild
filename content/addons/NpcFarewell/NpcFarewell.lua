-- An NPC on its way stands still while a player talks to it. The 2.4.3 client does not tell the server that a
-- window of an NPC closed, so this add-on does. Without it the NPC waits until the player walks away.

local PREFIX = "NpcFarewell"
-- One window often follows another (gossip, then the shop), so look a moment later.
local DELAY = 0.5

local WINDOWS = {
    "GossipFrame", "QuestFrame", "MerchantFrame", "ClassTrainerFrame", "TaxiFrame", "BankFrame", "AuctionFrame",
    "PetStableFrame", "TabardFrame", "GuildRegistrarFrame", "PetitionFrame", "ArenaRegistrarFrame", "BattlefieldFrame",
}
-- Questions that an NPC asks after its window has closed.
local QUESTIONS = { "CONFIRM_BINDER", "CONFIRM_TALENT_WIPE", "CONFIRM_PET_UNLEARN" }

local CLOSED = {
    "GOSSIP_CLOSED", "QUEST_FINISHED", "MERCHANT_CLOSED", "TRAINER_CLOSED", "TAXIMAP_CLOSED", "BANKFRAME_CLOSED",
    "AUCTION_HOUSE_CLOSED", "PET_STABLE_CLOSED", "CLOSE_TABARD_FRAME", "GUILD_REGISTRAR_CLOSED", "PETITION_CLOSED",
    "BATTLEFIELDS_CLOSED",
}

local function talking()
    for _, name in ipairs(WINDOWS) do
        local window = getglobal(name)
        if window and window:IsShown() then
            return true
        end
    end
    for _, question in ipairs(QUESTIONS) do
        if StaticPopup_Visible(question) then
            return true
        end
    end
    return false
end

local wait = 0
local ticker = CreateFrame("Frame")
ticker:Hide()
ticker:SetScript("OnUpdate", function(self, elapsed)
    wait = wait - elapsed
    if wait > 0 then
        return
    end
    if talking() then
        -- The next window has an event of its own; a question has none.
        wait = DELAY
        return
    end
    self:Hide()
    SendAddonMessage(PREFIX, "Closed", "WHISPER", UnitName("player"))
end)

local events = CreateFrame("Frame")
for _, event in ipairs(CLOSED) do
    events:RegisterEvent(event)
end
events:SetScript("OnEvent", function()
    wait = DELAY
    ticker:Show()
end)
