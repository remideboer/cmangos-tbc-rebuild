# 6.426 Call Pet and Revive Pet without a beast: refused at once, without a cast and without mana (D-65). Run it before 6.420.
@{
    Account = 'tester15'; Character = 'Tamer'; NeedsCommit = 'f23a4505'
    Seconds = 70
    Patience = 30
    Casts = $false
    Watch = @{ cast = $true; rage = $true; pet = $true }
    Steps = @(
        # First the loading screen: a picture that is asked for there never comes.
        @{ Keys = @(); Observe = @{ name = 'load'; cond = 'wait'; wait = 14; seconds = 16 } }
        @{ Keys = @(); Observe = @{ name = 'nobody'; cond = 'pet'; on = $false; seconds = 20; setup = 'the hunter already has a pet' } }
        @{ Keys = @('2'); Every = 60000; Observe = @{ name = 'call'; cond = 'wait'; wait = 3; seconds = 5 } }
        # Longer than the cast of ten seconds of before.
        @{ Keys = @('3'); Every = 60000; Observe = @{ name = 'revive'; cond = 'wait'; wait = 12; seconds = 14 } }
    )
    NotProven = 'That a dead beast can still be revived; see 6.207'
    Judge = {
        foreach ($part in @(@('call', 'Call Pet'), @('revive', 'Revive Pet'))) {
            $step = Step $part[0]
            if (!$step) { continue }
            $error1 = First @(Lines 'error' | Where-Object { $_.At -ge $step.From -and $_.At -le $step.To })
            Check "$($part[1]) says that there is no pet" ([bool] ($error1 -and $error1.Text -match 'pet' -and $error1.At - $step.From -le 2)) $(if ($error1) { '"{0}" after {1:0.0} s' -f $error1.Text, ($error1.At - $step.From) } else { 'no message' })
            $cast = First @(Lines 'cast' "spell=$($part[1])" | Where-Object { $_.Text -match '^(start|succeeded)' -and $_.At -ge $step.From -and $_.At -le $step.To })
            Check "no cast of $($part[1])" (!$cast) "$($cast.Text)"
        }
        $had = Held 'rage' (Step 'load').To; $has = Last @(Lines 'rage')
        if (Step 'revive') { Check 'No mana is spent' ([int] $has.F.now -ge [int] $had.F.now) "$($had.F.now) to $($has.F.now)" }
    }
}
