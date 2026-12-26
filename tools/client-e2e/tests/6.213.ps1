# 6.213 In a fight the trousers stay on, but the weapon can be changed.
$enemy = 'Young Stranglethorn Tiger'
@{
    Account = 'tester15'; Character = 'Outfitter'; NeedsCommit = '35d96bd4'
    Seconds = 100
    Patience = 5 # the tiger fights on: no logout, the client is closed
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F7 = '/startattack'; F2 = '/script PickupInventoryItem(7) PutItemInBackpack()'; F3 = '/equip Bastard Sword' }
    Watch = @{ log = $true; hand = $true; tips = @(7); combat = $true; own = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 25; setup = 'no tiger near' } }
        @{ Keys = @('F7', 'W:600'); Every = 700; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the tiger did not come' } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'trousers'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'sword'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Dragging with the mouse', 'That a change costs the time of a swing'
    Problem = {
        $begin = Step 'trousers'; $end = Step 'sword'
        if ($begin -and (Held 'tip7' $begin.From).F.text -notmatch '\w') { 'it wears no trousers' }
        elseif ($begin -and (Held 'hand' $begin.From).F.item -eq 1194) { 'the Bastard Sword was in the hand already' }
        elseif ($end -and @(Lines 'combat' 'on=0' | Where-Object { $_.At -gt $begin.From -and $_.At -lt $end.To }).Count) { 'the fight was over' }
    }
    Judge = {
        $off = Step 'trousers'; $sword = Step 'sword'
        if ($off) {
            $said = @(Lines 'error' | Where-Object { $_.At -ge $off.From -and $_.At -le $off.To } | ForEach-Object Text)
            Check 'Trousers: refused in the fight' ([bool] @($said | Where-Object { $_ -match 'combat' }).Count) ($said -join ', ')
            Check 'and they stay on' ((Held 'tip7' $off.To).F.text -eq (Held 'tip7' $off.From).F.text) "$((Held 'tip7' $off.To).F.text)"
        }
        if ($sword) {
            $worn = First @(Lines 'hand' 'item=1194' | Where-Object { $_.At -ge $sword.From })
            Check 'The other sword is in the hand at once' $(if ($worn) { $worn.At - $sword.From -le 2.5 } else { $false }) $(if ($worn) { '{0:0.0} s' -f ($worn.At - $sword.From) } else { 'never' })
        }
    }
}
