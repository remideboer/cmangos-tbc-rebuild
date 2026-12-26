# 6.344 The citizens of Caer Darrow only show to who wears the Spectral Essence.
$enemy = 'Caer Darrow Citizen'
@{
    Account = 'tester16'; Character = 'Medium'; NeedsCommit = '12feaeae'
    Seconds = 90
    Patience = 30
    Casts = $false
    Helpers = @{ F9 = "/target $enemy"; F6 = '/equip Spectral Essence'; F5 = '/script PickupInventoryItem(13) PutItemInBackpack()' }
    Watch = @{ who = $true; own = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 18 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'nobody'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F6'); Every = 4000; Observe = @{ name = 'worn'; cond = 'wait'; wait = 6; seconds = 8 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'citizen'; cond = 'unit'; who = 'target'; unit = $enemy; seconds = 12 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'gone'; cond = 'gone'; seconds = 12 } }
        @{ Keys = @('F9'); Every = 900; Observe = @{ name = 'nobody again'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'Talking to a citizen'
    Judge = {
        $nobody = Step 'nobody'; $citizen = Step 'citizen'; $gone = Step 'gone'; $again = Step 'nobody again'
        if ($nobody) { Check 'Without the trinket there is nobody' ((Held 'who' $nobody.To).F.name -ne 'Caer Darrow Citizen') "$((Held 'who' $nobody.To).F.name)" }
        if ($citizen) { Check 'With it a citizen can be selected' $citizen.Met $(if ($citizen.Met) { '{0:0.0} s' -f ($citizen.To - $citizen.From) } else { 'nobody' }) }
        if (!$citizen.Met) { return }
        if ($gone) { Check 'He goes when the trinket is taken off' $gone.Met $(if ($gone.Met) { '{0:0.0} s' -f ($gone.To - $gone.From) } else { 'he stayed' }) }
        if ($again) { Check 'and cannot be selected again' ((Held 'who' $again.To).F.name -ne 'Caer Darrow Citizen') "$((Held 'who' $again.To).F.name)" }
    }
}
