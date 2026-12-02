# Auction house packets

Auctioneer NPC. GUIDs **raw uint64**. AH-bot internals are out of v1.

Houses come from `AuctionHouse.dbc` via the NPC’s faction (`GetAuctionHouseEntry`). Client times are **minutes**; CMaNGOS multiplies by 60 and accepts only 12h / 24h / 48h (`MIN_AUCTION_TIME = 12 hours`).

## Hello

### `MSG_AUCTION_HELLO` (`0x255`)

C2S:

| Field | Type |
|-------|------|
| auctioneer | uint64 | **raw** NPC |

S2C (`SendAuctionHello`):

| Field | Type |
|-------|------|
| auctioneer | uint64 | **raw** |
| houseId | uint32 | `AuctionHouse.dbc` house |

Must be able to interact (`UNIT_NPC_FLAG_AUCTIONEER`).

## Sell / bid / cancel

### `CMSG_AUCTION_SELL_ITEM` (`0x256`)

| Field | Type |
|-------|------|
| auctioneer | uint64 | **raw** |
| item | uint64 | **raw** |
| bid | uint32 | start bid copper |
| buyout | uint32 | 0 = no buyout |
| etime | uint32 | **minutes** (720 / 1440 / 2880) |

Item must be tradable, not conjured/duration. Deposit deducted. Result `AUCTION_STARTED`. Item leaves inventory; stays in `item_instance` with `auction.itemguid`.

### `CMSG_AUCTION_PLACE_BID` (`0x25A`)

| Field | Type |
|-------|------|
| auctioneer | uint64 | |
| auctionId | uint32 | |
| price | uint32 | |

Cannot bid on own (or same-account) auction (`AUCTION_ERR_BID_OWN`). Outbid previous bidder by mail.

### `CMSG_AUCTION_REMOVE_ITEM` (`0x257`)

| Field | Type |
|-------|------|
| auctioneer | uint64 | |
| auctionId | uint32 | |

Owner cancel. Item mailed back. Result `AUCTION_REMOVED`.

### `SMSG_AUCTION_COMMAND_RESULT` (`0x25B`)

| Field | Type |
|-------|------|
| auctionId | uint32 | 0 if the auction object was null |
| action | uint32 | `STARTED=0`, `REMOVED=1`, `BID_PLACED=2` |
| error | uint32 | `AuctionError` |
| extra | | see below |

| error | Extra |
|-------|--------|
| `AUCTION_OK` (0) and action `BID_PLACED` | uint32 outbid increment |
| `AUCTION_ERR_INVENTORY` (1) | uint32 InventoryResult |
| `AUCTION_ERR_HIGHER_BID` (5) | bidder guid **raw**, uint32 bid, uint32 outbid |

Other errors: `DATABASE=2`, `NOT_ENOUGH_MONEY=3`, `ITEM_NOT_FOUND=4`, `BID_INCREMENT=7`, `BID_OWN=10`.

## List result row (`BuildAuctionInfo`)

Repeated in owner/bidder/search list packets.

| Field | Type |
|-------|------|
| auctionId | uint32 | |
| itemEntry | uint32 | |
| enchant | 6 × (id, duration, charges) uint32 | |
| randomProp | uint32 | |
| suffix | uint32 | |
| count | uint32 | |
| charges | uint32 | |
| flags | uint32 | CMaNGOS writes `0` |
| owner | uint64 | **raw** |
| startBid | uint32 | |
| minOutbid | uint32 | 0 if no current bid |
| buyout | uint32 | |
| timeLeftMs | uint32 | |
| bidder | uint64 | **raw** (0 if none) |
| currentBid | uint32 | |

### List wrappers

`SMSG_AUCTION_LIST_RESULT` (`0x25C`), `SMSG_AUCTION_OWNER_LIST_RESULT` (`0x25D`), `SMSG_AUCTION_BIDDER_LIST_RESULT` (`0x265`):

| Field | Type |
|-------|------|
| count | uint32 | rows in this packet |
| rows | count × `BuildAuctionInfo` | |
| totalcount | uint32 | |
| delay | uint32 | **300** (ms; client throttle) |

`CMSG_AUCTION_LIST_OWNER_ITEMS` (`0x259`): auctioneer **raw**, uint32 listfrom.

`CMSG_AUCTION_LIST_BIDDER_ITEMS` (`0x264`): auctioneer, listfrom, uint32 outbidCount, then `outbidCount` × uint32 auctionId.

### `CMSG_AUCTION_LIST_ITEMS` (`0x258`) — search

| Field | Type |
|-------|------|
| auctioneer | uint64 | |
| listfrom | uint32 | page start (50 per page) |
| name | string | |
| levelMin | uint8 | |
| levelMax | uint8 | |
| slot | uint32 | inventory type filter |
| category | uint32 | |
| subcategory | uint32 | |
| quality | uint32 | |
| usable | uint8 | |
| isFull | uint8 | |
| sortCount | uint8 | **< 12** (`MAX_AUCTION_SORT`) |
| sorts | sortCount × (uint8 column, uint8 reversed) | |

Search: sort the house map with `AuctionSorter`, then `BuildListAuctionItems`. Skip missing items. If `isFull`: emit every row. Else filter: class/subclass `0xFFFFFFFF` = any; inventory type (chest also matches robe); quality is **minimum**; required level in `[levelmin, levelmax]` if those are nonzero; `usable` requires `CanUseItem` OK and recipe not already known. Name: locale string, case-insensitive substring (`Utf8FitTo`). Page: emit at most **50** (`MAX_AUCTION_ITEMS_CLIENT_UI_PAGE`) after skipping `listfrom` matches; `totalcount` is all matches. AH-bot filler rows are out of v1.

## Notifications (mail also fires)

`SMSG_AUCTION_BIDDER_NOTIFICATION` (`0x25E`): houseId, auctionId, bidder **raw**, bid (0 = won), outbid, itemEntry, randomProp.

`SMSG_AUCTION_OWNER_NOTIFICATION` (`0x25F`): auctionId, bid (0 = expired), outbid, bidder **raw**, entry, randomProp.

Expired auctions return via the 1-minute world auction timer → mail ([world-loop.md](../../05-domain/world-loop.md)).

## Source

- `mangos-tbc/src/game/AuctionHouse/AuctionHouseHandler.cpp`
- `mangos-tbc/src/game/AuctionHouse/AuctionHouseMgr.cpp` (`BuildAuctionInfo`, `BuildListAuctionItems`)
- `mangos-tbc/src/game/AuctionHouse/AuctionHouseMgr.h`
