# PetFrame resize crash (ERROR #132)

Build **8606** access-violates when the window is resized while an offline-character companion is out. The lab fix is an AddOn, not a `wowme.exe` byte patch and not a FrameXML/MPQ edit. Recreate it with the same AddOn install that `build.bat` already runs.

## What the client does

The server sends a real pet bar (`SMSG_PET_SPELLS`) for the companion. Stock FrameXML then shows `PetFrame` and draws its portrait, again on every resize.

The crash is in that portrait (`0055DCC0`), not in the happiness of a hunter pet as this page said before. The server updated only the lower half of `UNIT_FIELD_SUMMON`, so the client had a pet GUID with an upper half of 0, which is the GUID of a player. It asked for the name, got "Unknown" with race 0, and read `ChrRaces.dbc` row 0 at `+0x30`. All 24 crash logs show that half GUID and race 0 on the stack.

**Repaired in the server** (`TP-SL34-635`, `TP-SL34-636`): the whole GUID goes out, and a GUID that is nobody gets no name. The AddOn part below only keeps the frame out of sight.

Observed crash (Dobaka, Durotar, 2026-12-18 22:34):

```text
ERROR #132 (0x85100084) Fatal Exception
Exception: 0xC0000005 (ACCESS_VIOLATION) at 0023:0055DD41
The instruction at "0x0055DD41" referenced memory at "0x00000030".
```

`EAX` was 0. The bytes at `EIP` are `8B 40 30` (`mov eax, [eax+0x30]`). The stack text at the fault is `DBG:PetFrame`. AddOns loaded: CompanionPartyBar, HeroPowerBars, SellJunk. The server process stayed up.

## Fix

[`addons/CompanionPartyBar/CompanionPartyBar.lua`](addons/CompanionPartyBar/CompanionPartyBar.lua) `keepStockPetFrameAway`, for as long as a companion is out and there is no own pet:

- It follows the stock `PetFrame_Update` with `hooksecurefunc` and hides `PetFrame` again. The half-second `OnUpdate` does the same.
- In combat an AddOn may not hide the frame (D-119). Then it only becomes invisible, and it is hidden on `PLAYER_REGEN_ENABLED`.
- The AddOn never replaces `PetFrame_Update`. `PetFrame_OnEvent` reads it, and what the client does after reading a function of an
  AddOn counts as the AddOn's: the taint log names this as the reason why the client refused the first click on a portrait (D-121).

So the stock function also runs for a companion, and can draw its portrait before the frame is hidden. That is safe only because the
server sends the whole GUID; `TC-6.297` draws that portrait many times. A change of the window size itself is to be tested by hand.

Without a companion, and for the own pet beside one, the stock frame does all by itself, in combat too.

## Recreate on a fresh 8606 client

1. Lab binary is [`wowme.exe`](unsigned-client-8606.md). Leave stock `Wow.exe` untouched.
2. From `tbc-server`:

```bat
content\install-addons.bat
```

`build.bat` calls that script when lab `Data` exists. Opt out with `CONTENT_INSTALL_ADDONS=0` (the resize crash comes back if CompanionPartyBar is not installed).

3. On the character AddOns list, enable **CompanionPartyBar**.
4. `/reload`. A world restart is not required for this UI fix.
5. Summon a companion and resize the window. The client stays up.

## Rollback

Disable **CompanionPartyBar** or delete `Interface\AddOns\CompanionPartyBar`. No FrameXML, MPQ, or `wowme.exe` restore.
