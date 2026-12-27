# 6.425 A beast that was sent away comes back on Call Pet while a companion is there. Run it after 6.420, which tames the tiger.
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = 'f23a4505'
    Seconds = 140
    Patience = 30
    Helpers = @{ F2 = '/say .companion summon Outfitter'; F4 = '/target Outfitter' }
    Watch = @{ cast = $true; chat = $true; pet = $true; petbar = $true; portrait = $true }
    Steps = @(
        @{ Keys = @(); Observe = @{ name = 'there'; cond = 'wait'; wait = 16; seconds = 18 } }
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        # Five seconds.
        @{ Keys = @('4'); Every = 9000; Observe = @{ name = 'dismiss'; cond = 'cast'; spell = 'Dismiss Pet'; seconds = 25; setup = 'Dismiss Pet was not cast' } }
        @{ Keys = @(); Observe = @{ name = 'away'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('2'); Every = 4000; Observe = @{ name = 'call'; cond = 'petother'; unit = 'Outfitter'; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'back'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F4'); Every = 1000; Observe = @{ name = 'other'; cond = 'target'; unit = 'Outfitter'; full = 0; seconds = 10 } }
    )
    NotProven = 'The face in the pet window; see the pictures'
    Problem = { $there = Step 'there'; if ($there -and "$((Held 'pet' $there.To).F.name)" -in '', 'none') { 'no tiger after the login; it is a defect when 6.420 ended with one' } }
    Judge = {
        $there = Step 'there'; $away = Step 'away'; $call = Step 'call'; $back = Step 'back'; $other = Step 'other'
        if (!$there -or !$away) { return }
        $name = "$((Held 'pet' $there.To).F.name)"
        Check 'Dismiss Pet sends it away' ("$((Held 'pet' $away.To).F.name)" -ne $name) "$((Held 'pet' $away.To).Text)"
        if (!$call) { return }
        Check 'Call Pet brings it back' $call.Met "$((Held 'pet' $call.To).Text) $((Lines 'error' | ForEach-Object Text | Select-Object -Unique) -join ', ')"
        if (!$call.Met -or !$back) { return }
        $window = Held 'portrait' $back.To; $bar = Held 'petbar' $back.To
        Check 'the same one, with its window and bar' ($window.F.shown -eq 1 -and $window.F.bar -eq 1 -and $window.F.name -eq $name -and [bool] "$($bar.F.names)") "$($window.Text) $($bar.F.names)"
        if ($other) { Check 'Outfitter is still there' $other.Met $(if ($other.Met) { 'can be selected' } else { 'cannot be selected' }) }
    }
}
