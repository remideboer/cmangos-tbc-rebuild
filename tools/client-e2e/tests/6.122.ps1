# 6.122 The talent for daggers counts only with a dagger in the hand.
@{
    Account = 'tester11'; Character = 'Weaponwise'; NeedsCommit = '676370af'
    Seconds = 50
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = "/equipslot 16 Sharp Bowie Knife`n/click StaticPopup1Button1" } # the knife binds when equipped
    Watch = @{ sheet = $true; hand = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'sword'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'dagger'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Each hand with its own weapon'
    Problem = {
        $dagger = Step 'dagger'
        if ($dagger -and (Held 'hand' $dagger.To).F.item -ne 25110) { 'the dagger did not come in the right hand' }
    }
    Judge = {
        $a = (Held 'sheet' (Step 'sword').To).F; $b = (Held 'sheet' (Step 'dagger').To).F
        Check 'Expertise 8 with the sword' $(if ($a) { $a.expertise -eq 8 }) "$($a.expertise)"
        Check 'and 0 with the dagger' $(if ($b) { $b.expertise -eq 0 }) "$($b.expertise)"
        Check 'The dagger gives 4.7% critical strike' $(if ($a -and $b) { [math]::Abs($b.crit - $a.crit - 470) -le 40 }) "$($a.crit / 100.0)% to $($b.crit / 100.0)%"
    }
}
