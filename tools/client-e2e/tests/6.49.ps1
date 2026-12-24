# 6.49 Power Word: Shield takes ordinary blows, says so in the combat log, and its icon goes when it is used up.
$enemy = 'Venture Co. Logger'
@{
    Account = 'tester6'; Character = 'Mender'; NeedsCommit = '21ce588a'
    Place = @{ map = 1; x = 1270.4; y = -190.3; radius = 5; fix = 'The start place in content/testers must be the one 10 yards from Logger 29476.' }
    Seconds = 220
    Patience = 5 # the Logger stays alive for the next test, it needs an hour to come back: no logout, the client is closed
    # Rank 1 takes 44 and the Logger strikes for 31 to 34, so the second or third blow uses it up.
    Helpers = @{ F9 = "/target $enemy"; F8 = '/stopattack'; F5 = '/cast [target=player] Power Word: Shield(Rank 1)' }
    Watch = @{ own = $true; auras = $true; log = $true; cast = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 30; clear = 'F9'; setup = 'no Logger' } }
        @{ Keys = @('W:300', 'F8'); Every = 600; Observe = @{ name = 'fight'; cond = 'log'; kind = 'SWING_'; by = "by=$enemy"; seconds = 40; setup = 'the Logger did not attack' } }
        @{ Keys = @('F5', 'F8'); Every = 900; Observe = @{ name = 'shield'; cond = 'buff'; who = 'player'; spell = 'Power Word: Shield'; seconds = 12; setup = 'no shield' } }
        @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'used up'; cond = 'faded'; who = 'player'; spell = 'Power Word: Shield'; seconds = 35 } }
        @{ Keys = @('F8'); Every = 2000; Observe = @{ name = 'after'; cond = 'wait'; wait = 1; seconds = 3 } }
    )
    NotProven = 'Shields of a higher rank; see 6.44 for spell damage', 'The amount that is left: the client does not show it'
    Problem = {
        $shield = Carried 'buffs' 'Power Word: Shield'
        $end = if ($shield.To) { $shield.To } else { $finished.At }
        $blows = @(Lines 'log' 'by=Venture Co. Logger' | Where-Object { $shield -and $_.At -gt $shield.From -and $_.At -le $end + 0.3 -and $_.Text -match '^\w+_DAMAGE|how=ABSORB' })
        if ($shield -and !$blows.Count) { 'no blow landed on the shield' } else { OtherAttacker 'Venture Co. Logger' }
    }
    Judge = {
        $shield = Carried 'buffs' 'Power Word: Shield'
        if (!$shield) { return }
        $end = if ($shield.To) { $shield.To } else { $finished.At }
        $blows = @(Lines 'log' 'by=Venture Co. Logger' | Where-Object { $_.At -gt $shield.From -and $_.At -le $end + 0.3 -and $_.Text -match '^\w+_DAMAGE|how=ABSORB' })
        # The blow that uses it up may go through for the rest.
        $states = @(Lines 'own' | Where-Object { $_.At -lt $end - 0.3 })
        $drop = $null
        for ($i = 1; $i -lt $states.Count; $i++) { if (!$drop -and $states[$i].At -gt $shield.From + 0.2 -and $states[$i].F.health -lt $states[$i - 1].F.health) { $drop = $states[$i - 1].F.health - $states[$i].F.health } }
        $held = @($blows | Where-Object At -lt ($end - 0.3)).Count
        Check 'No health lost while it holds' $(if ($drop) { $false } elseif ($held) { $true }) $(if ($drop) { "lost $drop" } else { "$held blows" })
        $told = @($blows | Where-Object { $_.F.absorbed -gt 0 -or $_.F.how -eq 'ABSORB' })
        Check 'The combat log says absorbed' ([bool] $told.Count) "$($told.Count) of $($blows.Count) blows"
        $last = Last $blows
        $spent = $last -and $shield.To -and [math]::Abs($shield.To - $last.At) -le 0.6
        Check 'The icon goes when it is used up' $(if ($spent) { $true } elseif ($shield.To -and $shield.To - $shield.From -lt 28) { $false } elseif ($blows.Count -ge 4) { $false }) $(
            if ($shield.To) { 'after {0:0.0} s and {1} blows' -f ($shield.To - $shield.From), $blows.Count } else { "still there after $($blows.Count) blows" })
    }
}
