# 6.39 A stance stays: the highlighted button is still Defensive Stance after a minute. 6.39-relog follows with a new login.
@{
    Account = 'tester6'; Character = 'Bulwark'; NeedsCommit = 'a8938cba'
    Seconds = 130
    Patience = 40 # a real logout, or the next login says nothing
    Casts = $false # the packets are read once, before the key
    Helpers = @{}
    Watch = @{ stance = $true; cast = $true }
    Steps = @(
        # Battle Stance first, so that there is something to change.
        @{ Keys = @('4'); Every = 1500; Observe = @{ name = 'battle'; cond = 'stance'; form = 1; seconds = 30; setup = 'no Battle Stance' } }
        @{ Keys = @('5'); Every = 1500; Observe = @{ name = 'stance'; cond = 'stance'; form = 2; seconds = 20 } }
        @{ Keys = @(); Observe = @{ name = 'minute'; cond = 'wait'; wait = 65; seconds = 70 } }
    )
    NotProven = 'What the stance does; see 6.36 for its threat', 'A stance change in a fight'
    Judge = {
        $states = @(Lines 'stance')
        $on = First @($states | Where-Object { $_.F.form -eq 2 -and $_.F.active -match 'Defensive Stance' })
        Check 'Defensive Stance shows' $(if ($on) { $true } elseif ($timeouts -contains 'stance') { $false }) $(if ($on) { "at $($on.At) s" } else { ($states | ForEach-Object Text) -join ' -> ' })
        if (!$on) { return }
        $double = First @($states | Where-Object { $_.F.active -match '/' })
        Check 'Only one stance is highlighted' (!$double) $(if ($double) { $double.F.active })
        $lost = First @($states | Where-Object { $_.At -gt $on.At -and ($_.F.form -ne 2 -or $_.F.active -notmatch 'Defensive Stance') })
        $seen = if ($finished) { $finished.At - $on.At } else { 0 }
        Check 'It stays for a minute' $(if ($lost) { $false } elseif ($seen -ge 60) { $true }) $(if ($lost) { '"{0}" after {1:0.0} s' -f $lost.F.active, ($lost.At - $on.At) } else { '{0:0} s' -f $seen })
    }
}
