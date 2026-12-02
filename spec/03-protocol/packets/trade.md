# Trade packets

Player-to-player trade window. GUIDs are **raw uint64**. Distance `TRADE_DISTANCE = 11.11` yards (`ObjectDefines.h`). Both players must accept. Either may cancel.

Slots: 6 traded (`TRADE_SLOT_TRADED_COUNT`) + 1 nontraded (`TRADE_SLOT_NONTRADED = 6`). `TRADE_SLOT_COUNT = 7`.

All integers little-endian.

```mermaid
flowchart LR
  init[CMSG_INITIATE_TRADE]
  begin[SMSG_TRADE_STATUS BEGIN_TRADE]
  ack[CMSG_BEGIN_TRADE]
  window[SMSG_TRADE_STATUS OPEN_WINDOW]
  ext[SMSG_TRADE_STATUS_EXTENDED]
  accept[CMSG_ACCEPT_TRADE both]
  done[TRADE_COMPLETE]
  init --> begin --> ack --> window
  window --> ext
  ext --> accept --> done
```

## Start

### `CMSG_INITIATE_TRADE` (`0x116`)

| Field | Type |
|-------|------|
| target | uint64 | **raw** other player |

Initiator must not already be trading. Failures (dead, stunned, logout, taxi, no target, busy, wrong faction, too far, …) send `SMSG_TRADE_STATUS` to the initiator only. On success: create both `TradeData` objects; send `TRADE_STATUS_BEGIN_TRADE` **to the target** with the initiator’s guid.

### `CMSG_BEGIN_TRADE` (`0x117`)

Empty. Target accepts the popup. Both sessions get `TRADE_STATUS_OPEN_WINDOW` (tradeId `0`).

### `CMSG_BUSY_TRADE` (`0x118`) / `CMSG_IGNORE_TRADE` (`0x119`)

Empty. Cancel with `TRADE_STATUS_BUSY` / `TRADE_STATUS_IGNORE_YOU`.

## Window

### `SMSG_TRADE_STATUS` (`0x120`)

Always starts with `uint32` status (`TradeStatus` in `SharedDefines.h`). Extra fields depend on status:

| status | Name | Extra |
|--------|------|--------|
| 0 | `BUSY` | — |
| 1 | `BEGIN_TRADE` | trader guid **raw** |
| 2 | `OPEN_WINDOW` | uint32 tradeId (CMaNGOS writes `0`) |
| 3 | `TRADE_CANCELED` | — |
| 4 | `TRADE_ACCEPT` | — (partner accepted; waiting on you) |
| 6 | `NO_TARGET` | — |
| 8 | `TRADE_COMPLETE` | — |
| 10 | `TARGET_TO_FAR` | — |
| 11 | `WRONG_FACTION` | — |
| 12 | `CLOSE_WINDOW` | uint32 `InventoryResult`, uint8 isTargetError, uint32 itemLimitCategory |
| 14 | `IGNORE_YOU` | — |
| 15–20 | you/target stunned, dead, logout | — |
| 22 | `WRONG_REALM` | uint8 slot |

### `SMSG_TRADE_STATUS_EXTENDED` (`0x121`)

Full window snapshot. Sent after item/gold/spell changes (`SendUpdateTrade`). `traderView = 1` is the **partner’s** side as shown in their half of the UI.

| Field | Type |
|-------|------|
| traderView | uint8 | `1` partner, `0` self |
| tradeId | uint32 | `0` |
| slotCount | uint32 | `7` |
| slotCount2 | uint32 | `7` |
| money | uint32 | copper offered on that side |
| spell | uint32 | spell applied to the nontraded slot item |
| slots | 7 × (see below) | |

Per slot:

| Field | Type |
|-------|------|
| slot | uint8 | 0–6 |
| item | | if empty: **18 × uint32 `0`**. If present: |

Filled slot:

| Field | Type |
|-------|------|
| itemId | uint32 |
| displayId | uint32 |
| count | uint32 |
| wrapped | uint32 | `1` if `ITEM_DYNFLAG_WRAPPED` |
| giftCreator | uint64 | **raw** |
| permEnchant | uint32 | |
| socketEnchant | uint32 × 3 | |
| creator | uint64 | **raw** |
| charges | uint32 | |
| suffixFactor | uint32 | |
| randomProp | uint32 | |
| lockId | uint32 | |
| maxDurability | uint32 | |
| durability | uint32 | |

### `CMSG_SET_TRADE_ITEM` (`0x11D`)

| Field | Type |
|-------|------|
| tradeSlot | uint8 | 0–6 |
| bag | uint8 | |
| slot | uint8 | inventory slot |

Invalid slot / not tradable / same item already in the window → `TRADE_CANCELED`.

### `CMSG_CLEAR_TRADE_ITEM` (`0x11E`)

| Field | Type |
|-------|------|
| tradeSlot | uint8 |

### `CMSG_SET_TRADE_GOLD` (`0x11F`)

| Field | Type |
|-------|------|
| copper | uint32 | checked at accept, not on set |

## Accept / cancel

### `CMSG_ACCEPT_TRADE` (`0x11A`)

| Field | Type |
|-------|------|
| unk | uint32 | skipped |

Sets this side accepted. If partner not yet accepted: they get `TRADE_ACCEPT`. If both accepted: distance/money/CanBeTraded checks, then swap items+gold, `TRADE_COMPLETE` to both.

### `CMSG_UNACCEPT_TRADE` (`0x11B`)

Empty. Clears this side’s accept.

### `CMSG_CANCEL_TRADE` (`0x11C`)

Empty. Also sent after logout complete (`STATUS_LOGGEDIN_OR_RECENTLY_LOGGEDOUT`).

## Source

- `mangos-tbc/src/game/Trade/TradeHandler.cpp`
- `mangos-tbc/src/game/Globals/SharedDefines.h` (`TradeStatus`)
- `mangos-tbc/src/game/Entities/Player.h` (`TradeSlots`)
