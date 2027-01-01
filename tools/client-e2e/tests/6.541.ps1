# 6.541 A left click on the portrait of a companion selects it, outside a fight and in one (D-120), also the first time (D-121).
$enemy = 'Mangy Wolf'; $friend = 'Sitter'
@{
    Account = 'tester45'; Character = 'Clicker'; NeedsCommit = '373f9df7'
    Seconds = 300
    Patience = 30
    Casts = $false
    # The add-on puts this button over the portrait. The key is tied to it and runs the same scripts as the mouse, apart from the press.
    # Until round 36 this was /click. The client refuses the first /click on a button of any add-on: it did so with one of the observer
    # too, without CompanionPartyBar in it. That was the message of D-121. Logs\taint.log tells what the client found.
    Helpers = @{ F2 = "/say .companion summon $friend"; F9 = "/target $enemy"; F7 = "/startattack`n/petattack"; F5 = '/cleartarget'; F3 = 'click:CompanionPartyBarTarget1 LeftButton' }
    Watch = @{ chat = $true; combat = $true; who = $true; deaths = $true; plates = $true; taint = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        # Wolves may have come by themselves.
        @{ Keys = @('F9', 'F7'); Every = 1500; Observe = @{ name = 'calm'; cond = 'quiet'; seconds = 60; setup = 'the first fight did not end' } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 20; setup = 'the companion was not summoned' } }
        @{ Keys = @('F5'); Every = 1500; Observe = @{ name = 'drop'; cond = 'gone'; seconds = 8; setup = 'the target could not be let go' } }
        @{ Keys = @('F3'); Every = 1500; Observe = @{ name = 'click'; cond = 'unit'; who = 'target'; unit = $friend; seconds = 8 } }
        # The player does not walk: in round 34 a wolf came by itself and the companion had killed it before the script was near. The companion fetches one.
        @{ Keys = @('F9', 'F7'); Every = 1500; Observe = @{ name = 'fight'; cond = 'fight'; seconds = 60; setup = 'no fight began' } }
        @{ Keys = @('F3'); Every = 1000; Observe = @{ name = 'click in the fight'; cond = 'unit'; who = 'target'; unit = $friend; seconds = 6 } }
        @{ Keys = @(); Observe = @{ name = 'end'; cond = 'wait'; wait = 1.5; seconds = 4 } }
    )
    NotProven = 'A left click with the mouse, and dropping an item on the portrait (6.508): the script uses a key that is tied to the button', 'A companion that was called in the fight: it can be selected after it (CompanionPartyBarCombatTest)'
    Problem = {
        $click = Step 'click in the fight'
        if ($click -and (Held 'combat' $click.From).F.on -ne 1) { 'the fight was over before the click' }
        elseif ($click -and !$click.Met -and (Lines 'combat' 'on=0' | Where-Object { $_.At -gt $click.From -and $_.At -lt $click.From + 2 })) { 'the fight ended during the click' }
    }
    Judge = {
        $click = Step 'click'; $fight = Step 'click in the fight'
        # Judged as soon as there was a click: the window of the client came at the first one (round 34).
        $refused = @(Lines 'blocked' 'by=CompanionPartyBar;')
        if ($click -and $refused.Count -or $fight) { Check 'The client refuses the add-on nothing' (!$refused.Count) $(if ($refused.Count) { $refused[0].Text } else { 'none' }) }
        if ($click) { Check 'A left click on the portrait selects the companion' $click.Met "target: $((Held 'who' $click.To).F.name)" }
        if ($fight) { Check 'also in a fight' $fight.Met "target: $((Held 'who' $fight.To).F.name)" }
    }
}
