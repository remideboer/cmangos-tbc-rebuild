# 6.540 A companion that is called in a fight stands on the bar at once and takes an order, and the client refuses the add-on nothing (D-119).
. (Join-Path $PSScriptRoot '..\talk.ps1')
$enemy = 'Mangy Wolf'; $friend = 'Rescuer'
@{
    Account = 'tester45'; Character = 'Alarmist'; NeedsCommit = '373f9df7'
    Seconds = 330
    Patience = 30
    Casts = $false
    # The menu as the player opens it. Only the add-on answers a click on the portrait, and an empty place opens the list to summon instead.
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = "/target $enemy"; F7 = '/startattack'; F3 = '/click CompanionPartyBarPortrait1 RightButton'
        F4 = '/run for i=1,32 do local b=getglobal("DropDownList1Button"..i) if b and b:IsVisible() and b:GetText()=="Stay" then b:Click() end end' }
    Watch = @{ chat = $true; combat = $true; portrait = $true; menu = $true; deaths = $true; plates = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        # In round 36 no wolf came by itself in a hundred seconds, so the character walks into one. It does not strike, or the fight is over too soon.
        & (Join-Path $PSScriptRoot '..\walk-up.ps1') -Enemy $enemy -Wide -Fine
        @{ Keys = @('W:200'); Every = 700; Observe = @{ name = 'fight'; cond = 'fight'; seconds = 20; setup = 'no wolf attacked' } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        PressOnce 'F3' 'open' 2
        PressOnce 'F4' 'stay' 2
        PressOnce 'F3' 'again' 2
        @{ Keys = @('F9', 'F7'); Every = 1500; Observe = @{ name = 'over'; cond = 'quiet'; seconds = 45; setup = 'the fight did not end' } }
        LookFor 'end' 2
    )
    NotProven = 'A left click on the portrait: the client has no TargetByName, so it opens the list to summon', 'The frame of an own pet that is called in a fight: CompanionPartyBarCombatTest', 'A right click with the mouse: the script uses /click'
    Problem = {
        $summon = Step 'summon'
        if ($summon -and $summon.Met -and (Held 'combat' $summon.To).F.on -ne 1) { 'the fight was over before the companion came' }
    }
    Judge = {
        $summon = Step 'summon'; $open = Step 'open'; $again = Step 'again'; $end = Step 'end'
        if (!$summon -or !$summon.Met) { return }
        $refused = @(Lines 'blocked' 'by=CompanionPartyBar;')
        Check 'The client refuses the add-on nothing' (!$refused.Count) $(if ($refused.Count) { $refused[0].Text } else { 'none' })
        # A key reaches the client up to two seconds after its step began: in round 34 the menu came just after the step. Only what is seen in the fight counts.
        $inFight = { param($at) (Held 'combat' $at).F.on -eq 1 }
        $menu = { param($from, $to) First @(Lines 'menu' 'on=' | Where-Object { $_.At -ge $from -and $_.At -le $to -and (& $inFight $_.At) }) }
        # In a fight the add-on may not hide the frame of the client, only make it invisible.
        $seen = First @(Lines 'portrait' 'shown=1' | Where-Object { $_.At -gt $summon.From -and $_.F.name -eq 'Rescuer' -and $_.F.alpha -ne 0 })
        Check 'The pet frame of the client does not show the companion' (!$seen) $(if ($seen) { $seen.Text } else { 'not seen' })
        if (!$open) { return }
        $until = if ($again) { [math]::Min($open.To + 3, $again.From) } else { $open.To }
        $first = & $menu $open.From $until
        Check 'The companion is on the bar at once: its portrait opens its menu' $(if ($first) { $true } elseif (& $inFight $until) { $false }) $(if ($first) { $first.Text } else { 'no menu' })
        if (!$again) { return }
        $until = $again.To + 3
        $second = & $menu $again.From $until
        $stays = $second -and "$($second.F.on)" -match '(^|/)Stay(/|$)'
        Check 'It takes an order in the fight' $(if ($stays) { $true } elseif (& $inFight $until) { $false }) $(if ($second) { $second.Text } else { 'no menu' })
        if (!$end) { return }
        $after = (Held 'portrait' $end.To).F
        Check 'The frame and the bar of a pet are gone after the fight' ($after.shown -eq 0 -and $after.bar -eq 0) "shown=$($after.shown);bar=$($after.bar)"
    }
}
