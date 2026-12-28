# 6.274 A companion that comes and goes leaves the own pet as it was. Right after 6.273-relog, which takes the wolf out of the stable.
@{
    Account = 'tester34'; Character = 'Wolftamer'; NeedsCommit = '7ea6af81'
    Seconds = 110
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Nurse'; F3 = '/say .companion dismiss Nurse'; F4 = '/target Nurse' }
    Watch = @{ chat = $true; pet = $true; petbar = $true; portrait = $true; previous = $true }
    Steps = @(
        # The wolf comes along by itself after a login, and otherwise Call Pet brings it.
        @{ Keys = @('2'); Every = 6000; Observe = @{ name = 'pet'; cond = 'pet'; on = $true; seconds = 25; setup = 'the hunter has no pet: run 6.273-relog first' } }
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'with'; cond = 'wait'; wait = 5; seconds = 7 } }
        @{ Keys = @('F3'); Every = 5000; Observe = @{ name = 'dismiss'; cond = 'chat'; text = 'Companion dismissed'; seconds = 15; setup = 'Nurse was not sent away' } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 5; seconds = 7 } }
    )
    NotProven = 'The loyalty of the pet', 'That the companion stands beside it; see the pictures'
    Problem = {
        $before = Step 'before'
        if ($before -and (Held 'pet' $before.To).F.name -in 'none', 'Nurse') { 'the hunter has no pet of its own' }
    }
    Judge = {
        $before = Step 'before'; $after = Step 'after'
        if (!$before) { return }
        $name = (Held 'pet' $before.To).F.name; $bar = "$((Held 'petbar' $before.To).F.names)"
        foreach ($part in @('with', 'with the companion there'), @('after', 'after it went')) {
            $step = Step $part[0]
            if (!$step) { continue }
            Check "The pet is still there $($part[1])" ((Held 'pet' $step.To).F.name -eq $name -and (Held 'pet' $step.To).F.health -gt 0) "$((Held 'pet' $step.To).Text)"
            Check "Its bar is the same $($part[1])" ($bar -and "$((Held 'petbar' $step.To).F.names)" -eq $bar) "$((Held 'petbar' $step.To).F.names)"
        }
        if ($after) {
            $gone = @(Lines 'pet' | Where-Object { $_.At -gt $before.To -and $_.At -le $after.To -and $_.F.name -ne $name })
            Check 'It was not away for a moment' (!$gone.Count) $(if ($gone.Count) { $gone[0].Text } else { "$name all the time" })
        }
    }
}
