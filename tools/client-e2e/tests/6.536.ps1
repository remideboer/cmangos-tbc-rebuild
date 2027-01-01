# 6.536 A beast that was looted without a click can still be skinned.
$enemy = 'Mangy Wolf'; $friend = 'Hauler'
@{
    Account = 'tester41'; Character = 'Flenser'; NeedsCommit = 'be1d28bd'
    Seconds = 240
    Patience = 30
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = "/target $enemy"; F7 = '/startattack'; F4 = '/targetlasttarget'; F5 = '/script for i = 1, GetNumLootItems() do LootSlot(i) end' }
    # Light Leather and Ruined Leather Scraps.
    Watch = @{ chat = $true; deaths = $true; enemy = $enemy; log = $true; plates = $true; loot = $true; cast = $true; bag = @(2318, 2934) }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Fine
        @{ Keys = @('F7', 'W:200'); Every = 700; Observe = @{ name = 'kill'; cond = 'death'; unit = $enemy; seconds = 30; setup = 'the wolf did not die' } }
        # The server picks up within five seconds.
        @{ Keys = @(); Observe = @{ name = 'looted'; cond = 'wait'; wait = 7; seconds = 9 } }
        # The client lets go of who dies.
        @{ Keys = @('F4'); Every = 1500; Observe = @{ name = 'corpse'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 8; setup = 'the corpse could not be selected' } }
        @{ Keys = @('1'); Every = 5000; Observe = @{ name = 'skin'; cond = 'loot'; seconds = 17 } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'taken'; cond = 'closed'; seconds = 10 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 2; seconds = 4 } }
    )
    NotProven = 'A click with the mouse on the corpse: the script uses the spell Skinning on the selected wolf', 'A beast that somebody else looted or killed: SkinAfterLootTest'
    Problem = {
        $looted = Step 'looted'; $skin = Step 'skin'
        if ($looted -and !(Lines 'chat' ' loots ')) { 'nothing was looted: one wolf in eight has nothing, or it lay too far away' }
        elseif ($skin -and (Held 'enemy' $skin.From).F.dead -eq 0) { 'another wolf died than the selected one' }
        elseif ($skin -and !$skin.Met -and @(Lines 'choose' | Where-Object { $_.At -ge $skin.From -and $_.Text -eq '1' }).Count) { 'nothing was selected: Skinning asked for a target' }
        elseif ($skin -and !$skin.Met -and (Lines 'error' 'range')) { 'the wolf lay too far away to skin' }
    }
    Judge = {
        $skin = Step 'skin'; $end = Step 'end'
        if (!$skin) { return }
        $why = Last @(Lines 'error' | Where-Object { $_.At -ge $skin.From -and $_.At -le $skin.To })
        Check 'Skinning opens the window with the leather' $skin.Met $(if ($skin.Met) { (Last (Lines 'loot')).Text } else { "$($why.Text)" })
        if (!$skin.Met -or !$end) { return }
        $before = (Held 'bag' $skin.From).F; $after = (Held 'bag' $end.To).F
        $got = [int] $after.i2318 + [int] $after.i2934 - [int] $before.i2318 - [int] $before.i2934
        Check 'and the leather goes to the bags' ($got -gt 0) "$got more"
    }
}
