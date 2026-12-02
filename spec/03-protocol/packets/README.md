# Packet layout index

Byte-level layouts for the **critical path**. All other opcodes: catalog in [opcodes.yaml](../opcodes.yaml) and CMaNGOS handler.

| File | Coverage |
|------|----------|
| [auth.md](auth.md) | realmd TCP (SRP6, realm list) |
| [addons.md](addons.md) | `CMSG_AUTH_SESSION` zlib addon list, `SMSG_ADDON_INFO` |
| [character.md](character.md) | enum/create/delete/login |
| [login-burst.md](login-burst.md) | ordered enter-world packets + payloads |
| [create-self.md](create-self.md) | `playercreateinfo` + DBC + stats SQL → update fields |
| [update-object.md](update-object.md) | create / values / out-of-range blocks |
| [session-misc.md](session-misc.md) | active mover, zone, account data, cinematic acks, friends list |
| [movement.md](movement.md) | `MovementFlags`, `MovementInfo`, `MSG_MOVE_*`, force ACKs, transports |
| [chat.md](chat.md) | say/yell/whisper, channels, emotes, voice stubs |
| [queries.md](queries.md) | name/creature/GO/item query, time sync |
| [logout.md](logout.md) | logout request/response/complete/cancel; `LogoutPlayer` camp/save (no extra opcodes) |
| [spell.md](spell.md) | `CMSG_CAST_SPELL`, SpellCastTargets, START/GO, leftover GO use / talent wipe |
| [combat-log.md](combat-log.md) | swing, `ATTACKERSTATEUPDATE`, spell damage/periodic/miss |
| [gossip.md](gossip.md) | gossip menu, NPC text |
| [quest.md](quest.md) | quest giver, query, kill credit, quest log fields |
| [loot.md](loot.md) | loot window, take item/gold, release, group rolls |
| [inventory-gossip-quest.md](inventory-gossip-quest.md) | index + vendor list / equip error / item push |
| [inventory.md](inventory.md) | swap, split, destroy, buy/sell/buyback, bank, sockets, repair |
| [trainer.md](trainer.md) | trainer list / buy |
| [taxi.md](taxi.md) | flight path menu / activate |
| [talents.md](talents.md) | `CMSG_LEARN_TALENT` |
| [weather.md](weather.md) | `SMSG_WEATHER` |
| [group.md](group.md) | invite, `SMSG_GROUP_LIST`, raid convert, ping, roll, raid info |
| [trade.md](trade.md) | trade handshake, `TRADE_STATUS_EXTENDED` |
| [who.md](who.md) | `CMSG_WHO` / `SMSG_WHO` |
| [friends.md](friends.md) | add/del friend/ignore, `SMSG_FRIEND_STATUS` |
| [mail.md](mail.md) | send, list, take money/item (guid-low) |
| [guild.md](guild.md) | invite, roster, bank tabs/logs, charter, query/ranks/MOTD |
| [auction.md](auction.md) | hello, sell, bid, search `BuildListAuctionItems` |
| [instance.md](instance.md) | areatrigger, far teleport, abort, bind/reset, C2S difficulty |
| [battleground.md](battleground.md) | WSG queue/join/flags, arena join + team CRUD, PvP log |
| [lfg.md](lfg.md) | TBC LFG/LFM list (not LFD) |
| [death.md](death.md) | repop, ghost, corpse query/reclaim, spirit healer, self-res |
| [inspect-duel.md](inspect-duel.md) | inspect talent/honor/arena, duel, titles, PvP toggle |
| [misc-player.md](misc-player.md) | tickets, RAF, page/item text, binder, rename, factions |
| [pet.md](pet.md) | pet action bar, stable, totem destroy |

Handshake and framing: [session-handshake.md](../session-handshake.md), [world-framing-and-crypt.md](../world-framing-and-crypt.md). Update-field offsets: [update-fields.yaml](../update-fields.yaml). Enums: [enums.md](../enums.md). DBC list: [dbc-files.md](../dbc-files.md).
