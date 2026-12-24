# 2.1 Execute: only below 20% health, spends all rage, more rage is more damage.
$dummy = 'Theramore Combat Dummy'
# The first Execute has full rage and is lethal; the dummy is whole again at once. In the second round Heroic Strike
# spends the rage, so that the second Execute has less.
$less = '4', 'F8', '4', 'F7'
$fight = '4', '4', '4', 'F7' # button 4 is Execute; the swing must not stop, a dummy is whole again after 10 quiet seconds
@{
    Account = 'tester'; Character = 'Execute'; NeedsCommit = '9c7e9634' # both Execute buttons are rank 7
    Place = @{ map = 1; x = -3689.5; y = -4506.0; radius = 5; fix = 'Run place-execute.ps1.' }
    Walk = @{ key = 0x57; x = -3688.0; hold = 80 } # W, until the front dummy is in melee range
    Seconds = 640
    Patience = 75 # until the dummy is whole again and the client may log out
    Spell = 'Execute'
    Helpers = @{ F9 = '/targetenemy'; F7 = '/startattack'; F8 = '/cast Heroic Strike' }
    Watch = @{ lit = 4; stayDamaged = $true; health = 10000 }
    Steps = @(
        @{ Keys = @('F9'); Every = 700; Observe = @{ name = 'select'; cond = 'target'; unit = $dummy; full = 90; range = 4; seconds = 45; clear = 'F9'; setup = 'no whole dummy in melee range' } }
        @{ Keys = @('F7'); Every = 700; Observe = @{ name = 'swing'; cond = 'damaged'; seconds = 15; setup = 'no swing landed on the dummy' } }
        @{ Keys = $fight; Every = 1800; Observe = @{ name = 'button lit'; cond = 'lit'; button = 4; seconds = 300 } }
        @{ Keys = $fight; Every = 1800; Observe = @{ name = 'first hit'; cond = 'hits'; count = 1; seconds = 60 } }
        @{ Keys = $less; Every = 1200; Observe = @{ name = 'hits'; cond = 'hits'; count = 2; seconds = 240 } }
    )
    NotProven = 'Look of the swing, sound', 'The other ranks of Execute; the button is rank 7',
        'A miss or dodge: a level 1 dummy cannot do that to a level 70, use Overpower (tester3)'
    Problem = {
        $full = 90
        $states = @(Lines 'state' | Where-Object { !$finished -or $_.At -le $finished.At })
        if (!$states.Count) { 'no target' }
        elseif ($states[0].F.health -lt $full) { "dummy started at $($states[0].F.health)% health" }
        elseif (!@(Lines 'hit').Count -and !@($states | Where-Object { $_.F.health -lt $states[0].F.health }).Count) { 'dummy took no damage (out of range?)' }
        else {
            $lowest = 100
            foreach ($s in $states) {
                # 10,000 health. A hit is written down up to a second after the blow.
                $lethal = @(@(Lines 'hit') + @(Lines 'swing') | Where-Object { [math]::Abs($_.At - $s.At) -le 1.5 -and $_.F.damage -ge ($_.F.health - 1) * 100 }).Count
                if ($lethal -and $s.F.health -ge $full) { $lowest = 100 }
                if ($s.F.health -ge $full -and $lowest -lt $full - 20) { "dummy back at full health during the fight, at $($s.At) s"; break }
                $lowest = [math]::Min($lowest, $s.F.health)
            }
        }
    }
    Judge = {
        $cost = 15; $lag = 0.4 # seconds the button may trail behind the health bar
        $states = @(Lines 'state' | Where-Object { !$finished -or $_.At -le $finished.At })
        $hits = @(Lines 'hit')
        $end = (Last $lines).At
        $wrongAbove = 0; $wrongBelow = 0; $above = 0; $below = 0; $firstBelow = $null
        for ($i = 0; $i -lt $states.Count; $i++) {
            $s = $states[$i]
            if ($s.F.health -lt $UsableBelow -and $null -eq $firstBelow) { $firstBelow = $s.At }
            if ($s.F.rage -lt $cost) { continue }
            $until = if ($i + 1 -lt $states.Count) { $states[$i + 1].At } else { $end }
            $long = ($until - $s.At) -gt $lag
            if ($s.F.health -gt $UsableBelow) { $above++; if ($s.F.lit -eq 1 -and $long) { $wrongAbove++ } }
            if ($s.F.health -lt $UsableBelow) { $below++; if ($s.F.lit -eq 0 -and $long) { $wrongBelow++ } }
        }
        $limit = if ($null -eq $firstBelow) { [double]::MaxValue } else { $firstBelow }
        # SPELL_FAILED_TARGET_AURASTATE is the only refusal that belongs to the health limit.
        $refused = @($lines | Where-Object { $_.At -lt $limit -and $_.Text.Contains("can't do that yet") -and
            ($_.Kind -eq 'error' -or $_.Text -like 'SPELL_CAST_FAILED*') })
        # A hit is filed under the highest health of the second before it. It was allowed when the bar had reached the limit with the rage still there.
        $early = @($hits | Where-Object { $hit = $_
            $hit.F.health -gt $UsableBelow + 2 -and !@($states | Where-Object { $_.At -le $hit.At - 0.5 -and $_.At -ge $hit.At - 1.7 -and $_.F.health -le $UsableBelow -and $_.F.rage -ge $hit.F.rage }).Count })
        $rageLeft = @($hits | Where-Object { $_.F.after -ne 0 })

        Check "Button dark above $UsableBelow% with enough rage" $(if ($above) { $wrongAbove -eq 0 }) "$above states, $wrongAbove lit"
        Check "Execute refused above $UsableBelow%" $(if ($early.Count) { $false } elseif ($refused.Count) { $true }) "$($refused.Count) refusals, $($early.Count) hits"
        Check "Button lit below $UsableBelow% with enough rage" $(if ($below) { $wrongBelow -eq 0 }) "$below states, $wrongBelow dark"
        Check 'Execute does damage' $(if ($below -or $hits.Count) { $hits.Count -gt 0 }) "$($hits.Count) hits"
        Check 'Rage is 0 after Execute' $(if ($hits.Count) { $rageLeft.Count -eq 0 }) (($hits | ForEach-Object { "$($_.F.rage)->$($_.F.after)" }) -join ', ')
        # A critical hit is twice the ordinary damage, so it counts for half.
        $byRage = @($hits | ForEach-Object { [pscustomobject]@{ Rage = $_.F.rage; Damage = $_.F.damage; Crit = $_.F.crit -eq 1
                    Plain = $(if ($_.F.crit -eq 1) { $_.F.damage / 2 } else { $_.F.damage }) } } | Sort-Object Rage)
        $scale = $null
        if ($byRage.Count -ge 2 -and ($byRage[-1].Rage - $byRage[0].Rage) -ge 5) { $scale = $byRage[-1].Plain -gt $byRage[0].Plain }
        Check 'More rage gives more damage' $scale (($byRage | ForEach-Object { "$($_.Rage) rage: $($_.Damage)$(if ($_.Crit) { ' critical' })" }) -join ', ')
    }
}
