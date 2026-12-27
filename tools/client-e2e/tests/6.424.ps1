# 6.424 After a new login the tiger is still the pet, and a companion that comes and goes does not take its bar. Run it after 6.420.
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = '3cd9f971'
    Seconds = 130
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Outfitter'; F5 = '/say .companion dismiss' }
    Watch = @{ chat = $true; pet = $true; petbar = $true; portrait = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'there'; cond = 'wait'; wait = 17; seconds = 19 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @(); Observe = @{ name = 'both'; cond = 'wait'; wait = 4; seconds = 6 } }
        @{ Keys = @('F5'); Every = 60000; Observe = @{ name = 'alone'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'That the companion is gone from the screen; see the pictures'
    # Whether 6.420 left a tiger is in the record of that test.
    Problem = { $there = Step 'there'; if ($there -and "$((Held 'pet' $there.To).F.name)" -in '', 'none') { 'no pet after the login; it is a defect when 6.420 ended with a tiger' } }
    Judge = {
        $there = Step 'there'
        if (!$there) { return }
        $name = "$((Held 'pet' $there.To).F.name)"
        foreach ($part in @(@('there', 'After the login the tiger has the window and the bar'), @('both', 'also beside Outfitter'), @('alone', 'and when Outfitter is gone'))) {
            $step = Step $part[0]
            if (!$step) { continue }
            $window = Held 'portrait' $step.To; $bar = Held 'petbar' $step.To
            Check $part[1] ($window.F.shown -eq 1 -and $window.F.bar -eq 1 -and $window.F.name -eq $name -and [bool] "$($bar.F.names)") "$($window.Text) $($bar.F.names)"
        }
    }
}
