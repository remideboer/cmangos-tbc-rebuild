# 2.11 Snap Kick of the Defias Bandit stops a cast: "Interrupted" on the screen and no heal.
@{
    Account = 'tester2'; Character = 'Knocked'; NeedsCommit = '3e931184'
    Seconds = 220
    Loading = 1 # the bandit attacks at once; the first heal must not wait
    Patience = 3 # the enemy goes on fighting: no logout, the client is closed
    Helpers = @{}
    Watch = @{ bar = $true; log = $true; cast = $true; own = $true; kick = 'Snap Kick' }
    Steps = @(
        # The bandit at 12 yards attacks by itself. It is the only one there.
        @{ Keys = @('F1'); Every = 1000; Observe = @{ name = 'myself'; cond = 'unit'; who = 'target'; unit = 'Knocked'; seconds = 25; setup = 'F1 did not select the paladin' } }
        # Slower than the cast of 2.5 seconds with the delay of the blows: a second press during a cast can put "Failed" on the bar (CastingBarFrame.lua).
        @{ Keys = @('1'); Every = 5000; Observe = @{ name = 'heal'; cond = 'log'; kind = 'SPELL_HEAL'; spell = 'Holy Light'; by = 'by=Knocked'; seconds = 40; setup = 'no heal landed at all' } }
        @{ Keys = @('1'); Every = 5000; Observe = @{ name = 'cast'; cond = 'kicked'; seconds = 100 } }
        # Long enough for the heal that must not come.
        @{ Keys = @(); Observe = @{ name = 'watch'; cond = 'wait'; wait = 3.5; seconds = 6 } }
    )
    NotProven = 'The word on the cast bar: only written down. In the client the bar goes away and the word is red on the screen',
        'The look of the fall; the pictures of "cast" and "watch" are taken at the kick and 3.5 seconds later',
        'That the character cannot move during the 2 seconds of the stun'
    Judge = {
        $casts = @(Lines 'cast' 'spell=Holy Light')
        $heals = @(Lines 'log' 'SPELL_HEAL', 'spell=Holy Light', 'by=Knocked')
        # A kick just after a heal that was finished stops nothing, also when the observer still calls it one during a cast.
        $kicks = @(Lines 'kick' 'casting=1' | Where-Object { $kick = $_; $before = @($casts | Where-Object { $_.At -le $kick.At -and $_.Text -match '^(start|succeeded)' }); !$before.Count -or $before[-1].Text -notlike 'succeeded*' })
        $bars = @(Lines 'bar')
        $errors = @(Lines 'error')
        $landed = 0; $went = 0; $silent = 0
        foreach ($kick in $kicks) {
            $at = $kick.At
            if (!@($casts | Where-Object { $_.Text -like 'interrupted*' -and $_.At -ge $at - 0.4 -and $_.At -le $at + 0.6 }).Count) { $went++ }
            if (!@($errors | Where-Object { $_.Text -eq 'Interrupted' -and $_.At -ge $at - 0.4 -and $_.At -le $at + 0.6 }).Count) { $silent++ }
            $next = First @($casts | Where-Object { $_.At -gt $kick.At -and $_.Text -like 'start*' })
            $until = if ($next) { $next.At } else { [double]::MaxValue }
            $landed += @($heals | Where-Object { $_.At -gt $kick.At -and $_.At -lt $until }).Count
        }
        $seen = ($bars | Where-Object { $kicks.Count -and $_.At -ge $kicks[0].At - 0.4 -and $_.At -le $kicks[0].At + 0.6 } | ForEach-Object Text) -join ' -> '
        Check 'Snap Kick stops the cast' $(if ($kicks.Count) { $went -eq 0 }) "$($kicks.Count) kicks during a cast"
        Check 'Interrupted appears on the screen' $(if ($kicks.Count) { $silent -eq 0 }) "$silent without; cast bar: $seen"
        # Only meaningful when this record shows that an undisturbed heal is seen.
        Check 'The heal does not land' $(if ($landed) { $false } elseif ($kicks.Count -and $heals.Count) { $true }) "$landed after a kick, $($heals.Count) heals in all"
    }
}
