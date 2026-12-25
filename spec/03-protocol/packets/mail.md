# Mail packets

Mailbox NPC (or GO). GUIDs are **raw uint64** except `CMSG_MAIL_TAKE_ITEM` / `SMSG_SEND_MAIL_RESULT` item id, which is **uint32 guid-low**.

`MAX_MAIL_ITEMS = 12`. Inbox UI cap **50**. Postage **30 copper** for a letter, or **30 per attached item**. COD and attached money cannot both be set. Cross-faction blocked unless `AllowTwoSide.Interaction.Mail`. Recipient mailbox cap 100.

Items leave `character_inventory` and sit in `mail_items` + `item_instance`. Item mail to a character of another account uses `MailDeliveryDelay` (default **1 hour**); all other mail delivers immediately. Taking the first item of a COD mail pays the sender by mail (`checked` = `0x08`).

All integers little-endian. Strings UTF-8 null-terminated.

## Send

### `CMSG_SEND_MAIL` (`0x238`)

| Field | Type |
|-------|------|
| mailbox | uint64 | **raw** |
| receiver | string | |
| subject | string | |
| body | string | |
| stationery | uint32 | client; often default 41 |
| unk0 | uint32 | `0` |
| itemCount | uint8 | ≤ 12 |
| items | itemCount × (uint8 slot skipped, uint64 item guid **raw**) | |
| money | uint32 | copper enclosed |
| COD | uint32 | copper due on take |
| unk64 | uint64 | `0` |
| unk8 | uint8 | `0` |

Must be in range of the mailbox (`CheckMailBox`). Bound / conjured / duration items rejected.

### `SMSG_SEND_MAIL_RESULT` (`0x239`)

`Player::SendMailResult`.

| Field | Type |
|-------|------|
| mailId | uint32 | 0 on send-attempt failures |
| action | uint32 | `MailResponseType` |
| error | uint32 | `MailResponseResult` |
| extra | | if `MAIL_ERR_EQUIP_ERROR`: uint32 InventoryResult. Elif action `MAIL_ITEM_TAKEN`: uint32 itemGuidLow, uint32 count |

| action | Name |
|--------|------|
| 0 | `MAIL_SEND` |
| 1 | `MAIL_MONEY_TAKEN` |
| 2 | `MAIL_ITEM_TAKEN` |
| 3 | `MAIL_RETURNED_TO_SENDER` |
| 4 | `MAIL_DELETED` |
| 5 | `MAIL_MADE_PERMANENT` |

| error | Name |
|-------|------|
| 0 | `MAIL_OK` |
| 1 | `MAIL_ERR_EQUIP_ERROR` |
| 2 | `MAIL_ERR_CANNOT_SEND_TO_SELF` |
| 3 | `MAIL_ERR_NOT_ENOUGH_MONEY` |
| 4 | `MAIL_ERR_RECIPIENT_NOT_FOUND` |
| 5 | `MAIL_ERR_NOT_YOUR_TEAM` |
| 6 | `MAIL_ERR_INTERNAL_ERROR` |
| 15 | `MAIL_ERR_RECIPIENT_CAP_REACHED` |
| 16 | `MAIL_ERR_CANT_SEND_WRAPPED_COD` |
| 18 | `MAIL_ERR_TOO_MANY_ATTACHMENTS` |
| 19 | `MAIL_ERR_MAIL_ATTACHMENT_INVALID` |

## List

### `CMSG_GET_MAIL_LIST` (`0x23A`)

| Field | Type |
|-------|------|
| mailbox | uint64 | **raw** |

### `SMSG_MAIL_LIST_RESULT` (`0x23B`)

| Field | Type |
|-------|------|
| count | uint8 | mails written (≤ 50) |
| mails | count × row | |

Per mail:

| Field | Type |
|-------|------|
| size | uint16 | bytes of this row after the size field (CMaNGOS precomputes) |
| id | uint32 | |
| type | uint8 | `MAIL_NORMAL=0`, `AUCTION=2`, `CREATURE=3`, `GAMEOBJECT=4`, `ITEM=5` |
| sender | | type 0: player guid **raw**. Types 2–4: uint32 sender id. Type 5: uint32 `0` |
| COD | uint32 | |
| itemTextId | uint32 | |
| package | uint32 | `0` |
| stationery | uint32 | |
| money | uint32 | |
| checked | uint32 | `MailCheckMask` |
| daysLeft | float | `(expire - now) / DAY` |
| mailTemplateId | uint32 | |
| subject | string | |
| itemCount | uint8 | |
| items | itemCount × attached item | |

Per attached item:

| Field | Type |
|-------|------|
| index | uint8 | |
| guidLow | uint32 | **not** full guid |
| entry | uint32 | |
| enchant | 6 × (charges uint32, duration uint32, id uint32) | `MAX_INSPECTED_ENCHANTMENT_SLOT` |
| randomProp | uint32 | |
| suffix | uint32 | |
| stack | uint8 | |
| charges | uint32 | |
| maxDur | uint32 | |
| dur | uint32 | |

`checked` bits: read `0x01`, returned `0x02`, copied `0x04`, COD payment `0x08`, has body `0x10`.

Deleted or not-yet-delivered mails are omitted.

## Take / return / delete

### `CMSG_MAIL_TAKE_MONEY` (`0x245`)

| Field | Type |
|-------|------|
| mailbox | uint64 | **raw** |
| mailId | uint32 | |

Success: `MAIL_MONEY_TAKEN` + `MAIL_OK`, then gold UPDATE (anti-cheat save).

### `CMSG_MAIL_TAKE_ITEM` (`0x246`)

| Field | Type |
|-------|------|
| mailbox | uint64 | **raw** |
| mailId | uint32 | |
| itemGuidLow | uint32 | **uint32 low**, not 64 |

COD is charged here and mailed back to the sender. Bag-full: `MAIL_ERR_EQUIP_ERROR` + InventoryResult. Success extras: itemGuidLow + count.

### `CMSG_MAIL_MARK_AS_READ` (`0x247`)

| Field | Type |
|-------|------|
| mailbox | uint64 | |
| mailId | uint32 | |

Sets `MAIL_CHECK_MASK_READ`. No SMSG.

### `CMSG_MAIL_RETURN_TO_SENDER` (`0x248`)

| Field | Type |
|-------|------|
| mailbox | uint64 | |
| mailId | uint32 | |
| sender | uint64 | skipped (unused) |

### `CMSG_MAIL_DELETE` (`0x249`)

| Field | Type |
|-------|------|
| mailbox | uint64 | |
| mailId | uint32 | |
| mailTemplateId | uint32 | skipped |

COD mails cannot be deleted (`MAIL_ERR_INTERNAL_ERROR`).

`CMSG_MAIL_CREATE_TEXT_ITEM` (`0x24A`): mailbox + mailId + skipped template — copy body to an item; catalog.

`SMSG_RECEIVED_MAIL` (`0x24B`): uint32 `0` when a mail becomes deliverable while online.

## Source

- `mangos-tbc/src/game/Mails/MailHandler.cpp`
- `mangos-tbc/src/game/Mails/Mail.h`
- `mangos-tbc/src/game/Entities/Player.cpp` (`SendMailResult`)
