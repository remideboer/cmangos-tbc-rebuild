# Social and economy

## Purpose

Chat routing, friends/ignore, parties, guilds, mail, auction house, trade, who-list.

Actors: players; A-SYSTEM for mail/AH expiry.

## Invariants

- Party max **5**, raid **40**. Loot method lives on `groups`. The group is not SQL-created until the first invite is **accepted**.
- Guild names unique. Rank rights bitmasks gate invite/kick/MOTD.
- Trade: both must accept; `TRADE_DISTANCE` 11.11 yd; 6 traded slots + 1 nontraded.
- Mail: postage 30c + 30c/item; COD xor enclosed gold; 30-day expire; return to sender; items not in `character_inventory` while mailed.
- Who display cap **49**. No GUIDs on who.
- Almost all social/economy GUIDs are **raw uint64**. Exceptions: party-member-stats **packed** player GUID; mail take-item **uint32 guid-low**.

## Domain types and state

| Type | Role |
|------|------|
| Group | `groups` + `group_member`; in-memory invites until `Create` |
| Guild | `guild` / `guild_member` / `guild_rank`; invite pending on player |
| TradeData | pair of windows; accepted flags; money; 7 item slots |
| Mail | `mail` + `mail_items`; `checked` bitmask; deliver/expire unix times |
| AuctionEntry | `auction.houseid`, itemguid, bids, expire |
| FriendInfo | `character_social` flags + note |

## Algorithms

**Invite (party):** normalize name → online player → faction/ignore/instance/full/leader checks → `AddInvite` (new `Group` if none) → `SMSG_GROUP_INVITE` to target + `PARTY_COMMAND_RESULT` OK to inviter. Accept: `Create` if needed, `AddMember`, `SMSG_GROUP_LIST` to all.

**Party chat:** `CMSG_MESSAGECHAT` type `CHAT_MSG_PARTY`; broadcast to the normal group (original group if in a BG raid), same subgroup. Not range-limited.

**Trade:** initiate → `BEGIN_TRADE` to target → `CMSG_BEGIN_TRADE` → both `OPEN_WINDOW` → item/gold via `TRADE_STATUS_EXTENDED` → both `ACCEPT` → swap → `TRADE_COMPLETE`. Cancel anytime.

**Mail send:** mailbox interact → validate receiver/money/items → `MAIL_OK` → remove items from inventory → `SendMailTo` (delay 1h if items and different account). Take item: optional COD, store item, `SaveInventoryAndGoldToDB`.

**Who:** scan in-world visible same-faction (unless two-side who) players matching filters; write ≤ 49 rows.

**AH:** hello → houseId; sell deducts deposit; expire/outbid/won via mail on the 1-minute auction timer.

## Persistence

[social-economy-instance.md](../04-persistence/tables/social-economy-instance.md). Chat is not persisted. Friends: `character_social`. Mail loaded at login (`LoginQueryHolder`); dirty mail saved in `SaveToDB` if `m_mailsUpdated`. Group saved on create/member change, deleted on disband.

## 8606 mapping

| Area | Spec |
|------|------|
| Party / raid | [packets/group.md](../03-protocol/packets/group.md) |
| Party/guild chat | [packets/chat.md](../03-protocol/packets/chat.md) |
| Trade | [packets/trade.md](../03-protocol/packets/trade.md) |
| Who | [packets/who.md](../03-protocol/packets/who.md) |
| Friends | [packets/friends.md](../03-protocol/packets/friends.md), login list [session-misc.md](../03-protocol/packets/session-misc.md) |
| Mail | [packets/mail.md](../03-protocol/packets/mail.md) |
| Guild invite / roster / bank / charter | [packets/guild.md](../03-protocol/packets/guild.md) |
| AH hello/sell/bid/search | [packets/auction.md](../03-protocol/packets/auction.md) |
| Group loot rolls | [packets/loot.md](../03-protocol/packets/loot.md) |

Vendors: [inventory-gossip-quest.md](../03-protocol/packets/inventory-gossip-quest.md), [inventory.md](../03-protocol/packets/inventory.md).

## GM commands

`command` table + `Chat.cpp` security. Rebuild v1: a small set (`.gps`, `.die`, `.modify money`) or none; not required for player stories.

## Acceptance

US-021 plus slice 9: two accounts party invite, party chat, trade an item; send mail with item, collect on alt.

Slice 15: grouped need/greed on a green; guild bank deposit/withdraw one item; AH search finds a listed item. Guild create via charter (item 5863) or `CMSG_GUILD_CREATE`.

## Source

`src/game/{Groups,Guilds,Mails,AuctionHouse,Trade,Social,Chat}/`, `MiscHandler.cpp` (who/friends).
