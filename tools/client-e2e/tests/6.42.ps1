# 6.42 The Bloodscalp Warrior keeps its Shield Bash until the mage casts, and it stops the Fireball.
$enemy = 'Bloodscalp Warrior'
@{
    Account = 'tester6'; Character = 'Pummeled'; NeedsCommit = 'f9afd9f6'
    Place = @{ map = 0; x = -11870.7; y = 48.4; radius = 5; fix = 'The start place in content/testers must be the one 12 yards from Warrior 2532.' }
    Seconds = 220
    Patience = 30
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack' }
    Watch = @{ log = $true; cast = $true; bar = $true; own = $true; kick = 'Shield Bash'; kickBy = 'SPELL_DAMAGE'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; range = 1; seconds = 30; clear = 'F9'; setup = 'no Warrior within range' } }
        @{ Keys = @('1'); Every = 4500; Observe = @{ name = 'pull'; cond = 'log'; kind = 'SPELL_'; spell = 'spell=Fireball'; by = 'by=Pummeled'; seconds = 25; setup = 'no Fireball on the Warrior' } }
        @{ Keys = @('F8'); Every = 1500; Observe = @{ name = 'comes'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 25; setup = 'the Warrior did not come' } }
        @{ Keys = @('F8'); Every = 3000; Observe = @{ name = 'calm'; cond = 'wait'; wait = 10; seconds = 13 } }
        @{ Keys = @('1'); Every = 2000; Observe = @{ name = 'cast'; cond = 'kicked'; seconds = 30 } }
        @{ Keys = @(); Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
        @{ Keys = @('1'); Every = 2000; Observe = @{ name = 'finish'; cond = 'over'; spare = $true; seconds = 70 } }
    )
    NotProven = 'How long fire spells wait afterwards (6.26)', 'Other enemies that keep an interrupt'
    Problem = {
        $missed = First (Lines 'log' 'SPELL_MISSED;spell=Shield Bash')
        $kick = First (Lines 'kick' 'casting=1')
        if (!$kick -and $missed) { "Shield Bash missed ($($missed.F.how))" } else { OtherAttacker 'Bloodscalp Warrior' }
    }
    Judge = {
        $calm = First (Lines 'met' 'calm'); $comes = First (Lines 'met' 'comes')
        if (!$calm) { return }
        $begun = First @(Lines 'cast' 'start;spell=Fireball' | Where-Object At -gt $calm.At)
        $until = if ($begun) { $begun.At } else { $finished.At }
        $blows = @(Lines 'log' 'SWING_', 'by=Bloodscalp Warrior' | Where-Object { $_.At -ge $comes.At - 0.1 -and $_.At -lt $until }).Count
        $early = First @(Lines 'log' 'SPELL_', 'spell=Shield Bash' | Where-Object { $_.At -ge $comes.At - 0.1 -and $_.At -lt $until - 0.05 })
        Check 'No Shield Bash while the mage does not cast' $(if ($early) { $false } elseif ($blows -ge 3) { $true }) "$blows blows$(if ($early) { ", Shield Bash at $($early.At) s" })"
        $kick = First @(Lines 'kick' 'casting=1' | Where-Object At -ge $until)
        $done = @(Lines 'cast' 'succeeded;spell=Fireball' | Where-Object At -gt $until).Count
        Check 'Shield Bash during the cast' $(if ($kick) { $true } elseif ($done -ge 3) { $false }) $(if ($kick) { '{0:0.0} s after the first cast began' -f ($kick.At - $until) } else { "$done Fireballs finished" })
        if (!$kick) { return }
        $stopped = First @(Lines 'cast' 'interrupted;spell=Fireball' | Where-Object { $_.At -ge $kick.At - 0.4 -and $_.At -le $kick.At + 0.7 })
        Check 'It stops the Fireball' ([bool] $stopped) $(if ($stopped) { '{0:0.0} s after Shield Bash' -f ($stopped.At - $kick.At) } else { 'the cast went on' })
    }
}
