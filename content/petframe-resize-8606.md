# PetFrame resize crash (ERROR #132)

Build **8606** access-violates when the window is resized while an offline-character companion is out. The lab fix is an AddOn, not a `wowme.exe` byte patch and not a FrameXML/MPQ edit. Recreate it with the same AddOn install that `build.bat` already runs.

## What the client does

The server sends a real pet bar (`SMSG_PET_SPELLS`) for the companion. Stock FrameXML then shows `PetFrame` and draws its portrait, again on every resize.

The crash is in that portrait (`0055DCC0`), not in the happiness of a hunter pet as this page said before. The server updated only the lower half of `UNIT_FIELD_SUMMON`, so the client had a pet GUID with an upper half of 0, which is the GUID of a player. It asked for the name, got "Unknown" with race 0, and read `ChrRaces.dbc` row 0 at `+0x30`. All 24 crash logs show that half GUID and race 0 on the stack.

**Repaired in the server** (`TP-SL34-635`, `TP-SL34-636`): the whole GUID goes out, and a GUID that is nobody gets no name. The AddOn part below stays until a client test without it passes (`TC-6.297`).

Observed crash (Dobaka, Durotar, 2026-12-18 22:34):

```text
ERROR #132 (0x85100084) Fatal Exception
Exception: 0xC0000005 (ACCESS_VIOLATION) at 0023:0055DD41
The instruction at "0x0055DD41" referenced memory at "0x00000030".
```

`EAX` was 0. The bytes at `EIP` are `8B 40 30` (`mov eax, [eax+0x30]`). The stack text at the fault is `DBG:PetFrame`. AddOns loaded: CompanionPartyBar, HeroPowerBars, SellJunk. The server process stayed up.

## Fix

[`addons/CompanionPartyBar/CompanionPartyBar.lua`](addons/CompanionPartyBar/CompanionPartyBar.lua) `keepStockPetFrameHidden`:

- While a companion is active, replace `PetFrame_Update` so the client does not `Show` the stock portrait.
- `PetFrame:Hide()` from the pet-bar refresh and from the half-second `OnUpdate` if the frame was shown again.
- In combat the hide waits (`stockUpdatePending`) and runs on `PLAYER_REGEN_ENABLED`.
- In combat the replacement does not call the stock function when that would show or hide the frame (D-119). `PetFrame` is
  protected, and what the client calls through a replaced global counts as the AddOn's: it refused, with "Interface action
  failed because of an AddOn". This happened when `UNIT_PET` came before the message that the companion is out.

Dismiss every companion and the stock `PetFrame_Update` runs again, so a real hunter or warlock pet still gets the portrait. Companion portraits on `CompanionPartyBar` are separate frames and stay visible.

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
