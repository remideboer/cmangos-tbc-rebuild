# 6.468 A blow sets the cast of a companion back, and between the blows it still gets casts done.
$enemy = 'Hulking Mountain Lion'
@{
    Account = 'tester29'; Character = 'Bystander'; NeedsCommit = 'acf62802'
    Seconds = 120
    Casts = $false
    Patience = 5 # the lion can still be fighting: no logout, the client is closed
    Helpers = @{ F2 = '/say .companion summon Tardy'; F5 = '/target Tardy'; F8 = "/petattack`n/target Tardy"; F9 = "/target $enemy" }
    Watch = @{ chat = $true; targetCasts = $true; ally = 'Tardy'; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no lion' } }
        @{ Keys = @('F8'); Every = 60000; Observe = @{ name = 'order'; cond = 'wait'; wait = 0.6; seconds = 3 } }
        @{ Keys = @('F5'); Every = 900; Observe = @{ name = 'friend'; cond = 'unit'; who = 'target'; unit = 'Tardy'; seconds = 10; setup = 'the companion was not selected' } }
        @{ Keys = @(); Observe = @{ name = 'fight'; cond = 'wait'; wait = 45; seconds = 48 } }
    )
    NotProven = 'How the bar looks when it goes back: see the pictures'
    Judge = {
        $fight = Step 'fight'
        if (!$fight) { return }
        # From the order on: only the first cast is done before the lion bites.
        $from = (Step 'order').From
        $casts = @(Lines 'targetcast' 'by=Tardy' | Where-Object { $_.At -gt $from -and $_.At -le $fight.To })
        $back = @($casts | Where-Object { $_.Text -match '^delayed' })
        $bites = @(Lines 'ally' 'SWING_DAMAGE', "by=$enemy", 'to=Tardy' | Where-Object { $_.At -gt $from -and $_.At -le $fight.To -and $_.F.amount -gt 0 })
        # Every cast that was finished, with the time from its beginning and whether it was set back. The client does not tell
        # the end of a cast of somebody else, so the damage of the spell shows it: the lion stands beside the companion.
        $began = $null; $set = $false
        $ends = @(Lines 'ally' 'SPELL_DAMAGE', 'by=Tardy' | Where-Object { $_.At -gt $from -and $_.At -le $fight.To })
        $done = @(foreach ($line in @($casts) + $ends | Sort-Object At) {
            if ($line.Text -match '^start') { $began = $line; $set = $false }
            elseif ($line.Text -match '^delayed') { $set = $true }
            elseif ($line.Text -match '^(succeeded|SPELL_DAMAGE)' -and $began -and $line.F.spell -eq $began.F.spell) {
                [pscustomobject]@{ At = $line.At; Spell = $line.F.spell; Long = $line.At - $began.At; Listed = [double]::Parse($began.F.left, [cultureinfo]::InvariantCulture); Set = $set; Flight = $(if ($line.Text -match '^SPELL') { 1.1 } else { 0 }) }
                $began = $null
            }
        })
        # Bites during a cast; without one nothing can be set back.
        $during = @($bites | Where-Object { $at = $_.At; $open = Last @($casts | Where-Object { $_.At -lt $at }); $open -and $open.Text -match '^(start|delayed)' }).Count
        Check 'A bite sets the cast bar of the companion back' $(if ($back.Count) { $true } elseif ($during -ge 3) { $false }) "$during bites during a cast, $($back.Count) times back"
        $late = @($done | Where-Object { $_.Set }); $even = @($done | Where-Object { !$_.Set })
        # A bite just after the start takes back no more than the moment that had passed.
        $slow = @($late | Where-Object { $_.Long -ge $_.Listed + 0.2 })
        Check 'and that cast takes longer than the bar said at the start' $(if ($slow.Count) { $true } elseif ($late.Count -ge 3) { $false }) (($late | ForEach-Object { '{0}: {1:0.0} s instead of {2:0.0}' -f $_.Spell, $_.Long, $_.Listed }) -join ', ')
        # The lion is up to 24 yards away then, and the ball flies 24 yards in a second.
        $right = @($even | Where-Object { $_.Long -ge $_.Listed - 0.3 -and $_.Long -le $_.Listed + 0.3 + $_.Flight })
        Check 'A cast without a bite takes its own time' $(if ($even.Count) { $right.Count -eq $even.Count }) (($even | ForEach-Object { '{0}: {1:0.0} s' -f $_.Spell, $_.Long }) -join ', ')
        $first = First $bites
        $after = @(if ($first) { $done | Where-Object { $_.At -gt $first.At } })
        Check 'Between the bites the companion gets casts done' $(if ($bites.Count -ge 5) { $after.Count -ge 1 }) "$($bites.Count) bites, $($after.Count) casts done after the first"
    }
}
