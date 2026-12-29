# 6.471 Shadow Word: Death costs a companion as much health as it takes from the dummy, and is not used any more under half of its health.
$enemy = 'Theramore Combat Dummy'
@{
    Account = 'tester29'; Character = 'Witness'; NeedsCommit = '7ea6af81'
    Seconds = 130
    Patience = 5 # the dummy stays in the fight: no logout, the client is closed
    Casts = $false
    Helpers = @{ F2 = '/say .companion summon Payback'; F9 = "/target $enemy"; F7 = '/petattack' }
    Watch = @{ chat = $true; pet = $true; ally = 'Payback'; allyPeriodic = $true; enemy = $enemy }
    Steps = @(
        @{ Keys = @('F2'); Every = 5000; Observe = @{ name = 'summon'; cond = 'chat'; text = 'Companion summoned'; seconds = 30; setup = 'companion was not summoned' } }
        @{ Keys = @('F9'); Every = 1000; Observe = @{ name = 'select'; cond = 'target'; unit = $enemy; full = 0; seconds = 20; clear = 'F9'; setup = 'no dummy' } }
        @{ Keys = @('F7'); Every = 5000; Observe = @{ name = 'fight'; cond = 'ally'; kind = 'SPELL_DAMAGE'; by = 'by=Payback'; to = "to=$enemy"; seconds = 30; setup = 'Payback did not hit the dummy' } }
        @{ Keys = @(); Observe = @{ name = 'long'; cond = 'wait'; wait = 75; seconds = 77 } }
    )
    NotProven = 'Shadow Word: Death of the player itself', 'A blow that kills the enemy: then it costs nothing'
    Problem = {
        $other = First @(Lines 'ally' 'to=Payback' | Where-Object { $_.Text -match '^(SWING|SPELL|RANGE)_(DAMAGE|MISSED)' -and $_.F.by -ne 'Payback' })
        if ($other) { "$($other.F.by) hit Payback too" }
    }
    Judge = {
        $long = Step 'long'
        if (!$long) { return }
        $word = 'spell=Shadow Word: Death'
        $hits = @(Lines 'ally' 'SPELL_DAMAGE', $word, "to=$enemy"); $back = @(Lines 'ally' 'SPELL_PERIODIC_DAMAGE', $word, 'to=Payback') # an aura that ticks once
        $done = @($hits | Where-Object { $_.At -le $long.To - 2 })
        $paired = @(foreach ($hit in $done) { [pscustomobject]@{ Hit = $hit; Back = First @($back | Where-Object { $_.At -ge $hit.At - 0.2 -and $_.At -le $hit.At + 2 }) } })
        Check 'Every Shadow Word: Death strikes back within two seconds' $(if ($done.Count) { !@($paired | Where-Object { !$_.Back }).Count }) "$($done.Count) times, $($back.Count) back"
        $answered = @($paired | Where-Object Back)
        Check 'with the damage that the dummy got' $(if ($answered.Count) { !@($answered | Where-Object { $_.Hit.F.amount -ne $_.Back.F.amount }).Count }) (($answered | ForEach-Object { "$($_.Hit.F.amount) and $($_.Back.F.amount)" }) -join ', ')
        # The health a moment before, for the blow itself may stand there already.
        $before = @($done | ForEach-Object { (Held 'pet' ($_.At - 0.6)).F.health })
        $lowest = (Lines 'pet' 'name=Payback' | ForEach-Object { [int] $_.F.health } | Measure-Object -Minimum).Minimum
        $under = @($before | Where-Object { $_ -lt 50 })
        $spare = $long.To - (Last $done).At
        Check 'The portrait shows the loss' ($lowest -lt 80) "down to $lowest percent"
        # Only a companion that waits longer than its cooldown of 12 seconds shows that it holds back.
        Check 'It is not used under half of the health' $(if ($under.Count) { $false } elseif ($done.Count -and $spare -gt 20) { $true }) "used at $($before -join ', ') percent, then $([math]::Round($spare)) seconds not"
        Check 'Payback lives' ((Held 'pet' $long.To).F.health -gt 0) "$((Held 'pet' $long.To).Text)"
    }
}
