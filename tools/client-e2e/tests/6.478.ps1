# 6.478 The hunter names its tiger once, and the name stays after Dismiss Pet and Call Pet (D-87). 6.420 shows that a tamed tiger is called Cat.
# After 6.420 and 6.421: those want a pet that is called Cat.
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = 'bf84de33'
    Seconds = 120
    Patience = 30
    Casts = $false
    Helpers = @{ F2 = '/run ClientE2E_Rename("Mimi")'; F3 = '/run ClientE2E_Rename("Momo")' }
    Watch = @{ pet = $true; petbar = $true; portrait = $true }
    Steps = @(
        # The runner presses its first key twelve seconds after the login.
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 17 } }
        # The tiger comes along by itself after a login, and otherwise Call Pet brings it.
        @{ Keys = @('2'); Every = 6000; Observe = @{ name = 'pet'; cond = 'pet'; on = $true; seconds = 25; setup = 'the hunter has no pet: run 6.420 first' } }
        @{ Keys = @(); Observe = @{ name = 'before'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F2'); Every = 60000; Observe = @{ name = 'named'; cond = 'wait'; wait = 3; seconds = 5 } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'twice'; cond = 'wait'; wait = 3; seconds = 5 } }
        # Dismiss Pet takes five seconds.
        @{ Keys = @('4'); Every = 8000; Observe = @{ name = 'dismissed'; cond = 'pet'; on = $false; seconds = 25; setup = 'Dismiss Pet did not work' } }
        @{ Keys = @('2'); Every = 6000; Observe = @{ name = 'called'; cond = 'pet'; on = $true; seconds = 20; setup = 'Call Pet did not work' } }
        @{ Keys = @('F3'); Every = 60000; Observe = @{ name = 'later'; cond = 'wait'; wait = 3; seconds = 5 } }
    )
    NotProven = 'The menu of the pet window; the script asks what that menu asks (PetCanBeRenamed) and calls what its window calls (PetRename)', 'The name above its head; see the pictures', 'What another player sees'
    Problem = {
        $before = Step 'before'
        if ($before -and (Held 'pet' $before.To).F.name -ne 'Cat') { "the pet is called $((Held 'pet' $before.To).F.name): only a tiger of 6.420 that has no name of its own will do" }
    }
    Judge = {
        $named = Step 'named'; $twice = Step 'twice'; $called = Step 'called'; $later = Step 'later'
        if (!$named) { return }
        $asked = { param($step) First @(Lines 'pressed' 'what=rename;' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To }) }
        $name = { param($step) "$((Held 'pet' $step.To).F.name)" }
        $refused = { param($step) $one = & $asked $step; if ($one) { $one.F.done -eq 0 -and $one.F.why -eq 'grey' } }
        $first = & $asked $named
        Check 'The client offers to rename Cat' $(if ($first) { $first.F.done -eq 1 }) $(if ($first) { $first.Text } else { 'no key was pressed' })
        if (!$first -or $first.F.done -ne 1) { return }
        Check 'It is called Mimi at once' ((& $name $named) -eq 'Mimi' -and (Held 'portrait' $named.To).F.name -eq 'Mimi') (& $name $named)
        if (!$twice) { return }
        Check 'It can not be renamed again' (& $refused $twice) "$((& $asked $twice).Text)"
        if (!$called -or !$called.Met) { return }
        if (!$later) { return }
        Check 'After Dismiss Pet and Call Pet it is still Mimi' ((& $name $later) -eq 'Mimi') (& $name $later)
        Check 'and can still not be renamed' (& $refused $later) "$((& $asked $later).Text)"
    }
}
