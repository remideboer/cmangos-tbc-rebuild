# Neutral mode

## Purpose

`CrossFactionNeutral` (custom, on by default, launcher setting) makes the two player teams neutral. This page holds what
players of both teams can do together. Requirement by Rémi, 2026-12-27 (backlog W-13).

## Rules

| Rule | CMaNGOS | On | Off |
|---|---|---|---|
| Say, yell, party chat | `AllowTwoSide.Interaction.Chat` | sent in `LANG_UNIVERSAL` | language of the sender |
| Whisper | same | universal | universal, as before |
| Group invitation | `AllowTwoSide.Interaction.Group` | accepted | `ERR_PLAYER_WRONG_FACTION` |
| Invitation to a chat channel | `AllowTwoSide.Interaction.Channel` | accepted | `INVITE_WRONG_FACTION` |
| Reaction inside one group | friendly (`Unit::GetReactionTo`) | friendly, with companions and pets | hostile |

- The client garbles a language that its player does not know. It does not garble the universal language, so it needs no change.
- Add-on messages (`LANG_ADDON`) keep their language. An aura that forces a language still wins, as in CMaNGOS.
- Members of one group are friends, so that a heal or a buff for the group reaches the other team too.

## Not part of this

Trade, guilds, arena teams and `/who` still keep the teams apart. The server does not relay messages in channels, guilds
and raids at all, for either team (backlog S-18).

## Tests

`TP-SL34-836` to `839`; client tests 6.397 to 6.399 (`Commoner` on tester21, `Orcspeaker` on tester22).
