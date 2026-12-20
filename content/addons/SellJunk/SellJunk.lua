-- Vendor window: sell every gray (poor) item in the bags.
-- Uses the stock merchant sell path (UseContainerItem while MerchantFrame is open).
-- 2.4.3 GetItemInfo does not return a sell price (that return arrived in 3.2), so gray
-- is taken from the bag slot quality and the item-link color. The server prices the sale.

local ADDON = "SellJunk"
local POOR_COLOR = "9d9d9d"

local queue = {}
local queued = 0
local nextIndex = 1
local sold = 0
local startMoney = 0
local wait = 0

local ticker = CreateFrame("Frame", ADDON .. "Ticker")
ticker:Hide()

local function clearQueue()
    for i = 1, queued do
        queue[i] = nil
    end
    queued = 0
    nextIndex = 1
    sold = 0
    startMoney = 0
    wait = 0
end

local function coinText(copper)
    if GetCoinTextureString then
        return GetCoinTextureString(copper)
    end
    return tostring(copper) .. "c"
end

local function report()
    if sold <= 0 then
        return
    end
    local gained = 0
    if GetMoney then
        gained = GetMoney() - startMoney
        if gained < 0 then
            gained = 0
        end
    end
    DEFAULT_CHAT_FRAME:AddMessage(ADDON .. ": sold " .. sold .. " gray items for " .. coinText(gained) .. ".")
end

local function isJunk(link, bag, slot)
    local _, _, locked = GetContainerItemInfo(bag, slot)
    if locked then
        return false
    end
    -- Bag links carry the color the player sees. Poor is |cff9d9d9d.
    if type(link) == "string" and string.find(link, "cff" .. POOR_COLOR, 1, true) then
        return true
    end
    if link then
        local _, _, rarity = GetItemInfo(link)
        if rarity == 0 then
            return true
        end
    end
    return false
end

local function enqueueJunk()
    clearQueue()
    local bags = NUM_BAG_SLOTS or 4
    for bag = 0, bags do
        local slots = GetContainerNumSlots(bag)
        if slots and slots > 0 then
            for slot = 1, slots do
                local link = GetContainerItemLink(bag, slot)
                if link and isJunk(link, bag, slot) then
                    queued = queued + 1
                    queue[queued] = { bag = bag, slot = slot }
                end
            end
        end
    end
end

ticker:SetScript("OnUpdate", function(a, b)
    -- 2.4 passes elapsed only; later clients pass self, elapsed.
    local elapsed = type(a) == "number" and a or b
    if not MerchantFrame or not MerchantFrame:IsShown() then
        ticker:Hide()
        report()
        clearQueue()
        return
    end
    wait = wait + (elapsed or 0)
    if wait < 0.05 then
        return
    end
    wait = 0
    local item = queue[nextIndex]
    if not item then
        ticker:Hide()
        report()
        clearQueue()
        return
    end
    nextIndex = nextIndex + 1
    sold = sold + 1
    UseContainerItem(item.bag, item.slot)
end)

local function sellJunk()
    if not MerchantFrame or not MerchantFrame:IsShown() then
        return
    end
    if ticker:IsShown() then
        return
    end
    enqueueJunk()
    if queued == 0 then
        DEFAULT_CHAT_FRAME:AddMessage(ADDON .. ": no gray items to sell.")
        return
    end
    startMoney = GetMoney and GetMoney() or 0
    ticker:Show()
end

local button = CreateFrame("Button", "SellJunkButton", MerchantFrame, "UIPanelButtonTemplate")
button:SetWidth(90)
button:SetHeight(22)
button:SetText("Sell Junk")
button:SetFrameLevel((MerchantFrame:GetFrameLevel() or 0) + 5)
button:ClearAllPoints()
-- Bottom-right, inside the frame, just above the coin line. The repair icons sit on the left.
if MerchantMoneyFrame then
    button:SetPoint("BOTTOMRIGHT", MerchantMoneyFrame, "TOPRIGHT", 0, 4)
else
    button:SetPoint("BOTTOMRIGHT", MerchantFrame, "BOTTOMRIGHT", -16, 36)
end
button:SetScript("OnClick", sellJunk)
button:SetScript("OnEnter", function()
    GameTooltip:SetOwner(button, "ANCHOR_RIGHT")
    GameTooltip:SetText("Sell all gray items")
    GameTooltip:Show()
end)
button:SetScript("OnLeave", function()
    GameTooltip:Hide()
end)
